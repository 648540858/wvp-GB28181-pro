package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.common.InviteInfo;
import com.genersoft.iot.vmp.common.InviteSessionType;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.common.enums.ChannelDataType;
import com.genersoft.iot.vmp.conf.UserSetting;
import com.genersoft.iot.vmp.gb28181.bean.*;
import com.genersoft.iot.vmp.gb28181.dao.CommonGBChannelMapper;
import com.genersoft.iot.vmp.gb28181.service.IGbChannelPlayService;
import com.genersoft.iot.vmp.gb28181.service.IInviteStreamService;
import com.genersoft.iot.vmp.gb28181.service.IPlatformService;
import com.genersoft.iot.vmp.gb28181.service.ISourceBroadcastService;
import com.genersoft.iot.vmp.gb28181.service.ISourceDownloadService;
import com.genersoft.iot.vmp.gb28181.service.ISourcePlayService;
import com.genersoft.iot.vmp.gb28181.service.ISourcePlaybackService;
import com.genersoft.iot.vmp.vmanager.bean.AudioTalkResult;
import com.genersoft.iot.vmp.service.bean.ErrorCallback;
import com.genersoft.iot.vmp.service.bean.InviteErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.sip.message.Response;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class GbChannelPlayServiceImpl implements IGbChannelPlayService {

    @Autowired
    private UserSetting userSetting;

    @Autowired
    private CommonGBChannelMapper channelMapper;

    @Autowired
    private Map<String, ISourcePlayService> sourcePlayServiceMap;

    @Autowired
    private Map<String, ISourcePlaybackService> sourcePlaybackServiceMap;

    @Autowired
    private Map<String, ISourceDownloadService> sourceDownloadServiceMap;

    @Autowired
    private Map<String, ISourceBroadcastService> sourceBroadcastServiceMap;

    @Autowired
    private IInviteStreamService inviteStreamService;

    @Autowired
    private IPlatformService platformService;


    @Override
    public void startInvite(CommonGBChannel channel, InviteMessageInfo inviteInfo, Platform platform, ErrorCallback<StreamInfo> callback) {
        if (channel == null || inviteInfo == null || callback == null || channel.getDataType() == null) {
            log.warn("[通用通道点播] 参数异常, channel: {}, inviteInfo: {}, callback: {}", channel != null, inviteInfo != null, callback != null);
            throw new PlayException(Response.SERVER_INTERNAL_ERROR, "server internal error");
        }
        log.info("[点播通用通道] 类型：{}， 通道： {}({})", inviteInfo.getSessionName(), channel.getGbName(), channel.getGbDeviceId());

        if ("Play".equalsIgnoreCase(inviteInfo.getSessionName())) {
            play(channel, platform, userSetting.getRecordSip(), callback);
        }else if ("Playback".equals(inviteInfo.getSessionName())) {
            playback(channel, inviteInfo.getStartTime(), inviteInfo.getStopTime(), callback);
        }else if ("Download".equals(inviteInfo.getSessionName())) {
            int downloadSpeed = 4;
            String speedStr = inviteInfo.getDownloadSpeed();
            if (speedStr != null && !speedStr.trim().isEmpty()) {
                try {
                    downloadSpeed = Integer.parseInt(speedStr.trim());
                } catch (NumberFormatException ignored) {
                }
            }
            // 国标通道
            download(channel, inviteInfo.getStartTime(), inviteInfo.getStopTime(), downloadSpeed, callback);
        }else {
            // 不支持的点播方式
            log.error("[点播通用通道] 不支持的点播方式：{}， {}({})", inviteInfo.getSessionName(), channel.getGbName(), channel.getGbDeviceId());
            throw new PlayException(Response.BAD_REQUEST, "bad request");
        }
    }

    @Override
    public void stopInvite(InviteSessionType type, CommonGBChannel channel, String stream) {
        switch (type) {
            case PLAY:
                stopPlay(channel);
                break;
            case PLAYBACK:
                stopPlayback(channel, stream);
                break;
            case DOWNLOAD:
                stopDownload(channel, stream);
                break;
            case BROADCAST:
                stopPlatformBroadcast(channel, stream);
                break;
            default:
                // 通道数据异常
                log.error("[点播通用通道] 类型编号： {} 不支持此类型请求", type);
                throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
    }



    @Override
    public void play(CommonGBChannel channel, Platform platform, Boolean record, ErrorCallback<StreamInfo> callback) {
        log.info("[通用通道] 播放， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourcePlayService sourceChannelPlayService = sourcePlayServiceMap.get(ChannelDataType.PLAY_SERVICE + dataType);
        if (sourceChannelPlayService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持实时流预览", ChannelDataType.getDateTypeDesc(channel.getDataType()));
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        sourceChannelPlayService.play(channel, platform, record, (code, msg, data) -> {
            if (code == InviteErrorCode.SUCCESS.getCode()) {
                // 将流ID记录到数据库
                if (channel.getDataType() != ChannelDataType.GB28181) {
                    channelMapper.updateStream(channel.getGbId(), data.getStream());
                }
            }
            callback.run(code, msg, data);
        });
    }

    @Override
    public void playTimeout(CommonGBChannel channel) {
        if (channel == null || channel.getDataType() == null) {
            return;
        }
        Integer dataType = channel.getDataType();
        ISourcePlayService sourceChannelPlayService = sourcePlayServiceMap.get(ChannelDataType.PLAY_SERVICE + dataType);
        if (sourceChannelPlayService == null) {
            return;
        }
        sourceChannelPlayService.playTimeout(channel);
    }

    @Override
    public void playback(CommonGBChannel channel, Long startTime, Long stopTime, ErrorCallback<StreamInfo> callback) {
        log.info("[通用通道] 回放， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.playback(channel, startTime, stopTime, callback);
    }

    @Override
    public void download(CommonGBChannel channel, Long startTime, Long stopTime, Integer downloadSpeed,
                         ErrorCallback<StreamInfo> callback){
        log.info("[通用通道] 录像下载， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourceDownloadService downloadService = sourceDownloadServiceMap.get(ChannelDataType.DOWNLOAD_SERVICE + dataType);
        if (downloadService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持录像下载", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        downloadService.download(channel, startTime, stopTime, downloadSpeed, callback);
    }

    @Override
    public void stopPlay(CommonGBChannel channel) {
        Integer dataType = channel.getDataType();
        ISourcePlayService sourceChannelPlayService = sourcePlayServiceMap.get(ChannelDataType.PLAY_SERVICE + dataType);
        if (sourceChannelPlayService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持停止实时流", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        sourceChannelPlayService.stopPlay(channel);
        channelMapper.updateStream(channel.getGbId(), null);
    }

    @Override
    public void stopPlayback(CommonGBChannel channel, String stream) {
        log.info("[通用通道] 停止回放， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.stopPlayback(channel, stream);
    }

    @Override
    public void stopDownload(CommonGBChannel channel, String stream) {
        log.info("[通用通道] 停止录像下载， 类型： {}， 编号：{} stream: {}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId(), stream);
        Integer dataType = channel.getDataType();
        ISourceDownloadService downloadService = sourceDownloadServiceMap.get(ChannelDataType.DOWNLOAD_SERVICE + dataType);
        if (downloadService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持录像下载", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        downloadService.stopDownload(channel, stream);
    }

    @Override
    public void playbackPause(CommonGBChannel channel, String stream) {
        log.info("[通用通道] 回放暂停， 类型： {}， 编号：{} stream：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId(), stream);
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放暂停", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.playbackPause(channel, stream);
    }

    @Override
    public void playbackResume(CommonGBChannel channel, String stream) {
        log.info("[通用通道] 回放暂停恢复， 类型： {}， 编号：{} stream：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId(), stream);
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放暂停恢复", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.playbackResume(channel, stream);
    }

    @Override
    public void playbackSeek(CommonGBChannel channel, String stream, long seekTime) {
        log.info("[通用通道] 回放拖动播放， 类型： {}， 编号：{} stream：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId(), stream);
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放暂停恢复", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.playbackSeek(channel, stream, seekTime);
    }

    @Override
    public void playbackSpeed(CommonGBChannel channel, String stream, Double speed) {
        log.info("[通用通道] 回放倍速播放， 类型： {}， 编号：{} stream：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId(), stream);
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放暂停恢复", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.playbackSpeed(channel, stream, speed);
    }

    @Override
    public void queryRecord(CommonGBChannel channel, String startTime, String endTime, ErrorCallback<List<CommonRecordInfo>> callback) {
        log.info("[通用通道] 录像查询， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourcePlaybackService playbackService = sourcePlaybackServiceMap.get(ChannelDataType.PLAYBACK_SERVICE + dataType);
        if (playbackService == null) {
            // 通道数据异常
            log.error("[点播通用通道] 类型编号： {} 不支持回放暂停恢复", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        playbackService.queryRecord(channel, startTime, endTime, callback);
    }

    @Override
    public void getSnap(CommonGBChannel channel, ErrorCallback<byte[]> callback) {
        log.info("[通用通道] 获取快照， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourcePlayService sourceChannelPlayService = sourcePlayServiceMap.get(ChannelDataType.PLAY_SERVICE + dataType);
        if (sourceChannelPlayService == null) {
            // 通道数据异常
            log.error("[通用通道] 获取快照 类型编号： {} 不支持实时流预览相关服务", ChannelDataType.getDateTypeDesc(channel.getDataType()));
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        sourceChannelPlayService.getSnap(channel, callback);
    }

    @Override
    public AudioTalkResult startTalk(CommonGBChannel channel) {
        log.info("[通用通道] 开始对讲， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourceBroadcastService broadcastService = sourceBroadcastServiceMap.get(ChannelDataType.BROADCAST_SERVICE + dataType);
        if (broadcastService == null) {
            log.error("[通用通道] 类型编号： {} 不支持对讲", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        return broadcastService.startTalk(channel);
    }

    @Override
    public void stopTalk(CommonGBChannel channel) {
        log.info("[通用通道] 停止对讲， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourceBroadcastService broadcastService = sourceBroadcastServiceMap.get(ChannelDataType.BROADCAST_SERVICE + dataType);
        if (broadcastService == null) {
            log.error("[通用通道] 类型编号： {} 不支持对讲", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        broadcastService.stopTalk(channel);
    }

    @Override
    public AudioTalkResult startBroadcast(CommonGBChannel channel) {
        log.info("[通用通道] 开始喊话， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourceBroadcastService broadcastService = sourceBroadcastServiceMap.get(ChannelDataType.BROADCAST_SERVICE + dataType);
        if (broadcastService == null) {
            log.error("[通用通道] 类型编号： {} 不支持喊话", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        return broadcastService.startBroadcast(channel);
    }

    @Override
    public void stopBroadcast(CommonGBChannel channel) {
        log.info("[通用通道] 停止喊话， 类型： {}， 编号：{}", ChannelDataType.getDateTypeDesc(channel.getDataType()), channel.getGbDeviceId());
        Integer dataType = channel.getDataType();
        ISourceBroadcastService broadcastService = sourceBroadcastServiceMap.get(ChannelDataType.BROADCAST_SERVICE + dataType);
        if (broadcastService == null) {
            log.error("[通用通道] 类型编号： {} 不支持喊话", dataType);
            throw new PlayException(Response.BUSY_HERE, "channel not support");
        }
        broadcastService.stopBroadcast(channel);
    }

    /**
     * 停止平台来源的语音喊话。
     *
     * <p>平台级联喊话的 InviteInfo 由 PlatformServiceImpl 写入，必须走平台 BYE 才能正确释放；
     * 设备侧喊话不会写入 INVITE_PREFIX，查不到时回退到原有的设备侧停止逻辑。</p>
     */
    private void stopPlatformBroadcast(CommonGBChannel channel, String stream) {
        InviteInfo inviteInfo = inviteStreamService.getInviteInfo(InviteSessionType.BROADCAST, channel.getGbId(), stream);
        StreamInfo streamInfo = inviteInfo == null ? null : inviteInfo.getStreamInfo();
        if (streamInfo == null || streamInfo.getMediaServer() == null) {
            stopBroadcast(channel);
            return;
        }
        Platform platform = platformService.queryPlatformByServerGBId(inviteInfo.getDeviceId());
        if (platform == null) {
            log.warn("[停止喊话] 未找到来源平台, channelDbId={}, stream={}", channel.getGbId(), stream);
            throw new PlayException(Response.SERVER_INTERNAL_ERROR, "喊话来源平台不存在");
        }
        log.info("[通用通道] 停止平台喊话， 平台：{}， 通道：{}， 流：{}",
                platform.getServerGBId(), channel.getGbDeviceId(), inviteInfo.getStream());
        platformService.stopBroadcast(platform, channel, streamInfo.getApp(),
                inviteInfo.getStream() != null ? inviteInfo.getStream() : streamInfo.getStream(),
                true, streamInfo.getMediaServer());
    }
}
