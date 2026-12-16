package com.genersoft.iot.vmp.vmanager.bean;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.media.bean.MediaInfo;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class StreamContentTest {

    /** 点播响应中的 mediaInfo 不应再携带 MediaServer，更不能带出 secret。 */
    @Test
    void mediaInfoDoesNotExposeMediaServer() {
        MediaServer mediaServer = new MediaServer();
        mediaServer.setId("zlm-1");
        mediaServer.setSecret("raw-secret");

        MediaInfo mediaInfo = new MediaInfo();
        mediaInfo.setApp("rtp");
        mediaInfo.setStream("stream-1");
        mediaInfo.setMediaServer(mediaServer);
        mediaInfo.setVideoCodec("H265");

        StreamInfo streamInfo = new StreamInfo();
        streamInfo.setApp("rtp");
        streamInfo.setStream("stream-1");
        streamInfo.setMediaServer(mediaServer);
        streamInfo.setMediaInfo(mediaInfo);

        StreamContent content = new StreamContent(streamInfo);
        String json = JSON.toJSONString(content);
        JSONObject jsonObject = JSON.parseObject(json);
        JSONObject mediaInfoJson = jsonObject.getJSONObject("mediaInfo");

        assertEquals("zlm-1", content.getMediaServerId());
        assertEquals("H265", content.getMediaInfo().getVideoCodec());
        assertFalse(mediaInfoJson.containsKey("mediaServer"));
        assertFalse(json.contains("raw-secret"));
        // 转换过程不能修改内部 MediaInfo，否则会影响 Redis 和后续媒体节点操作
        assertEquals("raw-secret", mediaInfo.getMediaServer().getSecret());
    }
}
