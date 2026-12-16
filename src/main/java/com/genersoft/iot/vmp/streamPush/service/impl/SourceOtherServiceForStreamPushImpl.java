package com.genersoft.iot.vmp.streamPush.service.impl;

import com.genersoft.iot.vmp.common.enums.ChannelDataType;
import com.genersoft.iot.vmp.common.enums.MediaStreamUtil;
import com.genersoft.iot.vmp.gb28181.bean.MobilePosition;
import com.genersoft.iot.vmp.gb28181.service.ISourceOtherService;
import com.genersoft.iot.vmp.streamPush.bean.StreamPush;
import com.genersoft.iot.vmp.streamPush.service.IStreamPushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service(ChannelDataType.OTHER_SERVICE + ChannelDataType.STREAM_PUSH)
@RequiredArgsConstructor
public class SourceOtherServiceForStreamPushImpl implements ISourceOtherService {


    private final IStreamPushService streamPushService;

    @Override
    public Boolean closeStreamOnNoneReader(String mediaServerId, String app, String stream, String schema) {
        if (MediaStreamUtil.isGB28181(app, stream)) {
            // 国标流由国标服务处理，不能在这里提前返回结果截断后续服务
            return null;
        }
        StreamPush streamPush = streamPushService.getPush(app, stream);
        if (streamPush != null) {
            // 推流服务不需要关闭流
            return false;
        }
        return null;
    }

    @Override
    public Boolean addChannelIdForMobilePosition(List<? extends MobilePosition> mobilePositionList) {
        // 推流服务不需要处理移动位置的通道ID
        return true;
    }
}
