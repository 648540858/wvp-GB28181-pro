package com.genersoft.iot.vmp.gb28181.transmit.event.request.impl;

import com.genersoft.iot.vmp.common.InviteInfo;
import com.genersoft.iot.vmp.common.InviteSessionType;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.conf.exception.SsrcTransactionNotFoundException;
import com.genersoft.iot.vmp.gb28181.bean.*;
import com.genersoft.iot.vmp.gb28181.service.*;
import com.genersoft.iot.vmp.gb28181.session.AudioBroadcastManager;
import com.genersoft.iot.vmp.gb28181.session.SipInviteSessionManager;
import com.genersoft.iot.vmp.gb28181.transmit.SIPProcessorObserver;
import com.genersoft.iot.vmp.gb28181.transmit.cmd.ISIPCommander;
import com.genersoft.iot.vmp.gb28181.transmit.event.request.ISIPRequestProcessor;
import com.genersoft.iot.vmp.gb28181.transmit.event.request.SIPRequestProcessorParent;
import com.genersoft.iot.vmp.media.bean.MediaInfo;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.service.IMediaServerService;
import com.genersoft.iot.vmp.service.IReceiveRtpServerService;
import com.genersoft.iot.vmp.service.ISendRtpServerService;
import com.genersoft.iot.vmp.service.redisMsg.IRedisRpcService;
import com.genersoft.iot.vmp.storager.IRedisCatchStorage;
import gov.nist.javax.sip.message.SIPRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sip.InvalidArgumentException;
import javax.sip.RequestEvent;
import javax.sip.SipException;
import javax.sip.header.CallIdHeader;
import javax.sip.message.Response;
import java.text.ParseException;
import java.util.Objects;

/**
 * SIP命令类型： BYE请求
 */
@Slf4j
@Component
public class ByeRequestProcessor extends SIPRequestProcessorParent implements InitializingBean, ISIPRequestProcessor {

	private final String method = "BYE";

	@Autowired
	private ISIPCommander cmder;

	@Autowired
	private ISendRtpServerService sendRtpServerService;

	@Autowired
	private IRedisCatchStorage redisCatchStorage;

	@Autowired
	private IInviteStreamService inviteStreamService;

	@Autowired
	private IPlatformService platformService;

	@Autowired
	private IDeviceService deviceService;

	@Autowired
	private IDeviceChannelService deviceChannelService;

	@Autowired
	private AudioBroadcastManager audioBroadcastManager;

	@Autowired
	private IGbChannelService channelService;

	@Autowired
	private IMediaServerService mediaServerService;

	@Autowired
	private SIPProcessorObserver sipProcessorObserver;

	@Autowired
	private SipInviteSessionManager sessionManager;

	@Autowired
	private IPlayService playService;

	@Autowired
	private UserSetting userSetting;

	@Autowired
	private IRedisRpcService redisRpcService;

	@Autowired
	private IReceiveRtpServerService receiveRtpServerService;


	@Override
	public void afterPropertiesSet() throws Exception {
		// 添加消息处理的订阅
		sipProcessorObserver.addRequestProcessor(method, this);
	}

	/**
	 * 处理BYE请求
	 */
	@Override
	public void process(RequestEvent evt) {
		SIPRequest request = (SIPRequest) evt.getRequest();
		try {
			responseAck(request, Response.OK);
		} catch (SipException | InvalidArgumentException | ParseException e) {
			log.error("[回复BYE信息失败]，{}", e.getMessage());
		}
		CallIdHeader callIdHeader = (CallIdHeader)evt.getRequest().getHeader(CallIdHeader.NAME);
		SendRtpInfo sendRtpItem =  sendRtpServerService.queryByCallId(callIdHeader.getCallId());

		// 收流端发送的停止
		if (sendRtpItem != null){
			CommonGBChannel channel = channelService.getOne(sendRtpItem.getChannelId());
			log.info("[收到bye] 来自{}，停止通道：{}, 类型： {}, callId: {}", sendRtpItem.getTargetId(), channel.getGbDeviceId(), sendRtpItem.getPlayType(), callIdHeader.getCallId());

			String streamId = sendRtpItem.getStream();
			log.info("[收到bye] 停止推流：{}, 媒体节点： {}", streamId, sendRtpItem.getMediaServerId());

			if (sendRtpItem.getPlayType().equals(InviteStreamType.PUSH)) {
				// 不是本平台的就发送redis消息让其他wvp停止发流
				Platform platform = platformService.queryPlatformByServerGBId(sendRtpItem.getTargetId());
				if (platform != null) {
					redisCatchStorage.sendPlatformStopPlayMsg(sendRtpItem, platform, channel);
					if (!userSetting.getServerId().equals(sendRtpItem.getServerId())) {
						redisRpcService.stopSendRtp(sendRtpItem.getCallId());
						sendRtpServerService.deleteByCallId(sendRtpItem.getCallId());
					}else {
						MediaServer mediaServer = mediaServerService.getOne(sendRtpItem.getMediaServerId());
						sendRtpServerService.deleteByCallId(callIdHeader.getCallId());
						if (mediaServer != null) {
							mediaServerService.stopSendRtp(mediaServer, sendRtpItem.getApp(), sendRtpItem.getStream(), sendRtpItem.getSsrc());
						}
					}
				}else {
					log.info("[上级平台停止观看] 未找到平台{}的信息，发送redis消息失败", sendRtpItem.getTargetId());
				}
			}else {
				MediaServer mediaInfo = mediaServerService.getOne(sendRtpItem.getMediaServerId());
				sendRtpServerService.delete(sendRtpItem);
				mediaServerService.stopSendRtp(mediaInfo, sendRtpItem.getApp(), sendRtpItem.getStream(), sendRtpItem.getSsrc());
			}
			if (sendRtpItem.getServerId().equals(userSetting.getServerId())) {
				MediaServer mediaServer = mediaServerService.getOne(sendRtpItem.getMediaServerId());
				if (mediaServer != null) {
					AudioBroadcastCatch audioBroadcastCatch = audioBroadcastManager.get(sendRtpItem.getChannelId());
					if (audioBroadcastCatch != null && audioBroadcastCatch.getSipTransactionInfo().getCallId().equals(callIdHeader.getCallId())) {
						// 来自上级平台的停止对讲
						log.info("[停止对讲] 来自上级，平台：{}, 通道：{}", sendRtpItem.getTargetId(), sendRtpItem.getChannelId());
						audioBroadcastManager.del(sendRtpItem.getChannelId());
					}

					MediaInfo mediaInfo = mediaServerService.getMediaInfo(mediaServer, sendRtpItem.getApp(), streamId);

					if (mediaInfo != null && mediaInfo.getReaderCount() <= 0) {
						log.info("[收到bye] {} 无其它观看者，通知设备停止推流", streamId);
						if (sendRtpItem.getPlayType().equals(InviteStreamType.PLAY)) {
							Device device = deviceService.getDeviceByDeviceId(sendRtpItem.getTargetId());
							if (device == null) {
								log.info("[收到bye] {} 通知设备停止推流时未找到设备信息", streamId);
								return;
							}
							DeviceChannel deviceChannel = deviceChannelService.getOneForSourceById(sendRtpItem.getChannelId());
							if (deviceChannel == null) {
								log.info("[收到bye] {} 通知设备停止推流时未找到通道信息", streamId);
								return;
							}
							try {
								log.info("[停止点播] {}/{}", sendRtpItem.getTargetId(), sendRtpItem.getChannelId());
								cmder.streamByeCmd(device, deviceChannel.getDeviceId(), sendRtpItem.getApp(), sendRtpItem.getStream(), null, null);
							} catch (InvalidArgumentException | ParseException | SipException |
									 SsrcTransactionNotFoundException e) {
								log.error("[收到bye] {} 无其它观看者，通知设备停止推流， 发送BYE失败 {}",streamId, e.getMessage());
							}
						}
					}
				}
			} else {
				// TODO 流再其他wvp上时应该通知这个wvp停止推流和发送BYE

			}
		}
		// 可能是设备发送的停止
		SsrcTransaction ssrcTransaction = sessionManager.getSsrcTransactionByCallId(callIdHeader.getCallId());
		if (ssrcTransaction == null) {
			return;
		}
		log.info("[收到bye] 来自：{}, 通道: {}, 类型： {}", ssrcTransaction.getDeviceId(), ssrcTransaction.getChannelId(), ssrcTransaction.getType());
		// TODO 结束点播 避免等待

		try {
			if (ssrcTransaction.getPlatformId() != null ) {
				Platform platform = platformService.queryPlatformByServerGBId(ssrcTransaction.getPlatformId());
				if (InviteSessionType.BROADCAST.equals(ssrcTransaction.getType())) {
					log.info("[收到bye] 上级停止语音对讲，来自：{}, 通道已停止推流: {}", ssrcTransaction.getPlatformId(), ssrcTransaction.getChannelId());
					CommonGBChannel channel = channelService.getOne(ssrcTransaction.getChannelId());
					if (channel == null) {
						log.info("[收到bye] 未找到通道，上级：{}， 通道：{}", ssrcTransaction.getPlatformId(), ssrcTransaction.getChannelId());
						return;
					}
					String mediaServerId = ssrcTransaction.getMediaServerId();
					if (platform != null) {
						platformService.stopBroadcast(platform, channel, ssrcTransaction.getApp(), ssrcTransaction.getStream(), false,
								mediaServerService.getOne(mediaServerId));
					}
					DeviceChannel deviceChannel = deviceChannelService.getOneForSourceById(channel.getGbId());
					Device device = deviceService.getDevice(channel.getDataDeviceId());
					playService.stopAudioBroadcast(device, deviceChannel);
				} else if (ssrcTransaction.getType() != null) {
					InviteInfo inviteInfo = inviteStreamService.getInviteInfo(ssrcTransaction.getType(),
							ssrcTransaction.getChannelId(), ssrcTransaction.getStream());
					if (inviteInfo != null
							&& Objects.equals(inviteInfo.getStream(), ssrcTransaction.getStream())) {
						inviteStreamService.removeInviteInfo(inviteInfo);
						if (inviteInfo.getStreamInfo() != null) {
							receiveRtpServerService.closeRTPServer(
									inviteInfo.getStreamInfo().getMediaServer(),
									inviteInfo.getStreamInfo().getApp(),
									inviteInfo.getStreamInfo().getStream());
						}
					}
				}

			}else {
				cleanupDeviceInviteSession(ssrcTransaction);
			}
		} finally {
			// 无论业务清理是否成功，事务都必须移除；即使设备/通道已被删除也要清掉。
			String removeCallId = ssrcTransaction.getCallId();
			if (removeCallId == null && ssrcTransaction.getSipTransactionInfo() != null) {
				removeCallId = ssrcTransaction.getSipTransactionInfo().getCallId();
			}
			sessionManager.removeByCallId(removeCallId);
		}
	}

	/**
	 * 清理设备侧发来的 BYE 对应的点播会话。
	 */
	void cleanupDeviceInviteSession(SsrcTransaction ssrcTransaction) {
		Device device = deviceService.getDeviceByDeviceId(ssrcTransaction.getDeviceId());
		if (device == null) {
			log.info("[收到bye] 未找到设备：{} ", ssrcTransaction.getDeviceId());
			return;
		}
		DeviceChannel channel = deviceChannelService.getOneForSourceById(ssrcTransaction.getChannelId());
		if (channel == null) {
			log.info("[收到bye] 未找到通道，设备：{}， 通道：{}", ssrcTransaction.getDeviceId(), ssrcTransaction.getChannelId());
			return;
		}
		if (ssrcTransaction.getType() == null) {
			log.warn("[收到bye] 事务缺少类型，仅清理事务: callId={}", ssrcTransaction.getCallId());
			return;
		}
		switch (ssrcTransaction.getType()){
			case PLAY:
			case PLAYBACK:
			case DOWNLOAD:
				try {
					InviteInfo inviteInfo = inviteStreamService.getInviteInfoByDeviceAndChannel(ssrcTransaction.getType(), channel.getId());
					if (inviteInfo != null
							&& Objects.equals(inviteInfo.getStream(), ssrcTransaction.getStream())) {
						deviceChannelService.stopPlay(channel.getId());
						if (inviteInfo.getType() == InviteSessionType.DOWNLOAD && inviteInfo.getStreamInfo() != null) {
							// 录像下载正常结束：保留会话等待 on_record_mp4 写入下载地址，不能立即删除
							inviteStreamService.setInviteInfoCleanTime(inviteInfo, IInviteStreamService.DOWNLOAD_INVITE_KEEP_MS);
							log.info("[收到bye] 录像下载结束，保留会话 {} 分钟等待写入下载地址: stream={}, deviceId={}, channelId={}",
									IInviteStreamService.DOWNLOAD_INVITE_KEEP_MS / (60 * 1000), inviteInfo.getStream(),
									inviteInfo.getDeviceId(), inviteInfo.getChannelId());
						} else {
							inviteStreamService.removeInviteInfo(inviteInfo);
						}
						if (inviteInfo.getStreamInfo() != null) {
							receiveRtpServerService.closeRTPServer(inviteInfo.getStreamInfo().getMediaServer(), inviteInfo.getStreamInfo().getApp(), inviteInfo.getStreamInfo().getStream());
						}
					}
				} catch (Exception e) {
					log.error("[BYE处理] 清理Invite异常: type={}, channelId={}", ssrcTransaction.getType(), channel.getId(), e);
				}
				break;
			case BROADCAST:
			case TALK:
				// 查找来源的对讲设备，发送停止
				Device sourceDevice = deviceService.getDeviceByChannelId(ssrcTransaction.getChannelId());
				AudioBroadcastCatch audioBroadcastCatch = audioBroadcastManager.get(channel.getId());
				if (sourceDevice != null) {
					playService.stopAudioBroadcast(sourceDevice, channel);
				}
				if (audioBroadcastCatch != null) {
					// 来自上级平台的停止对讲
					log.info("[停止对讲] 来自上级，平台：{}, 通道：{}", ssrcTransaction.getDeviceId(), channel.getDeviceId());
					audioBroadcastManager.del(channel.getId());
				}
				break;
		}
	}
}
