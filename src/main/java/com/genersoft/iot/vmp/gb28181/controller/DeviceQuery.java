package com.genersoft.iot.vmp.gb28181.controller;

import com.alibaba.fastjson2.JSONObject;
import com.genersoft.iot.vmp.conf.DynamicTask;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.conf.exception.ControllerException;
import com.genersoft.iot.vmp.conf.security.JwtUtils;
import com.genersoft.iot.vmp.gb28181.bean.Device;
import com.genersoft.iot.vmp.gb28181.bean.DeviceChannel;
import com.genersoft.iot.vmp.gb28181.bean.StreamChannelRow;
import com.genersoft.iot.vmp.gb28181.bean.SyncStatus;
import com.genersoft.iot.vmp.gb28181.bean.TimeStatistics;
import com.genersoft.iot.vmp.gb28181.service.IDeviceChannelService;
import com.genersoft.iot.vmp.gb28181.service.IDeviceService;
import com.genersoft.iot.vmp.gb28181.service.IInviteStreamService;
import com.genersoft.iot.vmp.gb28181.transmit.callback.DeferredResultHolder;
import com.genersoft.iot.vmp.gb28181.transmit.cmd.ISIPCommander;
import com.genersoft.iot.vmp.service.redisMsg.IRedisRpcService;
import com.genersoft.iot.vmp.vmanager.bean.ErrorCode;
import com.genersoft.iot.vmp.vmanager.bean.WVPResult;
import com.github.pagehelper.PageInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;
import org.apache.ibatis.annotations.Options;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.util.Assert;
import org.springframework.util.ObjectUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.DeferredResult;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Tag(name  = "国标设备查询", description = "国标设备查询")
@SuppressWarnings("rawtypes")
@Slf4j
@RestController
@RequestMapping("/api/device/query")
public class DeviceQuery {

	@Autowired
	private IDeviceChannelService deviceChannelService;

	@Autowired
	private IInviteStreamService inviteStreamService;

	@Autowired
	private IDeviceService deviceService;

    @Autowired
	private ISIPCommander cmder;

	@Autowired
	private DeferredResultHolder resultHolder;

	@Autowired
	private UserSetting userSetting;

	@Autowired
	private DynamicTask dynamicTask;

	@Autowired
	private IRedisRpcService redisRpcService;

	@Operation(summary = "查询国标设备", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@GetMapping("/devices/{deviceId}")
	public Device devices(@PathVariable String deviceId){

		return deviceService.getDeviceByDeviceId(deviceId);
	}


	@Operation(summary = "分页查询国标设备", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "page", description = "当前页", required = true)
	@Parameter(name = "count", description = "每页查询数量", required = true)
	@Parameter(name = "query", description = "搜索", required = false)
	@Parameter(name = "status", description = "状态", required = false)
	@GetMapping("/devices")
	@Options()
	public PageInfo<Device> devices(int page, int count, String query, Boolean status){
		if (ObjectUtils.isEmpty(query)){
			query = null;
		}
		return deviceService.getAll(page, count, query, status);
	}


	@GetMapping("/devices/{deviceId}/channels")
	@Operation(summary = "分页查询通道", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "page", description = "当前页", required = true)
	@Parameter(name = "count", description = "每页查询数量", required = true)
	@Parameter(name = "query", description = "查询内容")
	@Parameter(name = "online", description = "是否在线")
	@Parameter(name = "channelType", description = "设备/子目录-> false/true")
	public PageInfo<DeviceChannel> channels(@PathVariable String deviceId,
											   int page, int count,
											   @RequestParam(required = false) String query,
											   @RequestParam(required = false) Boolean online,
											   @RequestParam(required = false) Boolean channelType) {
		if (ObjectUtils.isEmpty(query)) {
			query = null;
		}

		return deviceChannelService.queryChannelsByDeviceId(deviceId, query, channelType, online, page, count);
	}

	@GetMapping("/streams")
	@Operation(summary = "分页查询存在流的通道（DB 通道查询）", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "page", description = "当前页", required = true)
	@Parameter(name = "count", description = "每页查询数量", required = true)
	@Parameter(name = "query", description = "查询内容")
	public PageInfo<DeviceChannel> streamChannels(int page, int count,
												  @RequestParam(required = false) String query) {
		if (ObjectUtils.isEmpty(query)) {
			query = null;
		}
		return deviceChannelService.queryChannels(query, true, null, null, true, page, count);
	}

	@GetMapping("/stream_channels")
	@Operation(summary = "分页查询收流会话通道（Redis 收流会话）", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "page", description = "当前页", required = true)
	@Parameter(name = "count", description = "每页查询数量", required = true)
	@Parameter(name = "query", description = "查询内容")
	@Parameter(name = "mediaServerId", description = "媒体节点ID", required = true)
	public PageInfo<StreamChannelRow> streamChannelRows(int page, int count,
												  @RequestParam(required = false) String query,
												  @RequestParam(required = true) String mediaServerId) {
		if (ObjectUtils.isEmpty(query)) {
			query = null;
		}
		return deviceChannelService.queryStreamChannels(mediaServerId, query, page, count);
	}

	@Operation(summary = "同步设备通道", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@GetMapping("/devices/{deviceId}/sync")
	public WVPResult<SyncStatus> devicesSync(@PathVariable String deviceId){

		if (log.isDebugEnabled()) {
			log.debug("设备通道信息同步API调用，deviceId：" + deviceId);
		}
		Device device = deviceService.getDeviceByDeviceId(deviceId);
		Assert.notNull(device, "设备不存在");
		if (device.getTransport() == null) {
			WVPResult<SyncStatus> wvpResult = new WVPResult<>();
			wvpResult.setCode(ErrorCode.ERROR100.getCode());
			wvpResult.setMsg("设备尚未注册过");
			return wvpResult;
		}
		return deviceService.devicesSync(device);

	}

	@Operation(summary = "移除设备", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@DeleteMapping("/devices/{deviceId}/delete")
	public String delete(@PathVariable String deviceId){

		if (log.isDebugEnabled()) {
			log.debug("设备信息删除API调用，deviceId：" + deviceId);
		}

		// 清除 redis 记录
		deviceService.delete(deviceId);
		JSONObject json = new JSONObject();
		json.put("deviceId", deviceId);
		return json.toString();
	}

	@Operation(summary = "分页查询子目录通道", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "channelId", description = "通道国标编号", required = true)
	@Parameter(name = "page", description = "当前页", required = true)
	@Parameter(name = "count", description = "每页查询数量", required = true)
	@Parameter(name = "query", description = "查询内容")
	@Parameter(name = "online", description = "是否在线")
	@Parameter(name = "channelType", description = "设备/子目录-> false/true")
	@GetMapping("/sub_channels/{deviceId}/{channelId}/channels")
	public PageInfo<DeviceChannel> subChannels(@PathVariable String deviceId,
												  @PathVariable String channelId,
												  int page,
												  int count,
												  @RequestParam(required = false) String query,
												  @RequestParam(required = false) Boolean online,
												  @RequestParam(required = false) Boolean channelType){

		DeviceChannel deviceChannel = deviceChannelService.getOne(deviceId,channelId);
		if (deviceChannel == null) {
            return new PageInfo<>();
		}

		return deviceChannelService.getSubChannels(deviceChannel.getDataDeviceId(), channelId, query, channelType, online, page, count);
	}

	@Operation(summary = "开启/关闭通道的音频", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "channelId", description = "通道的数据库ID", required = true)
	@Parameter(name = "audio", description = "开启/关闭音频", required = true)
	@PostMapping("/channel/audio")
	public void changeAudio(Integer channelId, Boolean audio){
		Assert.notNull(channelId, "通道的数据库ID不可为NULL");
		Assert.notNull(audio, "开启/关闭音频不可为NULL");
		deviceChannelService.changeAudio(channelId, audio);
	}

	@Operation(summary = "修改通道的码流类型", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@PostMapping("/channel/stream/identification/update/")
	public void updateChannelStreamIdentification(DeviceChannel channel){
		deviceChannelService.updateChannelStreamIdentification(channel);
	}
	@Operation(summary = "获取单个通道详情", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备的国标编码", required = true)
	@Parameter(name = "channelDeviceId", description = "通道的国标编码", required = true)
	@GetMapping("/channel/one")
	public DeviceChannel getChannel(String deviceId, String channelDeviceId){
		return deviceChannelService.getOne(deviceId, channelDeviceId);
	}


	@Operation(summary = "修改数据流传输模式", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "streamMode", description = "数据流传输模式, 取值：" +
			"UDP（udp传输），TCP-ACTIVE（tcp主动模式），TCP-PASSIVE（tcp被动模式）", required = true)
	@PostMapping("/transport/{deviceId}/{streamMode}")
	public void updateTransport(@PathVariable String deviceId, @PathVariable String streamMode){
		Assert.isTrue(streamMode.equalsIgnoreCase("UDP")
				|| streamMode.equalsIgnoreCase("TCP-ACTIVE")
				|| streamMode.equalsIgnoreCase("TCP-PASSIVE"), "数据流传输模式, 取值：UDP/TCP-ACTIVE/TCP-PASSIVE");
		Device device = deviceService.getDeviceByDeviceId(deviceId);
		Assert.notNull(device, "设备不存在");
		device.setStreamMode(streamMode.toUpperCase());
		deviceService.updateCustomDevice(device);
	}


	@Operation(summary = "添加设备信息", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "device", description = "设备", required = true)
	@PostMapping("/device/add")
	public void addDevice(@RequestBody Device device){

		if (device == null || device.getDeviceId() == null) {
			throw new ControllerException(ErrorCode.ERROR400);
		}

		// 查看deviceId是否存在
		boolean exist = deviceService.isExist(device.getDeviceId());
		if (exist) {
			throw new ControllerException(ErrorCode.ERROR100.getCode(), "设备编号已存在");
		}
		deviceService.addCustomDevice(device);
	}


	@Operation(summary = "更新设备信息", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "device", description = "设备", required = true)
	@PostMapping("/device/update")
	public void updateDevice(@RequestBody Device device){
		if (device == null || device.getDeviceId() == null || device.getId() <= 0) {
			throw new ControllerException(ErrorCode.ERROR400);
		}
		deviceService.updateCustomDevice(device);
	}

	@Operation(summary = "设备状态查询", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@GetMapping("/devices/{deviceId}/status")
	public DeferredResult<WVPResult<String>> deviceStatusApi(@PathVariable String deviceId) {
		if (log.isDebugEnabled()) {
			log.debug("设备状态查询API调用");
		}
		Device device = deviceService.getDeviceByDeviceId(deviceId);
		Assert.notNull(device, "设备不存在");
		DeferredResult<WVPResult<String>> result = new DeferredResult<>();
		deviceService.deviceStatus(device, (code, msg, data) -> {
			result.setResult(new WVPResult<>(code, msg, data));
		});
		result.onTimeout(() -> {
			log.warn("[设备状态查询] 操作超时, 设备未返回应答指令, {}", deviceId);
			result.setResult(WVPResult.fail(ErrorCode.ERROR100.getCode(), "操作超时, 设备未应答"));
		});
		return result;
	}

	@Operation(summary = "设备报警查询", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "startPriority", description = "报警起始级别, 0为全部,1为一级警情,2为二级警情,3为三级警情,4为四级警情")
	@Parameter(name = "endPriority", description = "报警终止级别, ,0为全部,1为一级警情,2为二级警情,3为三级警情,4为四级警情")
	@Parameter(name = "alarmMethod", description = "报警方式条件,取值0为全部,1为电话报警,2为设备报警,3为短信报警,4为GPS报警," +
			"5为视频报警,6为设备故障报警,7其他报警;可以为直接组合如12为电话报警或设备报警")
	@Parameter(name = "alarmType", description = "报警类型")
	@Parameter(name = "startTime", description = "报警发生起始时间")
	@Parameter(name = "endTime", description = "报警发生终止时间")
	@GetMapping("/alarm")
	public DeferredResult<WVPResult<Object>> alarmApi(String deviceId,
														@RequestParam(required = false) String startPriority,
														@RequestParam(required = false) String endPriority,
														@RequestParam(required = false) String alarmMethod,
														@RequestParam(required = false) String alarmType,
														@RequestParam(required = false) String startTime,
														@RequestParam(required = false) String endTime) {
		if (log.isDebugEnabled()) {
			log.debug("设备报警查询API调用");
		}
		Device device = deviceService.getDeviceByDeviceId(deviceId);
		Assert.notNull(device, "设备不存在");
		DeferredResult<WVPResult<Object>> result = new DeferredResult<>();
		deviceService.alarm(device, startPriority,endPriority ,alarmMethod ,alarmType ,startTime ,endTime, (code, msg, data) -> {
			result.setResult(new WVPResult<>(code, msg, data));
		});
		result.onTimeout(() -> {
			log.warn("[设备报警查询] 操作超时, 设备未返回应答指令, {}", deviceId);
			result.setResult(WVPResult.fail(ErrorCode.ERROR100.getCode(), "操作超时, 设备未应答"));
		});
		return result;
	}

	@Operation(summary = "设备信息查询", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@GetMapping("/info")
	public DeferredResult<WVPResult<Object>> deviceInfo(String deviceId) {
		if (log.isDebugEnabled()) {
			log.debug("设备信息查询API调用");
		}
		Device device = deviceService.getDeviceByDeviceId(deviceId);
		Assert.notNull(device, "设备不存在");
		DeferredResult<WVPResult<Object>> result = new DeferredResult<>();
		deviceService.deviceInfo(device, (code, msg, data) -> {
			result.setResult(new WVPResult<>(code, msg, data));
		});
		result.onTimeout(() -> {
			log.warn("[设备信息查询] 操作超时, 设备未返回应答指令, {}", deviceId);
			result.setResult(WVPResult.fail(ErrorCode.ERROR100.getCode(), "操作超时, 设备未应答"));
		});
		return result;
	}

    /**
     * 此接口保留仅作为兼容，后续将移除，请迁移至
     */
	@GetMapping("/{deviceId}/sync_status")
	@Operation(summary = "获取通道同步进度（此接口保留仅作为兼容，后续将移除，请迁移至 /sync_status?deviceId=）", security = @SecurityRequirement(name = JwtUtils.HEADER))
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	public WVPResult<SyncStatus> getSyncStatusInPath(@PathVariable String deviceId) {
		SyncStatus channelSyncStatus = deviceService.getChannelSyncStatus(deviceId);
		WVPResult<SyncStatus> wvpResult = new WVPResult<>();
		if (channelSyncStatus == null) {
			wvpResult.setCode(ErrorCode.ERROR100.getCode());
			wvpResult.setMsg("同步不存在");
		}else if (channelSyncStatus.getErrorMsg() != null) {
			wvpResult.setCode(ErrorCode.ERROR100.getCode());
			wvpResult.setMsg(channelSyncStatus.getErrorMsg());
		}else if (channelSyncStatus.getTotal() == null){
			wvpResult.setCode(ErrorCode.SUCCESS.getCode());
			wvpResult.setMsg("等待通道信息...");
		}else if (channelSyncStatus.getTotal() == 0){
			wvpResult.setCode(ErrorCode.SUCCESS.getCode());
            wvpResult.setMsg(ErrorCode.SUCCESS.getMsg());
            wvpResult.setData(channelSyncStatus);
		}else {
			wvpResult.setCode(ErrorCode.SUCCESS.getCode());
			wvpResult.setMsg(ErrorCode.SUCCESS.getMsg());
			wvpResult.setData(channelSyncStatus);
		}
		return wvpResult;
	}

    /**
     * 此接口保留仅作为兼容，后续将移除，请迁移至
     */
    @GetMapping("/sync_status")
    @Operation(summary = "获取通道同步进度", security = @SecurityRequirement(name = JwtUtils.HEADER))
    @Parameter(name = "deviceId", description = "设备国标编号", required = true)
    public WVPResult<SyncStatus> getSyncStatus(String deviceId) {
        SyncStatus channelSyncStatus = deviceService.getChannelSyncStatus(deviceId);
        WVPResult<SyncStatus> wvpResult = new WVPResult<>();
        if (channelSyncStatus == null) {
            wvpResult.setCode(ErrorCode.ERROR100.getCode());
            wvpResult.setMsg("同步不存在");
        }else if (channelSyncStatus.getErrorMsg() != null) {
            wvpResult.setCode(ErrorCode.ERROR100.getCode());
            wvpResult.setMsg(channelSyncStatus.getErrorMsg());
        }else if (channelSyncStatus.getTotal() == null){
            wvpResult.setCode(ErrorCode.SUCCESS.getCode());
            wvpResult.setMsg("等待通道信息...");
        }else if (channelSyncStatus.getTotal() == 0){
            wvpResult.setCode(ErrorCode.SUCCESS.getCode());
            wvpResult.setMsg(ErrorCode.SUCCESS.getMsg());
            wvpResult.setData(channelSyncStatus);
        }else {
            wvpResult.setCode(ErrorCode.SUCCESS.getCode());
            wvpResult.setMsg(ErrorCode.SUCCESS.getMsg());
            wvpResult.setData(channelSyncStatus);
        }
        return wvpResult;
    }

	@GetMapping("/snap/{deviceId}/{channelId}")
	@Operation(summary = "请求截图")
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "channelId", description = "通道国标编号", required = true)
	@Parameter(name = "mark", description = "标识", required = false)
	public void getSnap(HttpServletResponse resp, @PathVariable String deviceId, @PathVariable String channelId, @RequestParam(required = false) String mark) {

		try {
			Path filePath = resolveSnapFile(deviceId, channelId, mark);
			if (filePath == null) {
				resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
				return;
			}
			if (!Files.isRegularFile(filePath, LinkOption.NOFOLLOW_LINKS)) {
				resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
				return;
			}
			resp.setContentType(MediaType.IMAGE_PNG_VALUE);
			try (InputStream in = Files.newInputStream(filePath);
				 ServletOutputStream outputStream = resp.getOutputStream()) {
				IOUtils.copy(in, outputStream);
			}
		} catch (IOException e) {
			resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
		}
	}

	/**
	 * 解析快照文件路径，拒绝路径穿越并确保结果位于 snap 目录内。
	 */
	Path resolveSnapFile(String deviceId, String channelId, String mark) {
		if (containsPathSeparator(deviceId)
				|| containsPathSeparator(channelId)
				|| containsPathSeparator(mark)) {
			return null;
		}
		Path snapDir = Paths.get("snap").toAbsolutePath().normalize();
		String fileName = deviceId + "_" + channelId
				+ (mark == null ? ".jpg" : "_" + mark + ".jpg");
		Path filePath = snapDir.resolve(fileName).normalize();
		if (!filePath.startsWith(snapDir)) {
			return null;
		}
		return filePath;
	}

	private boolean containsPathSeparator(String value) {
		return value != null && (value.contains("/") || value.contains("\\") || value.contains(".."));
	}

	@GetMapping("/channel/raw")
	@Operation(summary = "国标通道编辑时的数据回显")
	@Parameter(name = "id", description = "通道的Id", required = true)
	public DeviceChannel getRawChannel(int id) {
		return deviceChannelService.getRawChannel(id);
	}

	@GetMapping("/subscribe/catalog")
	@Operation(summary = "开启/关闭目录订阅")
	@Parameter(name = "id", description = "通道的Id", required = true)
	@Parameter(name = "cycle", description = "订阅周期", required = true)
	public void subscribeCatalog(int id, int cycle) {
		deviceService.subscribeCatalog(id, cycle);
	}

	@GetMapping("/subscribe/mobile-position")
	@Operation(summary = "开启/关闭移动位置订阅")
	@Parameter(name = "id", description = "通道的Id", required = true)
	@Parameter(name = "cycle", description = "订阅周期", required = true)
	@Parameter(name = "interval", description = "报送间隔", required = true)
	public void subscribeMobilePosition(int id, int cycle, int interval) {
		deviceService.subscribeMobilePosition(id, cycle, interval);
	}

	@GetMapping("/statistics/keepalive")
	@Operation(summary = "请求心跳统计")
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "count", description = "返回的数量，按时间正向排序，返回的最新的", required = true)
	public List<TimeStatistics> getKeepaliveTimeStatistics(String deviceId, Integer count) {
		if (ObjectUtils.isEmpty(deviceId)) {
			return List.of();
		}
		return deviceService.getKeepaliveTimeStatistics(deviceId, count);
	}

	@GetMapping("/statistics/register")
	@Operation(summary = "请求注册统计")
	@Parameter(name = "deviceId", description = "设备国标编号", required = true)
	@Parameter(name = "count", description = "返回的数量，按时间正向排序，返回的最新的", required = true)
	public List<TimeStatistics> getRegisterTimeStatistics(String deviceId, Integer count) {
		if (ObjectUtils.isEmpty(deviceId)) {
			return List.of();
		}
		return deviceService.getRegisterTimeStatistics(deviceId, count);
	}

	@GetMapping("/subscribe/alarm")
	@Operation(summary = "开启/关闭报警订阅")
	@Parameter(name = "id", description = "通道的Id", required = true)
	@Parameter(name = "cycle", description = "订阅周期", required = true)
	public void subscribeAlarm(int id, int cycle) {
		deviceService.subscribeAlarm(id, cycle);
	}
}
