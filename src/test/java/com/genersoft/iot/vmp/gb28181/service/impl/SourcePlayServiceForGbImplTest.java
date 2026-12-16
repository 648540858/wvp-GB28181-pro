package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.conf.exception.ControllerException;
import com.genersoft.iot.vmp.gb28181.bean.CommonGBChannel;
import com.genersoft.iot.vmp.gb28181.service.IPlayService;
import com.genersoft.iot.vmp.vmanager.bean.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;

@ExtendWith(MockitoExtension.class)
class SourcePlayServiceForGbImplTest {

    @Mock
    private IPlayService deviceChannelPlayService;

    @InjectMocks
    private SourcePlayServiceForGbImpl service;

    @Test
    void controllerExceptionShouldForwardRealCodeAndMessage() {
        CommonGBChannel channel = new CommonGBChannel();
        String message = "媒体服务节点调用失败: 连接ZLM失败, 192.168.1.3:7082, Connection refused";
        doThrow(new ControllerException(ErrorCode.ERROR100.getCode(), message))
                .when(deviceChannelPlayService).play(eq(channel), isNull(), any());

        AtomicInteger codeRef = new AtomicInteger();
        AtomicReference<String> msgRef = new AtomicReference<>();
        service.play(channel, null, null, (code, msg, data) -> {
            codeRef.set(code);
            msgRef.set(msg);
        });

        assertEquals(ErrorCode.ERROR100.getCode(), codeRef.get());
        assertEquals(message, msgRef.get());
    }
}
