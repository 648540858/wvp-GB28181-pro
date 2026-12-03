package com.genersoft.iot.vmp.media.service;

import com.genersoft.iot.vmp.common.CommonCallback;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.gb28181.bean.SendRtpInfo;
import com.genersoft.iot.vmp.gb28181.bean.TalkRtpInfo;
import com.genersoft.iot.vmp.media.bean.MediaInfo;
import com.genersoft.iot.vmp.media.bean.MediaServer;
import com.genersoft.iot.vmp.media.bean.RecordInfo;
import com.genersoft.iot.vmp.service.bean.*;
import com.genersoft.iot.vmp.streamProxy.bean.StreamProxy;
import com.genersoft.iot.vmp.vmanager.bean.WVPResult;

import java.util.List;
import java.util.Map;

/**
 * 媒体服务节点
 */
public interface IMediaServerService {

    List<MediaServer> getAllOnlineList();

    List<MediaServer> getAll();

    List<MediaServer> getAllFromDatabaseWithOutDefault();

    List<MediaServer> getAllOnline();

    MediaServer getOne(String generalMediaServerId);

    void syncCatchFromDatabase();

    MediaServer getMediaServerForMinimumLoad(Boolean hasAssist);

    void updateVmServer(List<MediaServer>  mediaServerItemList);

    void closeRTPServer(MediaServer mediaServerItem, String app, String streamId);

    void closeRTPServer(MediaServer mediaServerItem, String app, String streamId, CommonCallback<Boolean> callback);

    Boolean updateRtpServerSSRC(MediaServer mediaServerItem, String app, String streamId, String ssrc);

    void clearRTPServer(MediaServer mediaServerItem);

    void update(MediaServer mediaSerItem);

    void addCount(String mediaServerId);

    void removeCount(String mediaServerId);

    void clearMediaServerForOnline();

    void add(MediaServer mediaSerItem);

    void resetOnlineServerItem(MediaServer serverItem);

    MediaServer checkMediaServer(String ip, int port, String secret, String type);

    boolean checkMediaRecordServer(String ip, int port);

    void delete(MediaServer mediaServer);

    MediaServer getOneFromCluster(String mediaServerId);

    MediaServer getDefaultMediaServer();

    MediaServerLoad getLoad(MediaServer mediaServerItem);

    List<MediaServer> getAllWithAssistPort();

    MediaServer getOneFromDatabase(String id);

    boolean stopSendRtp(MediaServer mediaInfo, String app, String stream, String ssrc);

    boolean initStopSendRtp(MediaServer mediaInfo, String app, String stream, String ssrc);

    boolean deleteRecordDirectory(MediaServer mediaServerItem, String app, String stream, String date, String fileName);

    /**
     * 获取媒体节点上的流列表。
     *
     * @param mediaInfo 媒体节点
     * @param app       应用名，为 null 时不限制
     * @param stream    流 ID，为 null 时不限制
     * @param callId    呼叫 ID，可为 null
     * @return 流列表；返回 {@code null} 表示查询失败（节点不可达、接口异常等），
     *         返回空集合表示查询成功但节点上确实没有流。
     *         调用方必须区分这两种情况，不能在 {@code null} 时按“没有流”处理。
     */
    List<StreamInfo> getMediaList(MediaServer mediaInfo, String app, String stream, String callId);

    Boolean connectRtpServer(MediaServer mediaServerItem, String address, int port, String app, String stream);

    byte[] getSnap(MediaServer mediaServer, String app, String stream, int timeoutSec, int expireSec, String path, String fileName);

    MediaInfo getMediaInfo(MediaServer mediaServerItem, String app, String stream);

    Boolean pauseRtpCheck(MediaServer mediaServerItem, String streamKey);

    boolean resumeRtpCheck(MediaServer mediaServerItem, String streamKey);

    String getFfmpegCmd(MediaServer mediaServer, String cmdKey);

    void closeStreams(MediaServer mediaServerItem, String app, String stream);

    WVPResult<String> addStreamProxy(MediaServer mediaServerItem, String app, String stream, String url, boolean enableAudio, boolean enableMp4, String rtpType, Integer timeout);

    Boolean delFFmpegSource(MediaServer mediaServerItem, String streamKey);

    Boolean delStreamProxy(MediaServer mediaServerItem, String streamKey);

    Map<String, String> getFFmpegCMDs(MediaServer mediaServer);

    /**
     * 根据应用名和流ID获取播放地址, 通过zlm接口检查是否存在
     * @param app
     * @param stream
     * @return
     */
    StreamInfo getStreamInfoByAppAndStreamWithCheck(String app, String stream, String mediaServerId,String addr, boolean authority);


    /**
     * 根据应用名和流ID获取播放地址, 通过zlm接口检查是否存在, 返回的ip使用远程访问ip，适用与zlm与wvp在一台主机的情况
     * @param app
     * @param stream
     * @return
     */
    StreamInfo getStreamInfoByAppAndStreamWithCheck(String app, String stream, String mediaServerId, boolean authority);

    /**
     * 根据应用名和流ID获取播放地址, 只是地址拼接
     * @param app
     * @param stream
     * @return
     */
    StreamInfo getStreamInfoByAppAndStream(MediaServer mediaServerItem, String app, String stream, MediaInfo mediaInfo, String callId);

    /**
     * 根据应用名和流ID获取播放地址, 只是地址拼接，返回的ip使用远程访问ip，适用与zlm与wvp在一台主机的情况
     * @param app
     * @param stream
     * @return
     */
    StreamInfo getStreamInfoByAppAndStream(MediaServer mediaServer, String app, String stream, MediaInfo mediaInfo, String addr, String callId, boolean isPlay);

    Boolean isStreamReady(MediaServer mediaServer, String rtp, String streamId);

    Integer startSendRtpPassive(MediaServer mediaServer, SendRtpInfo sendRtpItem, Integer timeout);

    Integer startSendRtpTalk(MediaServer mediaServer, TalkRtpInfo talkRtpInfo, Integer timeout);

    void startSendRtp(MediaServer mediaServer, SendRtpInfo sendRtpItem);

    MediaServer getMediaServerByAppAndStream(String app, String stream);

    Long updateDownloadProcess(MediaServer mediaServerItem, String app, String stream);

    String startProxy(MediaServer mediaServer, StreamProxy streamProxy);

    void stopProxy(MediaServer mediaServer, String streamKey, String type);

    StreamInfo getMediaByAppAndStream(String app, String stream);

    int createRTPServer(MediaServer mediaServerItem, String app, String streamId, long ssrc, Integer port, boolean onlyAuto, boolean disableAudio, boolean reUsePort, Integer tcpMode);

    List<String> listRtpServer(MediaServer mediaServer);

    void loadMP4FileForDate(MediaServer mediaServer, String app, String stream, String datePath, String dateDir, ErrorCallback<StreamInfo> callback);

    void seekRecordStamp(MediaServer mediaServer, String app, String stream, Double stamp, String schema);

    void setRecordSpeed(MediaServer mediaServer, String app, String stream, Integer speed, String schema);

    DownloadFileInfo getDownloadFilePath(MediaServer mediaServer, RecordInfo recordInfo, String downloadKey);

    void loadMP4File(MediaServer mediaServer, String app, String stream, String filePath, String fileName, ErrorCallback<StreamInfo> callback);

    void deleteDefault();

}
