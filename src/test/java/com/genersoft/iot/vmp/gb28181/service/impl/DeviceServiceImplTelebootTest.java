package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.gb28181.bean.Device;
import com.genersoft.iot.vmp.gb28181.transmit.cmd.ISIPCommander;
import com.genersoft.iot.vmp.service.redisMsg.IRedisRpcService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 设备不在本节点时，命令只经 RPC 转发给设备所属节点，本节点不能再直接向设备下发一次。
 */
@ExtendWith(MockitoExtension.class)
class DeviceServiceImplTelebootTest {

    private static final String LOCAL_SERVER_ID = "server-1";

    @Mock
    private UserSetting userSetting;

    @Mock
    private ISIPCommander sipCommander;

    @Mock
    private IRedisRpcService redisRpcService;

    @InjectMocks
    private DeviceServiceImpl deviceService;

    @Test
    void teleboot_deviceOnOtherNode_onlyForwardedByRpc() throws Exception {
        when(userSetting.getServerId()).thenReturn(LOCAL_SERVER_ID);
        Device device = remoteDevice();

        deviceService.teleboot(device);

        verify(redisRpcService).teleboot("server-2", device);
        verify(sipCommander, never()).teleBootCmd(device);
    }

    @Test
    void teleboot_deviceOnLocalNode_sendCommandLocally() throws Exception {
        when(userSetting.getServerId()).thenReturn(LOCAL_SERVER_ID);
        Device device = new Device();
        device.setServerId(LOCAL_SERVER_ID);

        deviceService.teleboot(device);

        verify(sipCommander).teleBootCmd(device);
        verify(redisRpcService, never()).teleboot(LOCAL_SERVER_ID, device);
    }

    private Device remoteDevice() {
        Device device = new Device();
        device.setServerId("server-2");
        return device;
    }
}
