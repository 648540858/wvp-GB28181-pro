package com.genersoft.iot.vmp.media.service.impl;

import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.service.IMediaNodeServerService;
import com.genersoft.iot.vmp.storager.dao.MediaServerMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MediaServerServiceImplTest {

    @Mock
    private UserSetting userSetting;

    @Mock
    private MediaServerMapper mediaServerMapper;

    @Mock
    private Map<String, IMediaNodeServerService> nodeServerServiceMap;

    @InjectMocks
    private MediaServerServiceImpl mediaServerService;

    @Test
    void addShouldFillCurrentServerIdWhenMissing() {
        when(userSetting.getServerId()).thenReturn("server-1");
        when(mediaServerMapper.queryOne("abl-1")).thenReturn(null);
        when(nodeServerServiceMap.get("abl")).thenReturn(mock(IMediaNodeServerService.class));

        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("abl-1");
        mediaServer.setType("abl");

        mediaServerService.add(mediaServer);

        assertEquals("server-1", mediaServer.getServerId(), "新增媒体节点必须归属当前 WVP");
        verify(mediaServerMapper).add(mediaServer);
    }

    @Test
    void getSnapShouldRejectFileNameOutsideTargetDirectory() {
        IMediaNodeServerService nodeServerService = mock(IMediaNodeServerService.class);
        when(nodeServerServiceMap.get("zlm")).thenReturn(nodeServerService);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setType("zlm");

        // 设备编号、通道编号中携带路径穿越或非法字符
        for (String fileName : List.of("../evil_x.jpg", "x_/../../evil.jpg", "../snap-other/evil_x.jpg", "x\0_y.jpg")) {
            byte[] result = mediaServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, "snap", fileName);
            assertNull(result, "超出快照目录或不合法的文件名必须被拒绝: " + fileName);
        }
        verifyNoInteractions(nodeServerService);
    }

    @Test
    void getSnapShouldKeepNormalFileNameAndNullArguments() {
        IMediaNodeServerService nodeServerService = mock(IMediaNodeServerService.class);
        when(nodeServerServiceMap.get("zlm")).thenReturn(nodeServerService);
        MediaServer mediaServer = new MediaServer();
        mediaServer.setType("zlm");
        byte[] image = {1, 2, 3};
        String fileName = "34020000001320000001_34020000001320000002.jpg";
        when(nodeServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, "snap", fileName)).thenReturn(image);
        when(nodeServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, "snap", null)).thenReturn(image);
        when(nodeServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, null, null)).thenReturn(image);

        assertSame(image, mediaServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, "snap", fileName));
        // 只取图片字节的调用不传文件名，不能被校验拦截
        assertSame(image, mediaServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, "snap", null));
        assertSame(image, mediaServerService.getSnap(mediaServer, "rtp", "stream", 15, 1, null, null));
    }
}
