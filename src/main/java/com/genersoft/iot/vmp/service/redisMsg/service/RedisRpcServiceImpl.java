package com.genersoft.iot.vmp.service.redisMsg.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.genersoft.iot.vmp.common.CommonCallback;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.conf.exception.ControllerException;
import com.genersoft.iot.vmp.conf.redis.RedisRpcConfig;
import com.genersoft.iot.vmp.conf.redis.bean.RedisRpcRequest;
import com.genersoft.iot.vmp.conf.redis.bean.RedisRpcResponse;
import com.genersoft.iot.vmp.gb28181.bean.*;
import com.genersoft.iot.vmp.gb28181.controller.bean.ChannelListForRpcParam;
import com.genersoft.iot.vmp.gb28181.event.subscribe.catalog.CatalogEvent;
import com.genersoft.iot.vmp.gb28181.session.SendSsrcFactory;
import com.genersoft.iot.vmp.media.event.hook.Hook;
import com.genersoft.iot.vmp.media.event.hook.HookSubscribe;
import com.genersoft.iot.vmp.media.event.hook.HookType;
import com.genersoft.iot.vmp.media.service.IMediaServerService;
import com.genersoft.iot.vmp.service.ISendRtpServerService;
import com.genersoft.iot.vmp.service.redisMsg.IRedisRpcService;
import com.genersoft.iot.vmp.vmanager.bean.ErrorCode;
import com.genersoft.iot.vmp.vmanager.bean.WVPResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class RedisRpcServiceImpl implements IRedisRpcService {


    @Autowired
    private RedisRpcConfig redisRpcConfig;

    @Autowired
    private UserSetting userSetting;

    @Autowired
    private HookSubscribe hookSubscribe;

    @Autowired
    private SendSsrcFactory sendSsrcFactory;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private IMediaServerService mediaServerService;

    @Autowired
    private ISendRtpServerService sendRtpServerService;

    private RedisRpcRequest buildRequest(String uri, Object param) {
        RedisRpcRequest request = new RedisRpcRequest();
        request.setFromId(userSetting.getServerId());
        request.setParam(param);
        request.setUri(uri);
        return request;
    }

    /**
     * 解析 WVP 节点返回的响应。目标节点不在线时 request 会返回 null，不能直接解引用。
     */
    @SuppressWarnings("unchecked")
    private <T> WVPResult<T> parseWVPResult(RedisRpcResponse response, String action) {
        if (response == null) {
            log.warn("[redis-rpc] {}失败，目标WVP服务未响应", action);
            return WVPResult.fail(ErrorCode.ERROR486.getCode(), action + "失败：目标WVP服务未响应");
        }
        Object body = response.getBody();
        if (body != null) {
            try {
                WVPResult<?> result;
                if (body instanceof WVPResult) {
                    result = (WVPResult<?>) body;
                } else if (body instanceof JSONObject) {
                    result = ((JSONObject) body).toJavaObject(WVPResult.class);
                } else {
                    result = JSON.parseObject(body.toString(), WVPResult.class);
                }
                if (result != null) {
                    return (WVPResult<T>) result;
                }
            } catch (Exception e) {
                log.warn("[redis-rpc] {}响应体解析失败: body={}", action, body, e);
            }
        }
        if (response.getStatusCode() != ErrorCode.SUCCESS.getCode()) {
            String message = body == null ? ErrorCode.ERROR100.getMsg() : body.toString();
            return WVPResult.fail(response.getStatusCode(), action + "失败：" + message);
        }
        return WVPResult.fail(ErrorCode.ERROR100.getCode(),
                action + "失败：" + (body == null ? "目标WVP返回为空" : body.toString()));
    }

    private SyncStatus parseSyncStatus(RedisRpcResponse response, String serverId, String deviceId) {
        SyncStatus syncStatus = new SyncStatus();
        if (response == null) {
            String message = "目标WVP服务[" + serverId + "]未响应，无法获取设备[" + deviceId + "]同步状态";
            log.warn("[redis-rpc] {}", message);
            syncStatus.setErrorMsg(message);
            return syncStatus;
        }
        Object body = response.getBody();
        if (response.getStatusCode() != ErrorCode.SUCCESS.getCode() || body == null) {
            String message = body == null ? ErrorCode.ERROR100.getMsg() : body.toString();
            syncStatus.setErrorMsg("获取设备[" + deviceId + "]同步状态失败：" + message);
            return syncStatus;
        }
        try {
            SyncStatus parsed = JSON.parseObject(body.toString(), SyncStatus.class);
            if (parsed != null) {
                return parsed;
            }
        } catch (Exception e) {
            log.warn("[redis-rpc] 解析同步状态失败: body={}", body, e);
        }
        syncStatus.setErrorMsg("解析设备[" + deviceId + "]同步状态失败");
        return syncStatus;
    }

    @Override
    public SendRtpInfo getSendRtpItem(String callId) {
        RedisRpcRequest request = buildRequest("sendRtp/getSendRtpItem", callId);
        RedisRpcResponse response = redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
        if (response == null || response.getBody() == null) {
            return null;
        }
        return (SendRtpInfo)redisTemplate.opsForValue().get(response.getBody().toString());
    }

    @Override
    public WVPResult<?> startSendRtp(String callId, SendRtpInfo sendRtpItem) {
        log.info("[请求其他WVP] 开始推流，wvp：{}， {}/{}", sendRtpItem.getServerId(), sendRtpItem.getApp(), sendRtpItem.getStream());
        RedisRpcRequest request = buildRequest("sendRtp/startSendRtp", callId);
        request.setToId(sendRtpItem.getServerId());
        RedisRpcResponse response = redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "开始推流");
    }

    @Override
    public WVPResult stopSendRtp(String callId) {
        SendRtpInfo sendRtpItem = (SendRtpInfo)redisTemplate.opsForValue().get(callId);
        if (sendRtpItem == null) {
            log.info("[请求其他WVP] 停止推流, 未找到redis中的发流信息， key：{}", callId);
            return WVPResult.fail(ErrorCode.ERROR100.getCode(), "未找到发流信息");
        }
        log.info("[请求其他WVP] 停止推流，wvp：{}， {}/{}", sendRtpItem.getServerId(), sendRtpItem.getApp(), sendRtpItem.getStream());
        RedisRpcRequest request = buildRequest("sendRtp/stopSendRtp", callId);
        request.setToId(sendRtpItem.getServerId());
        RedisRpcResponse response = redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "停止推流");
    }

    @Override
    public long waitePushStreamOnline(SendRtpInfo sendRtpItem, CommonCallback<Integer> callback) {
        log.info("[请求所有WVP监听流上线] {}/{}", sendRtpItem.getApp(), sendRtpItem.getStream());
        // 监听流上线。 流上线直接发送sendRtpItem消息给实际的信令处理者
        Hook hook = Hook.getInstance(HookType.on_media_arrival, sendRtpItem.getApp(), sendRtpItem.getStream(), null);
        RedisRpcRequest request = buildRequest("streamPush/waitePushStreamOnline", sendRtpItem);
        request.setToId(sendRtpItem.getServerId());
        hookSubscribe.addSubscribe(hook, (hookData) -> {

            // 读取redis中的上级点播信息，生成sendRtpItm发送出去
            if (sendRtpItem.getSsrc() == null) {
                sendRtpItem.setSsrc(sendSsrcFactory.getSendSsrc(
                        "Play".equalsIgnoreCase(sendRtpItem.getSessionName()) ? "0" : "1"));
            }
            sendRtpItem.setMediaServerId(hookData.getMediaServer().getId());
            sendRtpItem.setLocalIp(hookData.getMediaServer().getSdpIp());
            sendRtpItem.setServerId(userSetting.getServerId());
            sendRtpServerService.update(sendRtpItem);
            if (callback != null) {
                callback.run(sendRtpItem.getChannelId());
            }
            hookSubscribe.removeSubscribe(hook);
            redisRpcConfig.removeCallback(request.getSn());
        });

        redisRpcConfig.request(request, response -> {
            if (response.getBody() == null) {
                log.info("[请求所有WVP监听流上线] 流上线,但是未找到发流信息：{}/{}", sendRtpItem.getApp(), sendRtpItem.getStream());
                return;
            }
            log.info("[请求所有WVP监听流上线] 流上线 {}/{}->{}", sendRtpItem.getApp(), sendRtpItem.getStream(), sendRtpItem.toString());

            if (callback != null) {
                callback.run(Integer.parseInt(response.getBody().toString()));
            }
            hookSubscribe.removeSubscribe(hook);
        });
        return request.getSn();
    }

    @Override
    public void stopWaitePushStreamOnline(SendRtpInfo sendRtpItem) {
        log.info("[停止WVP监听流上线] {}/{}", sendRtpItem.getApp(), sendRtpItem.getStream());
        Hook hook = Hook.getInstance(HookType.on_media_arrival, sendRtpItem.getApp(), sendRtpItem.getStream(), null);
        hookSubscribe.removeSubscribe(hook);
        RedisRpcRequest request = buildRequest("streamPush/stopWaitePushStreamOnline", sendRtpItem);
        request.setToId(sendRtpItem.getServerId());
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public void rtpSendStopped(String callId) {
        SendRtpInfo sendRtpItem = (SendRtpInfo)redisTemplate.opsForValue().get(callId);
        if (sendRtpItem == null) {
            log.info("[停止WVP监听流上线] 未找到redis中的发流信息， key：{}", callId);
            return;
        }
        RedisRpcRequest request = buildRequest("streamPush/rtpSendStopped", callId);
        request.setToId(sendRtpItem.getServerId());
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public void removeCallback(long key) {
        redisRpcConfig.removeCallback(key);
    }

    @Override
    public long onStreamOnlineEvent(String app, String stream, CommonCallback<StreamInfo> callback) {

        log.info("[请求所有WVP监听流上线] {}/{}", app, stream);
        // 监听流上线。 流上线直接发送sendRtpItem消息给实际的信令处理者
        Hook hook = Hook.getInstance(HookType.on_media_arrival, app, stream);
        StreamInfo streamInfoParam = new StreamInfo();
        streamInfoParam.setApp(app);
        streamInfoParam.setStream(stream);
        RedisRpcRequest request = buildRequest("streamPush/onStreamOnlineEvent", streamInfoParam);
        hookSubscribe.addSubscribe(hook, (hookData) -> {
            log.info("[请求所有WVP监听流上线] 监听流上线 {}/{}", app, stream);
            if (callback != null) {
                callback.run(mediaServerService.getStreamInfoByAppAndStream(hookData.getMediaServer(),
                        app, stream, hookData.getMediaInfo(),
                        hookData.getMediaInfo() != null ? hookData.getMediaInfo().getCallId() : null));
            }
            hookSubscribe.removeSubscribe(hook);
            redisRpcConfig.removeCallback(request.getSn());
        });

        redisRpcConfig.request(request, response -> {
            if (response.getBody() == null) {
                log.info("[请求所有WVP监听流上线] 流上线,但是未找到发流信息：{}/{}", app, stream);
                return;
            }
            log.info("[请求所有WVP监听流上线] 流上线 {}/{}", app, stream);

            if (callback != null) {
                callback.run(JSON.parseObject(response.getBody().toString(), StreamInfo.class));
            }
            hookSubscribe.removeSubscribe(hook);
        });
        return request.getSn();
    }

    @Override
    public void unPushStreamOnlineEvent(String app, String stream) {
        StreamInfo streamInfoParam = new StreamInfo();
        streamInfoParam.setApp(app);
        streamInfoParam.setStream(stream);
        RedisRpcRequest request = buildRequest("streamPush/unPushStreamOnlineEvent", streamInfoParam);
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public void subscribeCatalog(int id, int cycle) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("id", id);
        jsonObject.put("cycle", cycle);
        RedisRpcRequest request = buildRequest("device/subscribeCatalog", jsonObject);
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public void subscribeMobilePosition(int id, int cycle, int interval) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("id", id);
        jsonObject.put("cycle", cycle);
        jsonObject.put("interval", cycle);
        RedisRpcRequest request = buildRequest("device/subscribeMobilePosition", jsonObject);
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public void subscribeAlarm(int id, int cycle) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("id", id);
        jsonObject.put("cycle", cycle);
        RedisRpcRequest request = buildRequest("device/subscribeAlarm", jsonObject);
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean updatePlatform(String serverId, Platform platform) {
        RedisRpcRequest request = buildRequest("platform/update", platform);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 40, TimeUnit.MILLISECONDS);
        if(response == null) {
            return false;
        }
        return Boolean.parseBoolean(response.getBody().toString());
    }

    @Override
    public boolean deletePlatform(String serverId, Integer platformId) {
        RedisRpcRequest request = buildRequest("platform/delete", platformId);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return false;
        }
        return Boolean.parseBoolean(response.getBody().toString());
    }

    @Override
    public int addPlatformChannelList(String serverId, ChannelListForRpcParam channelListForRpcParam) {
        RedisRpcRequest request = buildRequest("platform/addChannelList", channelListForRpcParam);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return 0;
        }
        return Integer.parseInt(response.getBody().toString());
    }

    @Override
    public int removeAllPlatformChannel(String serverId, Integer platformId) {
        RedisRpcRequest request = buildRequest("platform/removeAllChannel", platformId);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return 0;
        }
        return Integer.parseInt(response.getBody().toString());
    }

    @Override
    public int removePlatformChannelList(String serverId, ChannelListForRpcParam channelListForRpcParam) {
        RedisRpcRequest request = buildRequest("platform/removeChannelList", channelListForRpcParam);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return 0;
        }
        return Integer.parseInt(response.getBody().toString());
    }

    @Override
    public boolean updateCustomPlatformChannel(String serverId, PlatformChannel channel) {
        RedisRpcRequest request = buildRequest("platform/updateCustomChannel", channel);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return false;
        }
        return Boolean.parseBoolean(response.getBody().toString());
    }

    @Override
    public boolean pushPlatformChannel(String serverId, Integer platformId) {
        RedisRpcRequest request = buildRequest("platform/pushChannel", platformId);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 20, TimeUnit.SECONDS);
        if(response == null) {
            return false;
        }
        return Boolean.parseBoolean(response.getBody().toString());
    }

    @Override
    public void catalogEventPublish(String serverId, CatalogEvent event) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("platform", event.getPlatform());
        jsonObject.put("channels", event.getChannels());
        jsonObject.put("type", event.getType());
        RedisRpcRequest request = buildRequest("platform/catalogEventPublish", jsonObject);
        if (serverId != null) {
            request.setToId(serverId);
        }
        redisRpcConfig.request(request, 10, TimeUnit.MILLISECONDS);
    }

    @Override
    public WVPResult<SyncStatus> devicesSync(String serverId, String deviceId) {
        RedisRpcRequest request = buildRequest("device/devicesSync", deviceId);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 100, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "同步设备[" + deviceId + "]通道(目标WVP:" + serverId + ")");
    }

    @Override
    public SyncStatus getChannelSyncStatus(String serverId, String deviceId) {
        RedisRpcRequest request = buildRequest("device/getChannelSyncStatus", deviceId);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 100, TimeUnit.MILLISECONDS);
        return parseSyncStatus(response, serverId, deviceId);
    }

    @Override
    public WVPResult<String> deviceBasicConfig(String serverId, Device device, BasicParam basicParam) {
        RedisRpcRequest request = buildRequest("device/deviceBasicConfig", JSONObject.toJSONString(basicParam));
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设置设备基本参数");
    }

    @Override
    public WVPResult<String> deviceVideoParamConfig(String serverId, Device device, VideoParamOpt videoParamOpt) {
        RedisRpcRequest request = buildRequest("device/deviceVideoParamConfig", JSONObject.toJSONString(videoParamOpt));
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设置视频参数");
    }

    @Override
    public WVPResult<Object> deviceConfigQuery(String serverId, Device device, String channelId, String configType) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("deviceId", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("configType", configType);
        RedisRpcRequest request = buildRequest("device/deviceConfigQuery", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "查询设备配置");
    }

    @Override
    public void teleboot(String serverId, Device device) {
        RedisRpcRequest request = buildRequest("device/teleboot", device.getDeviceId());
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        if (response == null) {
            throw new ControllerException(ErrorCode.ERROR486.getCode(), "远程重启失败：目标WVP服务未响应");
        }
        if (response.getStatusCode() != ErrorCode.SUCCESS.getCode()) {
            throw new ControllerException(response.getStatusCode(),
                    response.getBody() == null ? ErrorCode.ERROR100.getMsg() : response.getBody().toString());
        }
    }

    @Override
    public WVPResult<String> recordControl(String serverId, Device device, String channelId, String recordCmdStr) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("recordCmdStr", recordCmdStr);
        RedisRpcRequest request = buildRequest("device/record", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设备录像控制");
    }

    @Override
    public WVPResult<String> guard(String serverId, Device device, String guardCmdStr) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("guardCmdStr", guardCmdStr);
        RedisRpcRequest request = buildRequest("device/guard", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设备布防撤防");
    }

    @Override
    public WVPResult<String> resetAlarm(String serverId, Device device, String channelId, String alarmMethod, String alarmType) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("alarmMethod", alarmMethod);
        jsonObject.put("alarmType", alarmType);
        RedisRpcRequest request = buildRequest("device/resetAlarm", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设备报警复位");
    }

    @Override
    public void iFrame(String serverId, Device device, String channelId) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        RedisRpcRequest request = buildRequest("device/iFrame", jsonObject);
        request.setToId(serverId);
        redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
    }

    @Override
    public WVPResult<String> homePosition(String serverId, Device device, String channelId, Boolean enabled, Integer resetTime, Integer presetIndex) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("enabled", enabled);
        jsonObject.put("resetTime", resetTime);
        jsonObject.put("presetIndex", presetIndex);
        RedisRpcRequest request = buildRequest("device/homePosition", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "设备看守位控制");
    }

    @Override
    public void dragZoomIn(String serverId, Device device, String channelId, int length, int width, int midPointX,
                           int midPointY, int lengthX, int lengthY) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("length", length);
        jsonObject.put("width", width);
        jsonObject.put("midPointX", midPointX);
        jsonObject.put("midPointY", midPointY);
        jsonObject.put("lengthX", lengthX);
        jsonObject.put("lengthY", lengthY);
        RedisRpcRequest request = buildRequest("device/dragZoomIn", jsonObject);
        request.setToId(serverId);
        redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
    }

    @Override
    public void dragZoomOut(String serverId, Device device, String channelId, int length, int width, int midPointX, int midPointY, int lengthX, int lengthY) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        jsonObject.put("length", length);
        jsonObject.put("width", width);
        jsonObject.put("midPointX", midPointX);
        jsonObject.put("midPointY", midPointY);
        jsonObject.put("lengthX", lengthX);
        jsonObject.put("lengthY", lengthY);
        RedisRpcRequest request = buildRequest("device/dragZoomOut", jsonObject);
        request.setToId(serverId);
        redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
    }

    @Override
    public WVPResult<String> deviceStatus(String serverId, Device device) {
        RedisRpcRequest request = buildRequest("device/deviceStatus", device.getDeviceId());
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "查询设备状态");
    }

    @Override
    public WVPResult<Object> deviceInfo(String serverId, Device device) {
        RedisRpcRequest request = buildRequest("device/info", device.getDeviceId());
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "查询设备信息");
    }

    @Override
    public WVPResult<List<Preset>> queryPreset(String serverId, Device device, String channelId) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
        jsonObject.put("channelId", channelId);
        RedisRpcRequest request = buildRequest("device/queryPreset", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 60000, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "查询预置位");
    }

    @Override
    public WVPResult<String> alarm(String serverId, Device device, String startPriority, String endPriority,
                                   String alarmMethod, String alarmType, String startTime, String endTime) {
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("device", device.getDeviceId());
//        jsonObject.put("channelId", channelId);
        jsonObject.put("startPriority", startPriority);
        jsonObject.put("endPriority", endPriority);
        jsonObject.put("alarmMethod", alarmMethod);
        jsonObject.put("alarmType", alarmType);
        jsonObject.put("startTime", startTime);
        jsonObject.put("endTime", endTime);
        RedisRpcRequest request = buildRequest("device/alarm", jsonObject);
        request.setToId(serverId);
        RedisRpcResponse response = redisRpcConfig.request(request, 50, TimeUnit.MILLISECONDS);
        return parseWVPResult(response, "查询设备报警");
    }
}
