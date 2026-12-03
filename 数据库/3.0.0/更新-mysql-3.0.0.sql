/*
* 20260606 添加用户默认密码标记字段（默认密码强制修改）
*/
ALTER TABLE wvp_user ADD default_password bool default false COMMENT '是否使用默认密码';
-- 仅当 admin 的密码仍是默认密码时才标记 default_password=TRUE，已改过密码的不强制
UPDATE wvp_user
SET default_password = TRUE
WHERE username = 'admin'
  AND password = '21232f297a57a5a743894a0e4a801fc3';

/*
* 20261019 录像计划条目表字段改名，避免使用数据库关键字 start / stop
*/
ALTER TABLE wvp_record_plan_item CHANGE `start` start_time int COMMENT '开始时间（分钟）';
ALTER TABLE wvp_record_plan_item CHANGE `stop` stop_time int COMMENT '结束时间（分钟）';

/*
* 20261203 分组别名唯一约束
*/
ALTER TABLE wvp_common_group ADD UNIQUE INDEX uk_common_group_alias (alias);
