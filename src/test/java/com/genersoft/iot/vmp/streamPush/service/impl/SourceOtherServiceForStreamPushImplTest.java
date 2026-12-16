package com.genersoft.iot.vmp.streamPush.service.impl;

import com.genersoft.iot.vmp.streamPush.bean.StreamPush;
import com.genersoft.iot.vmp.streamPush.service.IStreamPushService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SourceOtherServiceForStreamPushImplTest {

    @Mock
    private IStreamPushService streamPushService;

    @InjectMocks
    private SourceOtherServiceForStreamPushImpl service;

    @Test
    void gbStreamShouldReturnNullSoOtherServicesCanHandleIt() {
        assertNull(service.closeStreamOnNoneReader("mediaServer", "rtp", "34020000001320000001_34020000001310000001", "hls"));
    }

    @Test
    void knownPushStreamShouldNotBeClosed() {
        when(streamPushService.getPush("live", "stream-1")).thenReturn(new StreamPush());

        assertEquals(Boolean.FALSE, service.closeStreamOnNoneReader("mediaServer", "live", "stream-1", "hls"));
    }

    @Test
    void unknownStreamShouldReturnNullSoOtherServicesCanHandleIt() {
        when(streamPushService.getPush("live", "stream-2")).thenReturn(null);

        assertNull(service.closeStreamOnNoneReader("mediaServer", "live", "stream-2", "hls"));
    }
}
