package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.gb28181.service.IDeviceChannelService;
import com.genersoft.iot.vmp.gb28181.service.IInviteStreamService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SourceOtherServiceForGbImplTest {

    @Mock
    private IInviteStreamService inviteStreamService;

    @Mock
    private IDeviceChannelService deviceChannelService;

    @Mock
    private UserSetting userSetting;

    @InjectMocks
    private SourceOtherServiceForGbImpl service;

    @Test
    void orphanGbStreamShouldCloseWhenStreamOnDemandEnabled() {
        String stream = "34020000001320000001_34020000001310000001";
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(stream)).thenReturn(null);
        when(userSetting.getStreamOnDemand()).thenReturn(true);

        assertTrue(service.closeStreamOnNoneReader("mediaServer", "rtp", stream, "hls"));
    }

    @Test
    void orphanGbStreamShouldKeepWhenStreamOnDemandDisabled() {
        String stream = "34020000001320000001_34020000001310000001";
        when(inviteStreamService.getInviteInfoByStreamPreferPlay(stream)).thenReturn(null);
        when(userSetting.getStreamOnDemand()).thenReturn(false);

        assertFalse(service.closeStreamOnNoneReader("mediaServer", "rtp", stream, "hls"));
    }
}
