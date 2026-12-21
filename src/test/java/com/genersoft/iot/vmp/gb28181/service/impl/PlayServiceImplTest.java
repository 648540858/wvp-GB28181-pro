package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.common.InviteInfo;
import com.genersoft.iot.vmp.common.InviteSessionStatus;
import com.genersoft.iot.vmp.common.InviteSessionType;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.common.enums.MediaStreamUtil;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.gb28181.bean.Device;
import com.genersoft.iot.vmp.gb28181.bean.DeviceChannel;
import com.genersoft.iot.vmp.gb28181.bean.PlayException;
import com.genersoft.iot.vmp.gb28181.service.IDeviceChannelService;
import com.genersoft.iot.vmp.gb28181.service.IDeviceService;
import com.genersoft.iot.vmp.gb28181.service.IDialogTerminationService;
import com.genersoft.iot.vmp.gb28181.service.IInviteStreamService;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.bean.RecordInfo;
import com.genersoft.iot.vmp.media.event.media.MediaDepartureEvent;
import com.genersoft.iot.vmp.media.exception.MediaServerOperationException;
import com.genersoft.iot.vmp.media.service.IMediaServerService;
import com.genersoft.iot.vmp.service.ICloudRecordService;
import com.genersoft.iot.vmp.service.IReceiveRtpServerService;
import com.genersoft.iot.vmp.service.ISendRtpServerService;
import com.genersoft.iot.vmp.service.bean.CloudRecordItem;
import com.genersoft.iot.vmp.service.bean.DownloadFileInfo;
import com.genersoft.iot.vmp.service.bean.InviteErrorCode;
import com.genersoft.iot.vmp.storager.IRedisCatchStorage;
import com.genersoft.iot.vmp.vmanager.bean.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流离开事件的处理测试。
 *
 * <p>重点覆盖录像下载会话的保留逻辑：ZLM 先注销流、再回调 on_record_mp4，
 * 下载地址依赖 InviteInfo 存活，所以下载会话不能在流离开时被立即删除。</p>
 */
@ExtendWith(MockitoExtension.class)
class PlayServiceImplTest {

    private static final String DEVICE_ID = "34020000001320000001";
    private static final String CHANNEL_GB_ID = "34020000001320000002";
    /** 回放/下载流名格式：设备_通道_开始时间_结束时间 */
    private static final String STREAM = DEVICE_ID + "_" + CHANNEL_GB_ID + "_20260101120000_20260101130000";
    private static final Integer CHANNEL_ID = 1;
    /** 与 IInviteStreamService.DOWNLOAD_INVITE_KEEP_MS 保持一致：录像下载会话的保留窗口 */
    private static final long DOWNLOAD_INVITE_KEEP_MS = 15 * 60 * 1000L;

    @Mock
    private IInviteStreamService inviteStreamService;

    @Mock
    private IDeviceService deviceService;

    @Mock
    private IDeviceChannelService deviceChannelService;

    @Mock
    private IDialogTerminationService dialogTerminationService;

    @Mock
    private ISendRtpServerService sendRtpServerService;

    @Mock
    private IReceiveRtpServerService receiveRtpServerService;

    @Mock
    private IRedisCatchStorage redisCatchStorage;

    @Mock
    private IMediaServerService mediaServerService;

    @Mock
    private ICloudRecordService cloudRecordService;

    @Mock
    private UserSetting userSetting;

    @InjectMocks
    private PlayServiceImpl playService;

    @Test
    void downloadDepartureShouldKeepInviteInfoUntilDownloadAddressIsReady() {
        InviteInfo inviteInfo = downloadInviteInfo();
        when(sendRtpServerService.queryByStream(anyString())).thenReturn(Collections.emptyList());
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(STREAM)).thenReturn(inviteInfo);
        when(inviteStreamService.isStaleStreamDeparture(eq(inviteInfo), any())).thenReturn(false);
        when(deviceService.getDeviceByDeviceId(DEVICE_ID)).thenReturn(new Device());
        when(deviceChannelService.getOneForSourceById(CHANNEL_ID)).thenReturn(new DeviceChannel());

        playService.onApplicationEvent(departureEvent());

        // 会话被保留，并设置了保留窗口；BYE 与收流端口释放仍然执行
        verify(inviteStreamService, never()).removeInviteInfo(any(InviteInfo.class));
        verify(inviteStreamService).setInviteInfoCleanTime(eq(inviteInfo), eq(DOWNLOAD_INVITE_KEEP_MS));
        verify(dialogTerminationService).stopDeviceByStream(any(Device.class), any(DeviceChannel.class),
                eq(MediaStreamUtil.RTP_APP), eq(STREAM));
        verify(receiveRtpServerService).closeRTPServer(any(MediaServer.class),
                eq(MediaStreamUtil.RTP_APP), eq(STREAM));
    }

    @Test
    void playDepartureShouldRemoveInviteInfoImmediately() {
        InviteInfo inviteInfo = downloadInviteInfo();
        inviteInfo.setType(InviteSessionType.PLAY);
        when(sendRtpServerService.queryByStream(anyString())).thenReturn(Collections.emptyList());
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(STREAM)).thenReturn(inviteInfo);
        when(inviteStreamService.isStaleStreamDeparture(eq(inviteInfo), any())).thenReturn(false);
        when(deviceService.getDeviceByDeviceId(DEVICE_ID)).thenReturn(new Device());
        when(deviceChannelService.getOneForSourceById(CHANNEL_ID)).thenReturn(new DeviceChannel());

        playService.onApplicationEvent(departureEvent());

        verify(inviteStreamService).removeInviteInfo(inviteInfo);
        verify(inviteStreamService, never()).setInviteInfoCleanTime(any(InviteInfo.class), anyLong());
    }

    @Test
    void downloadDepartureWithoutStreamShouldRemoveInviteInfo() {
        InviteInfo inviteInfo = downloadInviteInfo();
        inviteInfo.setStreamInfo(null);
        when(sendRtpServerService.queryByStream(anyString())).thenReturn(Collections.emptyList());
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(STREAM)).thenReturn(inviteInfo);
        when(inviteStreamService.isStaleStreamDeparture(eq(inviteInfo), any())).thenReturn(false);
        when(deviceService.getDeviceByDeviceId(DEVICE_ID)).thenReturn(new Device());
        when(deviceChannelService.getOneForSourceById(CHANNEL_ID)).thenReturn(new DeviceChannel());

        playService.onApplicationEvent(departureEvent());

        // 没有建立过流的下载没有下载地址可写，保持原有的立即清理
        verify(inviteStreamService).removeInviteInfo(inviteInfo);
        verify(inviteStreamService, never()).setInviteInfoCleanTime(any(InviteInfo.class), anyLong());
    }

    @Test
    void departureShouldCleanPlaybackSessionWhenDownloadIsRetainedWithSameStream() {
        InviteInfo playbackInviteInfo = downloadInviteInfo();
        playbackInviteInfo.setType(InviteSessionType.PLAYBACK);
        when(sendRtpServerService.queryByStream(anyString())).thenReturn(Collections.emptyList());
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(STREAM)).thenReturn(playbackInviteInfo);
        when(inviteStreamService.isStaleStreamDeparture(eq(playbackInviteInfo), any())).thenReturn(false);
        when(deviceService.getDeviceByDeviceId(DEVICE_ID)).thenReturn(new Device());
        when(deviceChannelService.getOneForSourceById(CHANNEL_ID)).thenReturn(new DeviceChannel());

        playService.onApplicationEvent(departureEvent());

        // 命中的是回放会话，必须按回放清理，不能把保留中的下载会话清掉
        verify(inviteStreamService).removeInviteInfo(playbackInviteInfo);
        verify(inviteStreamService, never()).setInviteInfoCleanTime(any(InviteInfo.class), anyLong());
    }

    @Test
    void staleDepartureShouldBeSkipped() {
        InviteInfo inviteInfo = downloadInviteInfo();
        when(sendRtpServerService.queryByStream(anyString())).thenReturn(Collections.emptyList());
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(STREAM)).thenReturn(inviteInfo);
        when(inviteStreamService.isStaleStreamDeparture(eq(inviteInfo), any())).thenReturn(true);

        playService.onApplicationEvent(departureEvent());

        verify(inviteStreamService, never()).removeInviteInfo(any(InviteInfo.class));
        verify(inviteStreamService, never()).setInviteInfoCleanTime(any(InviteInfo.class), anyLong());
        verify(dialogTerminationService, never()).stopDeviceByStream(any(), any(), anyString(), anyString());
    }

    @Test
    void replayWhenStreamMissingShouldTerminateOldDeviceDialog() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setStreamMode("UDP");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setStatus(true);
        InviteInfo staleInviteInfo = playingInviteInfo(mediaServer);

        when(redisCatchStorage.getDevice(DEVICE_ID)).thenReturn(device);
        when(deviceChannelService.getOneForSource(DEVICE_ID, CHANNEL_GB_ID)).thenReturn(channel);
        when(inviteStreamService.getInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID))
                .thenReturn(staleInviteInfo);
        when(mediaServerService.isStreamReady(mediaServer, MediaStreamUtil.RTP_APP, STREAM)).thenReturn(false);
        when(inviteStreamService.onceAndFirst(eq(InviteSessionType.PLAY), eq(CHANNEL_ID), isNull(), any()))
                .thenReturn(false);

        playService.play(mediaServer, DEVICE_ID, CHANNEL_GB_ID, null, (code, msg, data) -> { });

        // 流已不存在，重新点播前必须先终止设备侧的旧会话
        verify(dialogTerminationService).stopDevice(device, channel, InviteSessionType.PLAY, null);
        verify(receiveRtpServerService).closeRTPServer(mediaServer, MediaStreamUtil.RTP_APP, STREAM);
        verify(deviceChannelService).stopPlay(CHANNEL_ID);
        verify(inviteStreamService).removeInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID);
    }

    @Test
    void replayWhenOnlyStaleReadyInviteInfoShouldTerminateOldDialogAfterClaim() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setStreamMode("UDP");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setStatus(true);
        InviteInfo staleInviteInfo = InviteInfo.getInviteInfo(DEVICE_ID, CHANNEL_ID, STREAM, null,
                "mediaServer", null, null, "UDP", InviteSessionType.PLAY, InviteSessionStatus.ready);

        when(redisCatchStorage.getDevice(DEVICE_ID)).thenReturn(device);
        when(deviceChannelService.getOneForSource(DEVICE_ID, CHANNEL_GB_ID)).thenReturn(channel);
        when(inviteStreamService.getInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID))
                .thenReturn(null, staleInviteInfo);
        when(inviteStreamService.onceAndFirst(eq(InviteSessionType.PLAY), eq(CHANNEL_ID), isNull(), any()))
                .thenReturn(true);
        when(mediaServerService.getOne("mediaServer")).thenReturn(mediaServer);

        playService.play(mediaServer, DEVICE_ID, CHANNEL_GB_ID, null, (code, msg, data) -> { });

        verify(dialogTerminationService).stopDevice(device, channel, InviteSessionType.PLAY, null);
        verify(receiveRtpServerService).closeRTPServer(mediaServer, MediaStreamUtil.RTP_APP, STREAM);
        verify(inviteStreamService, atLeastOnce()).removeInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID);
        verify(deviceChannelService).stopPlay(CHANNEL_ID);
    }

    @Test
    void residualZlmStreamWithoutInviteInfoShouldBeClosedBeforeNewInvite() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setStreamMode("UDP");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setStatus(true);
        String streamId = DEVICE_ID + "_" + CHANNEL_GB_ID;

        when(redisCatchStorage.getDevice(DEVICE_ID)).thenReturn(device);
        when(deviceChannelService.getOneForSource(DEVICE_ID, CHANNEL_GB_ID)).thenReturn(channel);
        when(inviteStreamService.getInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID))
                .thenReturn(null);
        when(inviteStreamService.onceAndFirst(eq(InviteSessionType.PLAY), eq(CHANNEL_ID), isNull(), any()))
                .thenReturn(true);
        when(mediaServerService.isStreamReady(mediaServer, MediaStreamUtil.RTP_APP, streamId)).thenReturn(true);

        playService.play(mediaServer, DEVICE_ID, CHANNEL_GB_ID, null, (code, msg, data) -> { });

        // 即使 Redis 中没有旧 InviteInfo，也要先关闭 ZLM 上的同名残留流
        verify(dialogTerminationService).stopDevice(device, channel, InviteSessionType.PLAY, null);
        verify(receiveRtpServerService).closeRTPServer(mediaServer, MediaStreamUtil.RTP_APP, streamId);
        verify(deviceChannelService).stopPlay(CHANNEL_ID);
        verify(inviteStreamService, atLeastOnce()).removeInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID);
    }

    @Test
    void mediaServerHttpFailureShouldReportRealReasonInsteadOfResourceExhaustion() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setStreamMode("UDP");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setStatus(true);
        String reason = "媒体服务节点调用失败: 连接ZLM失败, 192.168.1.3:7082, Connection refused";

        when(redisCatchStorage.getDevice(DEVICE_ID)).thenReturn(device);
        when(deviceChannelService.getOneForSource(DEVICE_ID, CHANNEL_GB_ID)).thenReturn(channel);
        when(inviteStreamService.getInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID))
                .thenReturn(null);
        when(inviteStreamService.onceAndFirst(eq(InviteSessionType.PLAY), eq(CHANNEL_ID), isNull(), any()))
                .thenReturn(true);
        when(receiveRtpServerService.openGbRTPServerForPlay(eq(mediaServer), eq(device), eq(channel),
                isNull(), anyBoolean(), any()))
                .thenThrow(new MediaServerOperationException(
                        InviteErrorCode.ERROR_FOR_MEDIA_SERVER_CALL_FAILED.getCode(), reason));

        playService.play(mediaServer, DEVICE_ID, CHANNEL_GB_ID, null, (code, msg, data) -> { });

        verify(inviteStreamService).call(InviteSessionType.PLAY, CHANNEL_ID, null,
                InviteErrorCode.ERROR_FOR_MEDIA_SERVER_CALL_FAILED.getCode(), reason, null);
        verify(inviteStreamService).removeInviteInfoByDeviceAndChannel(InviteSessionType.PLAY, CHANNEL_ID);
        verify(inviteStreamService, never()).call(InviteSessionType.PLAY, CHANNEL_ID, null,
                InviteErrorCode.ERROR_FOR_RESOURCE_EXHAUSTION.getCode(),
                InviteErrorCode.ERROR_FOR_RESOURCE_EXHAUSTION.getMsg(), null);
    }

    @Test
    void playShouldRejectOfflineMediaServerWithUnifiedMessage() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setStatus(false);

        PlayException exception = assertThrows(PlayException.class,
                () -> playService.play(mediaServer, DEVICE_ID, CHANNEL_GB_ID, null, (code, msg, data) -> { }));

        assertEquals(ErrorCode.ERROR100.getCode(), exception.getCode());
        assertEquals("无可用zlm", exception.getMsg());
    }

    @Test
    void playBackShouldRejectOfflineSelectedMediaServerWithUnifiedMessage() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setServerId("server-1");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setStatus(false);

        when(userSetting.getServerId()).thenReturn("server-1");
        when(mediaServerService.getMediaServerForMinimumLoad(null)).thenReturn(mediaServer);

        PlayException exception = assertThrows(PlayException.class,
                () -> playService.playBack(device, channel, "2026-01-01 12:00:00", "2026-01-01 13:00:00",
                        (code, msg, data) -> { }));

        assertEquals(ErrorCode.ERROR100.getCode(), exception.getCode());
        assertEquals("无可用zlm", exception.getMsg());
    }

    @Test
    void downloadShouldReportOfflineMediaServerViaCallback() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setServerId("server-1");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setStatus(false);
        int[] resultCode = {Integer.MIN_VALUE};
        String[] resultMsg = {null};

        when(userSetting.getServerId()).thenReturn("server-1");
        when(mediaServerService.getMediaServerForMinimumLoad(null)).thenReturn(mediaServer);

        playService.download(device, channel, "2026-01-01 12:00:00", "2026-01-01 13:00:00", 1,
                (code, msg, data) -> {
                    resultCode[0] = code;
                    resultMsg[0] = msg;
                });

        assertEquals(ErrorCode.ERROR100.getCode(), resultCode[0]);
        assertEquals("无可用zlm", resultMsg[0]);
    }

    @Test
    void getDownLoadInfoFallbackShouldUseCloudRecordWhenInviteInfoMissing() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);

        CloudRecordItem item = new CloudRecordItem();
        item.setApp(MediaStreamUtil.RTP_APP);
        item.setStream(STREAM);
        item.setMediaServerId("ZLMEDIAKIT");
        item.setFileName("2026-01-01-12-00-00-0.mp4");
        item.setFilePath("/www/record/test.mp4");
        item.setStartTime(1000L);
        item.setEndTime(2000L);
        item.setTimeLen(1000.0);
        item.setFileSize(1024L);

        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("ZLMEDIAKIT");
        DownloadFileInfo fileInfo = new DownloadFileInfo();
        fileInfo.setHttpPath("http://127.0.0.1/download/test.mp4");

        when(inviteStreamService.getInviteInfo(InviteSessionType.DOWNLOAD, CHANNEL_ID, STREAM)).thenReturn(null);
        when(redisCatchStorage.getStreamAuthorityInfo(MediaStreamUtil.RTP_APP, STREAM)).thenReturn(null);
        when(cloudRecordService.getAllList(null, MediaStreamUtil.RTP_APP, STREAM, null, null, null, null, null))
                .thenReturn(List.of(item));
        when(mediaServerService.getOne("ZLMEDIAKIT")).thenReturn(mediaServer);
        when(mediaServerService.getDownloadFilePath(eq(mediaServer), any(RecordInfo.class), anyString()))
                .thenReturn(fileInfo);

        StreamInfo result = playService.getDownLoadInfo(device, channel, STREAM);

        assertNotNull(result, "InviteInfo 已回收时应能从云录像表兜底返回下载地址");
        assertEquals(1.0, result.getProgress());
        assertSame(fileInfo, result.getDownLoadFilePath());
        assertEquals(STREAM, result.getStream());
        assertEquals("ZLMEDIAKIT", result.getServerId());
    }

    @Test
    void playTimeoutShouldCleanOldSessionAndReleaseClaim() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setServerId("server-1");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        InviteInfo inviteInfo = playingInviteInfo(mediaServer);
        inviteInfo.setType(InviteSessionType.PLAY);

        when(userSetting.getServerId()).thenReturn("server-1");
        when(inviteStreamService.getInviteInfo(InviteSessionType.PLAY, CHANNEL_ID, null)).thenReturn(inviteInfo);

        playService.playTimeout(device, channel);

        verify(dialogTerminationService).stopDevice(device, channel, InviteSessionType.PLAY, null);
        verify(inviteStreamService).removeInviteInfo(inviteInfo);
        verify(deviceChannelService).stopPlay(CHANNEL_ID);
        verify(receiveRtpServerService).closeRTPServer(mediaServer, MediaStreamUtil.RTP_APP, STREAM);
        verify(inviteStreamService).call(InviteSessionType.PLAY, CHANNEL_ID, null,
                InviteErrorCode.ERROR_FOR_INVITE_TIMEOUT.getCode(),
                InviteErrorCode.ERROR_FOR_INVITE_TIMEOUT.getMsg(), null);
    }

    @Test
    void playTimeoutShouldCloseRtpServerWhenNoStreamInfoYet() {
        Device device = new Device();
        device.setDeviceId(DEVICE_ID);
        device.setServerId("server-1");
        DeviceChannel channel = new DeviceChannel();
        channel.setId(CHANNEL_ID);
        channel.setDeviceId(CHANNEL_GB_ID);
        MediaServer mediaServer = new MediaServer();
        InviteInfo inviteInfo = InviteInfo.getInviteInfo(DEVICE_ID, CHANNEL_ID, STREAM, null,
                "mediaServer", null, null, "UDP", InviteSessionType.PLAY, InviteSessionStatus.ready);

        when(userSetting.getServerId()).thenReturn("server-1");
        when(inviteStreamService.getInviteInfo(InviteSessionType.PLAY, CHANNEL_ID, null)).thenReturn(inviteInfo);
        when(mediaServerService.getOne("mediaServer")).thenReturn(mediaServer);

        playService.playTimeout(device, channel);

        verify(receiveRtpServerService).closeRTPServer(mediaServer, MediaStreamUtil.RTP_APP, STREAM);
        verify(inviteStreamService).call(InviteSessionType.PLAY, CHANNEL_ID, null,
                InviteErrorCode.ERROR_FOR_INVITE_TIMEOUT.getCode(),
                InviteErrorCode.ERROR_FOR_INVITE_TIMEOUT.getMsg(), null);
    }

    private InviteInfo playingInviteInfo(MediaServer mediaServer) {
        InviteInfo inviteInfo = InviteInfo.getInviteInfo(DEVICE_ID, CHANNEL_ID, STREAM, null,
                "mediaServer", null, null, "UDP", InviteSessionType.PLAY, InviteSessionStatus.ok);
        StreamInfo streamInfo = new StreamInfo();
        streamInfo.setApp(MediaStreamUtil.RTP_APP);
        streamInfo.setStream(STREAM);
        streamInfo.setMediaServer(mediaServer);
        inviteInfo.setStreamInfo(streamInfo);
        inviteInfo.setCreateTime(System.currentTimeMillis());
        return inviteInfo;
    }

    private MediaDepartureEvent departureEvent() {
        MediaDepartureEvent event = new MediaDepartureEvent(this);
        event.setApp(MediaStreamUtil.RTP_APP);
        event.setStream(STREAM);
        event.setSchema("rtsp");
        event.setCreateStamp(System.currentTimeMillis() / 1000);
        return event;
    }

    private InviteInfo downloadInviteInfo() {
        InviteInfo inviteInfo = InviteInfo.getInviteInfo(DEVICE_ID, CHANNEL_ID, STREAM, null, "mediaServer",
                null, null, "UDP", InviteSessionType.DOWNLOAD, InviteSessionStatus.ok);
        StreamInfo streamInfo = new StreamInfo();
        streamInfo.setApp(MediaStreamUtil.RTP_APP);
        streamInfo.setStream(STREAM);
        streamInfo.setMediaServer(new MediaServer());
        inviteInfo.setStreamInfo(streamInfo);
        inviteInfo.setCreateTime(System.currentTimeMillis());
        return inviteInfo;
    }
}
