package com.genersoft.iot.vmp.gb28181.bean;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 收流弹窗行，继承 DeviceChannel，额外携带运行态会话字段。
 * 这些字段来自 Redis 收流会话，不入库。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "收流弹窗行")
public class StreamChannelRow extends DeviceChannel {

    @Schema(description = "收流会话类型：PLAY/PLAYBACK/DOWNLOAD/BROADCAST")
    private String inviteType;

    @Schema(description = "收流会话的流ID")
    private String inviteStream;

    @Schema(description = "下载进度，仅 DOWNLOAD 类型有值")
    private Double progress;

    @Schema(description = "通道已被删除，仅残留会话占位行使用")
    private boolean channelDeleted;
}