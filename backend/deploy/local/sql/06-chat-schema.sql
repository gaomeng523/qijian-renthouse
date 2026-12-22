-- ============================================================
-- 租房系统 第 6 步：在线咨询模块表结构（会话表 + 消息记录表）
-- 对应数据库：renthousejava_dev
-- 可重复执行（IF NOT EXISTS）
-- ============================================================
SET NAMES utf8mb4;
USE `renthousejava_dev`;

-- 1. 咨询会话表
CREATE TABLE IF NOT EXISTS `chat_session` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '会话ID',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '咨询方用户ID（C端租客）',
    `user_name` varchar(64) DEFAULT '' COMMENT '咨询方昵称',
    `target_id` bigint(20) unsigned NOT NULL COMMENT '接收方用户ID（房东/顾问/客服）',
    `target_name` varchar(64) DEFAULT '' COMMENT '接收方昵称',
    `house_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联房源ID（可选）',
    `house_title` varchar(128) DEFAULT '' COMMENT '关联房源标题',
    `last_message` varchar(512) DEFAULT '' COMMENT '最后一条消息摘要',
    `last_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '最后消息时间',
    `unread_user` int(11) NOT NULL DEFAULT 0 COMMENT '咨询方未读数',
    `unread_target` int(11) NOT NULL DEFAULT 0 COMMENT '接收方未读数',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_target_house` (`user_id`, `target_id`, `house_id`),
    KEY `idx_user_time` (`user_id`, `last_time`),
    KEY `idx_target_time` (`target_id`, `last_time`)
) ENGINE=InnoDB AUTO_INCREMENT=40000001 DEFAULT CHARSET=utf8mb4 COMMENT='在线咨询会话表';

-- 2. 咨询消息记录表
CREATE TABLE IF NOT EXISTS `chat_message` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '消息ID',
    `session_id` bigint(20) unsigned NOT NULL COMMENT '所属会话ID',
    `sender_id` bigint(20) unsigned NOT NULL COMMENT '发送方用户ID',
    `sender_from` varchar(8) DEFAULT NULL COMMENT '发送方来源 app租客 sys接待',
    `sender_name` varchar(64) DEFAULT '' COMMENT '发送方昵称',
    `receiver_id` bigint(20) unsigned NOT NULL COMMENT '接收方用户ID',
    `house_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联房源ID（可选）',
    `msg_type` varchar(16) NOT NULL DEFAULT 'TEXT' COMMENT '消息类型：TEXT文本 IMAGE图片 HOUSE_CARD房源卡片',
    `content` text NOT NULL COMMENT '消息内容',
    `is_read` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    PRIMARY KEY (`id`),
    KEY `idx_session_time` (`session_id`, `id`),
    KEY `idx_receiver_from_read` (`receiver_id`, `sender_from`, `is_read`),
    KEY `idx_receiver_read` (`receiver_id`, `is_read`)
) ENGINE=InnoDB AUTO_INCREMENT=50000001 DEFAULT CHARSET=utf8mb4 COMMENT='在线咨询消息记录表';

COMMIT;
