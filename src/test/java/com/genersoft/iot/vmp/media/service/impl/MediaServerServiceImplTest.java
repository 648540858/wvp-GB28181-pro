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

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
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
}
