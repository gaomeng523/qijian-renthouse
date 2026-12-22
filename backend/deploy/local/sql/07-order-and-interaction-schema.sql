-- ============================================================
-- 租房系统 第 7 步：核心业务闭环表结构
--   预约看房 / 收藏 / 浏览足迹 / 租赁订单与签约 / 租金账单 / 报修反馈 / 站内通知
-- 对应数据库：renthousejava_dev
-- 可重复执行（IF NOT EXISTS）
-- ============================================================
SET NAMES utf8mb4;
USE `renthousejava_dev`;

-- 1. 预约看房表
CREATE TABLE IF NOT EXISTS `house_appointment` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `house_title` varchar(128) DEFAULT '' COMMENT '房源标题快照',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '租客用户id',
    `user_name` varchar(64) DEFAULT '' COMMENT '租客姓名/昵称',
    `user_phone` varchar(32) NOT NULL DEFAULT '' COMMENT '联系电话',
    `landlord_id` bigint(20) unsigned DEFAULT NULL COMMENT '房东id',
    `appoint_time` datetime NOT NULL COMMENT '预约看房时间',
    `remark` varchar(255) DEFAULT '' COMMENT '备注',
    `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待确认 CONFIRMED已确认 COMPLETED已完成 CANCELLED已取消',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_house_status` (`house_id`, `status`),
    KEY `idx_landlord` (`landlord_id`)
) ENGINE=InnoDB AUTO_INCREMENT=60000001 DEFAULT CHARSET=utf8mb4 COMMENT='预约看房表';

-- 2. 房源收藏表
CREATE TABLE IF NOT EXISTS `house_favorite` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '用户id',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `house_title` varchar(128) DEFAULT '' COMMENT '房源标题快照',
    `house_price` decimal(10,2) DEFAULT NULL COMMENT '月租金快照',
    `cover_image` varchar(512) DEFAULT '' COMMENT '封面图快照',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_house` (`user_id`, `house_id`),
    KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB AUTO_INCREMENT=61000001 DEFAULT CHARSET=utf8mb4 COMMENT='房源收藏表';

-- 3. 房源浏览足迹表
CREATE TABLE IF NOT EXISTS `house_browse_history` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '用户id',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `house_title` varchar(128) DEFAULT '' COMMENT '房源标题快照',
    `house_price` decimal(10,2) DEFAULT NULL COMMENT '月租金快照',
    `cover_image` varchar(512) DEFAULT '' COMMENT '封面图快照',
    `browse_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近浏览时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_house_history` (`user_id`, `house_id`),
    KEY `idx_user_browse_time` (`user_id`, `browse_time`)
) ENGINE=InnoDB AUTO_INCREMENT=62000001 DEFAULT CHARSET=utf8mb4 COMMENT='房源浏览足迹表';

-- 4. 租赁订单/电子租约表
CREATE TABLE IF NOT EXISTS `rental_order` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `order_no` varchar(64) NOT NULL COMMENT '订单编号',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `house_title` varchar(128) DEFAULT '' COMMENT '房源标题快照',
    `house_address` varchar(255) DEFAULT '' COMMENT '房源地址快照',
    `tenant_id` bigint(20) unsigned NOT NULL COMMENT '租客id',
    `tenant_name` varchar(64) DEFAULT '' COMMENT '租客姓名',
    `tenant_phone` varchar(32) NOT NULL DEFAULT '' COMMENT '租客电话',
    `landlord_id` bigint(20) unsigned DEFAULT NULL COMMENT '房东id',
    `monthly_rent` decimal(10,2) NOT NULL COMMENT '月租金（元）',
    `deposit` decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '押金（元）',
    `lease_months` int(11) NOT NULL DEFAULT 12 COMMENT '租期（月）',
    `total_amount` decimal(12,2) NOT NULL COMMENT '首期应付总额（押金+首月租金）',
    `start_date` date NOT NULL COMMENT '起租日期',
    `end_date` date NOT NULL COMMENT '到期日期',
    `status` varchar(16) NOT NULL DEFAULT 'PENDING_PAY' COMMENT '状态：PENDING_PAY待支付 ACTIVE租赁中 CANCELLED已取消 TERMINATED已退租',
    `pay_time` datetime DEFAULT NULL COMMENT '支付签约时间',
    `terminate_time` datetime DEFAULT NULL COMMENT '退租时间',
    `contract_remark` varchar(512) DEFAULT '' COMMENT '电子租约备注',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    KEY `idx_tenant_status` (`tenant_id`, `status`),
    KEY `idx_house_status` (`house_id`, `status`),
    KEY `idx_landlord` (`landlord_id`)
) ENGINE=InnoDB AUTO_INCREMENT=70000001 DEFAULT CHARSET=utf8mb4 COMMENT='租赁订单与租约表';

-- 5. 租金账单表
CREATE TABLE IF NOT EXISTS `rental_bill` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `order_id` bigint(20) unsigned NOT NULL COMMENT '租赁订单id',
    `order_no` varchar(64) NOT NULL COMMENT '订单编号',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `tenant_id` bigint(20) unsigned NOT NULL COMMENT '租客id',
    `period_no` int(11) NOT NULL COMMENT '账单期数（第几期）',
    `bill_title` varchar(64) NOT NULL COMMENT '账单名称（如 第1期租金）',
    `amount` decimal(10,2) NOT NULL COMMENT '应付金额（元）',
    `due_date` date NOT NULL COMMENT '应缴日期',
    `status` varchar(16) NOT NULL DEFAULT 'UNPAID' COMMENT '状态：UNPAID未支付 PAID已支付 CANCELLED已取消',
    `pay_time` datetime DEFAULT NULL COMMENT '支付时间',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_order_period` (`order_id`, `period_no`),
    KEY `idx_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB AUTO_INCREMENT=71000001 DEFAULT CHARSET=utf8mb4 COMMENT='租金账单表';

-- 6. 报修与投诉反馈表
CREATE TABLE IF NOT EXISTS `house_repair` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '提交人用户id',
    `user_name` varchar(64) DEFAULT '' COMMENT '提交人昵称',
    `house_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联房源id',
    `order_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联租约订单id',
    `type` varchar(16) NOT NULL DEFAULT 'REPAIR' COMMENT '类型：REPAIR报修 COMPLAINT投诉 SUGGEST建议',
    `title` varchar(128) NOT NULL COMMENT '标题',
    `content` text NOT NULL COMMENT '详细描述',
    `images` varchar(1024) DEFAULT '' COMMENT '图片URL（逗号分隔）',
    `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待处理 PROCESSING处理中 RESOLVED已解决 REJECTED已驳回',
    `handle_remark` varchar(512) DEFAULT '' COMMENT '处理结果备注',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_status` (`user_id`, `status`),
    KEY `idx_house` (`house_id`)
) ENGINE=InnoDB AUTO_INCREMENT=72000001 DEFAULT CHARSET=utf8mb4 COMMENT='报修与投诉反馈表';

-- 7. 站内消息通知表
CREATE TABLE IF NOT EXISTS `user_notification` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `user_id` bigint(20) unsigned NOT NULL COMMENT '接收用户id',
    `biz_type` varchar(32) NOT NULL COMMENT '业务类型：APPOINTMENT / ORDER / BILL / REPAIR / SYSTEM',
    `biz_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联业务id',
    `title` varchar(128) NOT NULL COMMENT '通知标题',
    `content` varchar(512) NOT NULL COMMENT '通知内容',
    `is_read` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_read_time` (`user_id`, `is_read`, `create_time`)
) ENGINE=InnoDB AUTO_INCREMENT=73000001 DEFAULT CHARSET=utf8mb4 COMMENT='站内消息通知表';

COMMIT;
