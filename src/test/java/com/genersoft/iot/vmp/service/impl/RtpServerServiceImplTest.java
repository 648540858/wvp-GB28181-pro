package com.genersoft.iot.vmp.service.impl;

import com.genersoft.iot.vmp.conf.DynamicTask;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.conf.local.RedisTemplate;
import com.genersoft.iot.vmp.gb28181.bean.Device;
import com.genersoft.iot.vmp.gb28181.bean.DeviceChannel;
import com.genersoft.iot.vmp.gb28181.bean.PlayException;
import com.genersoft.iot.vmp.gb28181.session.SSRCFactory;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.event.hook.Hook;
import com.genersoft.iot.vmp.media.event.hook.HookSubscribe;
import com.genersoft.iot.vmp.media.exception.MediaServerOperationException;
import com.genersoft.iot.vmp.media.service.IMediaServerService;
import com.genersoft.iot.vmp.service.bean.InviteErrorCode;
import com.genersoft.iot.vmp.service.bean.RTPServerParam;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RtpServerServiceImplTest {

    @Mock
    private IMediaServerService mediaServerService;

    @Mock
    private DynamicTask dynamicTask;

    @Mock
    private SSRCFactory ssrcFactory;

    @Mock
    private UserSetting userSetting;

    @Mock
    private HookSubscribe subscribe;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @InjectMocks
    private RtpServerServiceImpl service;

    @Test
    void openCommonRTPServerShouldCleanupAndPropagateRealMediaServerError() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setRtpEnable(true);
        RTPServerParam param = new RTPServerParam(mediaServer, "rtp", "stream-1", 1L, null,
                false, false, false, 0);
        String reason = "媒体服务节点调用失败: 连接ZLM失败, 192.168.1.3:7082, Connection refused";
        when(userSetting.getPlayTimeout()).thenReturn(10_000);
        when(mediaServerService.createRTPServer(eq(mediaServer), anyString(), anyString(), anyLong(),
                any(), anyBoolean(), anyBoolean(), anyBoolean(), any()))
                .thenThrow(new MediaServerOperationException(
                        InviteErrorCode.ERROR_FOR_MEDIA_SERVER_CALL_FAILED.getCode(), reason));

        MediaServerOperationException exception = assertThrows(MediaServerOperationException.class,
                () -> service.openCommonRTPServer(param, (code, msg, data) -> { }));

        assertEquals(InviteErrorCode.ERROR_FOR_MEDIA_SERVER_CALL_FAILED.getCode(), exception.getCode());
        assertEquals(reason, exception.getReason());
        verify(dynamicTask).stop(anyString());
        verify(subscribe).removeSubscribe(any(Hook.class));
    }

    @Test
    void openCommonRTPServerShouldReportSpecificPortFailureInsteadOfResourceExhaustion() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setRtpEnable(true);
        RTPServerParam param = new RTPServerParam(mediaServer, "rtp", "stream-1", 1L, null,
                false, false, false, 0);
        when(userSetting.getPlayTimeout()).thenReturn(10_000);
        when(mediaServerService.createRTPServer(eq(mediaServer), anyString(), anyString(), anyLong(),
                any(), anyBoolean(), anyBoolean(), anyBoolean(), any()))
                .thenReturn(-1);

        MediaServerOperationException exception = assertThrows(MediaServerOperationException.class,
                () -> service.openCommonRTPServer(param, (code, msg, data) -> { }));

        assertTrue(exception.getReason().contains("媒体服务节点未返回可用端口"));
        assertTrue(exception.getReason().contains("port=-1"));
        verify(dynamicTask).stop(anyString());
        verify(subscribe).removeSubscribe(any(Hook.class));
    }

    @Test
    void openGbRTPServerForPlayShouldReportSsrcUnavailable() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        Device device = new Device();
        device.setDeviceId("device-1");
        DeviceChannel channel = new DeviceChannel();
        channel.setDeviceId("channel-1");
        when(ssrcFactory.getPlaySsrc(mediaServer)).thenReturn(null);

        PlayException exception = assertThrows(PlayException.class,
                () -> service.openGbRTPServerForPlay(mediaServer, device, channel, null, false,
                        (code, msg, data) -> { }));

        assertEquals(InviteErrorCode.ERROR_FOR_SSRC_UNAVAILABLE.getCode(), exception.getCode());
        assertTrue(exception.getMsg().contains("SSRC已用尽"));
    }
}
