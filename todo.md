# Redis 多 WVP 问题 TODO

前提：多个 WVP 共用同一个 MySQL，各实例订阅相同的 Redis 频道。

## 已完成

- [x] `VM_MSG_PUSH_STREAM_LIST_CHANGE` 多实例并发插入冲突
  - `RedisPushStreamListMsgListener.onMessage` 增加集群选主，只让一个实例处理消息；
  - `StreamPushServiceImpl.batchUpdateForRedisMsg` 去掉二次选主，避免心跳漂移导致无人写库；
  - 监听器内 insert / update 分开 try-catch，插入失败不再阻断更新。

## P0

- [ ] **RPC 定向请求失效**
  - 位置：`conf/redis/RedisRpcConfig.java:115-160`
  - 问题：`if (myId.equals(request.getToId()))` 与 `else` 分支代码相同，`toId` 不生效，所有非发送方实例都会执行 RPC。
  - 修复：`toId != null && !toId.equals(myId)` 时直接 return。
  - 重点影响：`channel/play`、`playback`、`download`、`streamProxy/play|stop`、`streamPush/play`。
  - 补充：`PlayServiceImpl.play(CommonGBChannel...)`（`1877-1892`）缺少 `device.serverId` 校验。

- [ ] **RPC 响应路由 / SN 冲突**
  - 位置：`conf/redis/RedisRpcConfig.java:107-113, 162-175, 185, 207-233`
  - 问题：响应 `toId` 设为响应者自己而非请求者 `fromId`；`sn = random(1..1000)` 多实例并发容易碰撞；`subscribe()` 在 sn 已存在时返回 null 会 NPE；重复响应会让 `SynchronousQueue.offer(..., 2s)` 阻塞 RPC 消费循环。
  - 修复：响应只回请求者；`sn` 全局唯一；`subscribe` 冲突处理；响应投递改为非阻塞。

- [ ] **其它广播消息的 SY 外部通知重复**
  - 已完成 `VM_MSG_PUSH_STREAM_LIST_CHANGE`，仍需处理：
    - `VM_MSG_PUSH_STREAM_STATUS_CHANGE` 的 ON/OFF；
    - `VM_MSG_STREAM_PUSH_CLOSE` 的 OFF。
  - 位置：`web/custom/service/CameraChannelService.java:121-295, 258-311`
  - 方案：与列表消息一致，在对应监听器 `onMessage` 做单实例选主，并去掉 service 内部的二次选主；或只让一个节点开启 `sy.enable`。

## P1

- [ ] **推流状态消息缺少时间戳判断**
  - 位置：`service/redisMsg/RedisPushStreamStatusMsgListener.java:80-95`
  - `StreamPushItemFromRedis.timeStamp` 未使用，乱序消息会覆盖新状态。
  - 修复：入库前比较时间戳，旧消息直接忽略。

- [ ] **启动时全量状态请求风暴**
  - 位置：`service/redisMsg/RedisPushStreamStatusMsgListener.java:103-120`
  - 每个实例启动都会发 `VM_MSG_GET_ALL_ONLINE_REQUESTED` 并起 5 秒全离线兜底。
  - 修复：只让选主实例发送；或增加请求去重。

- [ ] **关闭推流消息所有实例都写库/发事件**
  - 位置：`service/redisMsg/RedisCloseStreamMsgListener.java:32-36, 59`；`streamPush/service/impl/StreamPushServiceImpl.java:266-304`
  - 非归属实例拿不到本地 media server，但仍会 `pushing=false`、通道离线、发 OFF。
  - 修复：监听器做单实例选主，只让一个实例做 DB 更新和 OFF 通知。

- [ ] **GPS 重复落库**
  - 位置：`service/redisMsg/RedisGpsMsgListener.java:84-97`
  - 每个实例的 2 秒任务都会把同一批 GPS 写一次 DB（数据相同，N 倍写入）。
  - 修复：落库任务加选主/分布式锁；或只保留一个实例的 GPS 缓存 key。

## P2

- [x] **分组增量变更没有选主**
  - 位置：`service/redisMsg/RedisGroupChangeListener.java:51-55, 79-123, 185-203`
  - `add` 时两个实例用随机编号插入同一个 alias，产生同别名不同编号的重复分组。
  - 修复：`RedisGroupChangeListener.onMessage` 增加单实例选主；`wvp_common_group.alias` 增加唯一索引；
    `add` 捕获 `DuplicateKeyException` 按已存在处理；`queryGroupByAlias` 增加 `ORDER BY id LIMIT 1` 防御历史脏数据。
  - 更新脚本直接创建唯一索引；如库里已有重复别名，需要先手工清理，否则建索引会失败。

- [ ] **推流列表更新不覆盖元数据**
  - 位置：`service/redisMsg/RedisPushStreamListMsgListener.java:118-126`
  - 只更新 `gbId/name/status`，`manufacturer/model/ptzType` 被忽略。
  - 修复：更新时一并赋值。

- [ ] **ADD 事件 gbId 可能为 0**
  - 位置：`streamPush/service/impl/StreamPushServiceImpl.java:436-447`；`gb28181/service/impl/GbChannelServiceImpl.java:375-397`
  - `batchUpsert` 不回填 channel 主键，`StreamPush.buildCommonGBChannel()` 的 `gbId` 仍为 0。
  - 影响：`PlatformChannelServiceImpl` 按 `gbId` 查平台关联，ADD 通知可能查不到平台；`CameraChannelService.queryCameraChannelByIds` 也按 `gbId` 查，SY ADD 可能为空。
  - 修复：upsert 后回查 channel 主键，再发布 ADD 事件。

- [ ] **通道 upsert 不更新 `data_device_id`**
  - 位置：`gb28181/dao/provider/MysqlCommonChannelUpsertProvider.java:27-44`
  - 命中已存在的 `gb_device_id` 时，`data_device_id` 保持旧值，可能导致 stream_push 与 channel 解除关联。
  - 修复：`ON DUPLICATE KEY UPDATE` 增加 `data_device_id=VALUES(data_device_id)`。

- [ ] **插入行 `server_id` 为空**
  - 位置：`streamPush/service/impl/StreamPushServiceImpl.java:436-447`；`streamPush/dao/StreamPushMapper.java:66-74`
  - 依赖后续推流上线时 `updatePushStatus` 补 `serverId`。
  - 修复：插入时写入归属实例的 `serverId`。

- [ ] **`app+stream` 直接拼接 key**
  - 位置：`service/redisMsg/RedisPushStreamListMsgListener.java:93`；`streamPush/dao/StreamPushMapper.java:108-113`
  - 存在歧义（`"10"+"001"` 与 `"100"+"01"`）。
  - 修复：使用 `app + "_" + stream` 或二元 key。

## 验证清单

- [ ] 两个 WVP 同时收到同一条 `VM_MSG_PUSH_STREAM_LIST_CHANGE`，只有一个实例打印处理日志，不再抛 `DuplicateKeyException`。
- [ ] 新老混合的消息中，更新部分仍然能落库。
- [ ] `sy.enable` 下同一次通道变化只收到一份 `VM_MSG_MOBILE_CHANNEL` / `VM_MSG_MEMBER_STATUS_CHANNEL`。
- [ ] 定向 RPC（点播/回放/停止）只由目标 WVP 执行，非目标实例不产生 SIP 信令。
