package com.genersoft.iot.vmp.gb28181.service;

import com.genersoft.iot.vmp.common.InviteInfo;
import com.genersoft.iot.vmp.common.InviteSessionType;
import com.genersoft.iot.vmp.common.StreamInfo;
import com.genersoft.iot.vmp.service.bean.ErrorCallback;

import java.util.List;

/**
 * 记录国标点播的状态，包括实时预览，下载，录像回放
 */
public interface IInviteStreamService {

    /**
     * 录像下载会话在流离开/设备 BYE 后的保留窗口（毫秒），等待 on_record_mp4 写入下载地址。
     */
    long DOWNLOAD_INVITE_KEEP_MS = 15 * 60 * 1000L;

    /**
     * 更新点播的状态信息
     */
    void updateInviteInfo(InviteInfo inviteInfo);

    void updateInviteInfo(InviteInfo inviteInfo, Long time);

    /**
     * 为缓存中的会话设置保留窗口（最早可回收时间）。
     *
     * <p>用于“流已经离开，但仍需保留会话信息”的场景：录像下载结束后 ZLM 会先注销流、再回调
     * on_record_mp4，下载地址只能在钩子里写入，因此流离开时不能立即删除会话，改为保留一段时间，
     * 到期由 {@code InviteStreamServiceImpl.execute()} 回收。保留窗口是绝对时间戳，即使 WVP 重启
     * 也不会丢失。</p>
     *
     * @param inviteInfo 目标会话（使用 type/channelId/stream 定位缓存条目）
     * @param keepTimeMs 保留时长（毫秒），小于等于 0 时不处理
     */
    void setInviteInfoCleanTime(InviteInfo inviteInfo, long keepTimeMs);

    InviteInfo updateInviteInfoForStream(InviteInfo inviteInfo, String stream);

    /**
     * 获取点播的状态信息
     */
    InviteInfo getInviteInfo(InviteSessionType type, Integer channelId, String stream);

    /**
     * 移除点播的状态信息
     */
    void removeInviteInfo(InviteSessionType type, Integer channelId, String stream);
    /**
     * 移除点播的状态信息
     */
    void removeInviteInfo(InviteInfo inviteInfo);
    /**
     * 移除点播的状态信息
     */
    void removeInviteInfoByDeviceAndChannel(InviteSessionType inviteSessionType, Integer channelId);

    List<InviteInfo> getAllInviteInfo();

    /**
     * 获取点播的状态信息
     */
    InviteInfo getInviteInfoByDeviceAndChannel(InviteSessionType type, Integer channelId);

    /**
     * 获取点播的状态信息
     */
    InviteInfo getInviteInfoByStream(InviteSessionType type, String stream);

    /**
     * 按流名查询会话信息，优先返回点播/回放会话，最后才返回录像下载会话。
     *
     * <p>录像下载会话在流离开后会继续保留一段时间（等待写入下载地址），而下载与回放的流名格式相同
     * （设备_通道_开始时间_结束时间），同一时间段的回放会复用同一个流名。按流名做通配查询时命中顺序
     * 不确定，如果先命中保留中的下载会话，清理动作就会作用到错误的会话上。这个方法的查找顺序固定为
     * PLAY → PLAYBACK → 其余类型，用于流离开、无人观看等清理/判断场景。</p>
     */
    InviteInfo getInviteInfoByStreamPreferPlay(String stream);


    /**
     * 添加一个invite回调
     */
    void once(InviteSessionType type, Integer channelId, String stream,  ErrorCallback<StreamInfo> callback);

    /**
     * 原子注册invite回调并认领点播发起权
     * @return true 表示本次注册是第一个（发起者，负责发起点播），false 表示已有发起者在途，仅需等待结果
     */
    boolean onceAndFirst(InviteSessionType type, Integer channelId, String stream, ErrorCallback<StreamInfo> callback);

    /**
     * 调用一个invite回调
     */
    void call(InviteSessionType type,  Integer channelId, String stream,  int code, String msg, StreamInfo data);

    /**
     * 清空一个设备的所有invite信息
     */
    void clearInviteInfo(String deviceId);

    /**
     * 统计同一个zlm下的国标收流个数
     */
    int getStreamInfoCount(String mediaServerId);

    /**
     * 获取指定媒体节点上正在收流的会话列表
     */
    List<InviteInfo> getInviteInfoList(String mediaServerId);


    /**
     * 获取MediaServer下的流信息
     */
    InviteInfo getInviteInfoBySSRC(String ssrc);

    /**
     * 更新ssrc
     */
    InviteInfo updateInviteInfoForSSRC(InviteInfo inviteInfo, String ssrcInResponse);

    /**
     * 判断流注销事件是否属于旧会话（流实例创建时间早于当前invite会话），
     * 避免停止后重新点播时，旧流的迟到注销事件误清理/误BYE新会话
     * @param inviteInfo 当前流对应的invite信息
     * @param streamCreateStamp 流实例创建时间戳(秒)，来自ZLM on_stream_changed，为null时无法判断
     * @return true 表示事件属于旧会话，应跳过清理
     */
    boolean isStaleStreamDeparture(InviteInfo inviteInfo, Long streamCreateStamp);
}
