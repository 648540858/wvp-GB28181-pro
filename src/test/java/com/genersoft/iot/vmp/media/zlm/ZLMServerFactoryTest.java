package com.genersoft.iot.vmp.media.zlm;

import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.exception.MediaServerOperationException;
import com.genersoft.iot.vmp.media.zlm.dto.ZLMResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

@ExtendWith(MockitoExtension.class)
class ZLMServerFactoryTest {

    @Mock
    private ZLMRESTfulUtils zlmresTfulUtils;

    @InjectMocks
    private ZLMServerFactory factory;

    @Test
    void createRTPServerShouldThrowWithZlmMessageWhenOpenRtpServerFailed() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        ZLMResult<?> rtpInfo = new ZLMResult<>();
        rtpInfo.setCode(0);
        rtpInfo.setExist(false);
        ZLMResult<?> openResult = new ZLMResult<>();
        openResult.setCode(-1);
        openResult.setMsg("端口监听失败");
        doReturn(rtpInfo).when(zlmresTfulUtils).getRtpInfo(mediaServer, "stream-1");
        doReturn(openResult).when(zlmresTfulUtils).openRtpServer(any(MediaServer.class), any());

        MediaServerOperationException exception = assertThrows(MediaServerOperationException.class,
                () -> factory.createRTPServer(mediaServer, "rtp", "stream-1", 1L, null,
                        false, false, false, 0));

        assertTrue(exception.getReason().contains("创建RTP Server失败"));
        assertTrue(exception.getReason().contains("端口监听失败"));
    }

    @Test
    void createRTPServerShouldThrowWhenGetRtpInfoFailed() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        ZLMResult<?> rtpInfo = new ZLMResult<>();
        rtpInfo.setCode(-1);
        rtpInfo.setMsg("查询失败");
        doReturn(rtpInfo).when(zlmresTfulUtils).getRtpInfo(mediaServer, "stream-1");

        MediaServerOperationException exception = assertThrows(MediaServerOperationException.class,
                () -> factory.createRTPServer(mediaServer, "rtp", "stream-1", 1L, null,
                        false, false, false, 0));

        assertTrue(exception.getReason().contains("查询RTP Server失败"));
        assertTrue(exception.getReason().contains("查询失败"));
    }
}
