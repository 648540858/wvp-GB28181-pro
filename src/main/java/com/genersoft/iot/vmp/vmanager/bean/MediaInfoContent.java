package com.genersoft.iot.vmp.vmanager.bean;

import com.genersoft.iot.vmp.media.bean.MediaInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.util.Map;

/**
 * 对外返回的视频信息。
 * 不包含 MediaServer，避免向前端返回 secret 等内部节点信息。
 */
@Data
@Schema(description = "视频信息")
public class MediaInfoContent {

    @Schema(description = "应用名")
    private String app;

    @Schema(description = "流ID")
    private String stream;

    @Schema(description = "协议")
    private String schema;

    @Schema(description = "观看人数")
    private Integer readerCount;

    @Schema(description = "视频编码类型")
    private String videoCodec;

    @Schema(description = "视频宽度")
    private Integer width;

    @Schema(description = "视频高度")
    private Integer height;

    @Schema(description = "FPS")
    private Integer fps;

    @Schema(description = "丢包率")
    private Integer loss;

    @Schema(description = "音频编码类型")
    private String audioCodec;

    @Schema(description = "音频通道数")
    private Integer audioChannels;

    @Schema(description = "音频采样率")
    private Integer audioSampleRate;

    @Schema(description = "时长")
    private Long duration;

    @Schema(description = "在线")
    private Boolean online;

    @Schema(description = "unknown = 0,rtmp_push=1,rtsp_push=2,rtp_push=3,pull=4,ffmpeg_pull=5,mp4_vod=6,device_chn=7,rtc_push=8")
    private Integer originType;

    @Schema(description = "originType的文本描述")
    private String originTypeStr;

    @Schema(description = "产生流的源流地址")
    private String originUrl;

    @Schema(description = "存活时间，单位秒")
    private Long aliveSecond;

    @Schema(description = "数据产生速度，单位byte/s")
    private Long bytesSpeed;

    @Schema(description = "鉴权参数")
    private String callId;

    @Schema(description = "额外参数")
    private Map<String, String> paramMap;

    @Schema(description = "服务ID")
    private String serverId;

    /**
     * 从内部 MediaInfo 转换为对外响应对象。
     * 目标类没有 mediaServer 属性，BeanUtils 不会复制该字段。
     */
    public static MediaInfoContent from(MediaInfo source) {
        if (source == null) {
            return null;
        }
        MediaInfoContent target = new MediaInfoContent();
        BeanUtils.copyProperties(source, target);
        return target;
    }
}
