-- ============================================================
-- 租房系统 第 5 步：房源管理表结构 + 租房业务字典初始化 + 示例房源数据
-- 对应数据库：renthousejava_dev
-- 可重复执行（IF NOT EXISTS / INSERT IGNORE）
-- ============================================================
SET NAMES utf8mb4;
USE `renthousejava_dev`;

-- 1. 房源主表
CREATE TABLE IF NOT EXISTS `house` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `title` varchar(128) NOT NULL COMMENT '房源标题',
    `city_id` bigint(20) DEFAULT NULL COMMENT '城市id（sys_region.id）',
    `city_name` varchar(64) DEFAULT '' COMMENT '城市名称',
    `region_id` bigint(20) DEFAULT NULL COMMENT '区县id（sys_region.id）',
    `region_name` varchar(64) DEFAULT '' COMMENT '区县名称',
    `community_name` varchar(128) DEFAULT '' COMMENT '小区名称',
    `address` varchar(255) NOT NULL DEFAULT '' COMMENT '详细地址',
    `longitude` decimal(10,7) DEFAULT NULL COMMENT '经度',
    `latitude` decimal(10,7) DEFAULT NULL COMMENT '纬度',
    `price` decimal(10,2) NOT NULL COMMENT '月租金（元/月）',
    `area` decimal(8,2) DEFAULT NULL COMMENT '面积（平方米）',
    `floor` int(11) DEFAULT NULL COMMENT '所在楼层',
    `total_floor` int(11) DEFAULT NULL COMMENT '总楼层',
    `rent_type` varchar(32) NOT NULL DEFAULT 'whole' COMMENT '租房类型（字典 rent_type_list）',
    `room_num` varchar(32) NOT NULL DEFAULT 'one' COMMENT '居室（字典 room_num_list）',
    `position` varchar(32) NOT NULL DEFAULT 'south' COMMENT '朝向（字典 position_list）',
    `tags` varchar(255) DEFAULT '' COMMENT '房源标签（字典 room_tag_list，逗号分隔）',
    `devices` varchar(512) DEFAULT '' COMMENT '房源设备（字典 device_list，逗号分隔）',
    `rent_time` varchar(64) DEFAULT 'one_year' COMMENT '起租时长（字典 rent_time）',
    `cover_image` varchar(512) DEFAULT '' COMMENT '封面图URL',
    `description` text COMMENT '房源描述',
    `landlord_id` bigint(20) unsigned DEFAULT NULL COMMENT '房东/发布人id',
    `landlord_name` varchar(64) DEFAULT '' COMMENT '房东姓名',
    `landlord_phone` varchar(32) DEFAULT '' COMMENT '联系电话',
    `status` varchar(16) NOT NULL DEFAULT 'UP' COMMENT '房源状态：UP上架 DOWN下架 RENTING出租中',
    `is_deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_city_status` (`city_id`, `status`, `is_deleted`),
    KEY `idx_region_status` (`region_id`, `status`, `is_deleted`),
    KEY `idx_price` (`price`),
    KEY `idx_rent_type` (`rent_type`),
    KEY `idx_room_num` (`room_num`)
) ENGINE=InnoDB AUTO_INCREMENT=20000001 DEFAULT CHARSET=utf8mb4 COMMENT='房源信息表';

-- 2. 房源图片表
CREATE TABLE IF NOT EXISTS `house_image` (
    `id` bigint(20) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `house_id` bigint(20) unsigned NOT NULL COMMENT '房源id',
    `image_url` varchar(512) NOT NULL COMMENT '图片URL',
    `sort` int(11) NOT NULL DEFAULT 1 COMMENT '排序（升序）',
    `is_cover` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否封面：1是 0否',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_house_id` (`house_id`)
) ENGINE=InnoDB AUTO_INCREMENT=30000001 DEFAULT CHARSET=utf8mb4 COMMENT='房源图片表';

-- 3. 初始化租房后台字典类型（严格按《租房后台字典设置》PDF）
INSERT IGNORE INTO `sys_dictionary_type` (`type_key`, `value`, `remark`, `status`) VALUES
('rent_range_list', '租金', '租金范围', 1),
('rent_type_list', '租房类型', '房屋出租类型', 1),
('room_num_list', '居室', '房源居室数量', 1),
('position_list', '朝向', '房屋朝向', 1),
('room_tag_list', '房源标签', '房源特色', 1),
('device_list', '房源设备', '房源设备列表', 1),
('rent_time', '租期', '房屋出租时长', 1);

-- 4. 初始化租房后台字典数据（严格按《租房后台字典设置》PDF）
INSERT IGNORE INTO `sys_dictionary_data` (`type_key`, `data_key`, `value`, `remark`, `sort`, `status`) VALUES
-- 租金范围
('rent_range_list', 'range_1', '<1000元', '', 1, 1),
('rent_range_list', 'range_2', '1000-1500元', '', 2, 1),
('rent_range_list', 'range_3', '1500-2000元', '', 3, 1),
('rent_range_list', 'range_4', '2000-3000元', '', 4, 1),
('rent_range_list', 'range_5', '3000-5000元', '', 5, 1),
('rent_range_list', 'range_6', '>5000元', '', 6, 1),
-- 租房类型
('rent_type_list', 'whole', '整租', '', 1, 1),
('rent_type_list', 'shared', '合租', '', 2, 1),
('rent_type_list', 'trouble_free', '省心租', '', 3, 1),
('rent_type_list', 'apartment', '公寓', '', 4, 1),
('rent_type_list', 'individual', '个人房源', '', 5, 1),
-- 居室
('room_num_list', 'one', '1居', '', 1, 1),
('room_num_list', 'two', '2居', '', 2, 1),
('room_num_list', 'three', '3居', '', 3, 1),
('room_num_list', 'four', '4居', '', 4, 1),
('room_num_list', 'more', '4居以上', '', 5, 1),
-- 朝向
('position_list', 'east', '东', '', 1, 1),
('position_list', 'west', '西', '', 2, 1),
('position_list', 'south', '南', '', 3, 1),
('position_list', 'north', '北', '', 4, 1),
-- 房源标签
('room_tag_list', 'subway', '近地铁', '', 1, 1),
('room_tag_list', 'with_elevator', '有电梯', '', 2, 1),
('room_tag_list', 'residential', '民水民电', '', 3, 1),
('room_tag_list', 'high_decoration', '精装修', '', 4, 1),
('room_tag_list', 'central_heating', '集中供暖', '', 5, 1),
-- 房源设备
('device_list', 'soft', '沙发', '', 1, 1),
('device_list', 'washer', '洗衣机', '', 2, 1),
('device_list', 'heater', '热水器', '', 3, 1),
('device_list', 'broadband', '宽带', '', 4, 1),
('device_list', 'icebox', '冰箱', '', 5, 1),
('device_list', 'hood', '油烟机', '', 6, 1),
('device_list', 'gas', '燃气灶', '', 7, 1),
('device_list', 'cook', '可做饭', '', 8, 1),
('device_list', 'tv', '电视', '', 9, 1),
('device_list', 'aircondition', '空调', '', 10, 1),
('device_list', 'wardrobe', '衣柜', '', 11, 1),
('device_list', 'bed', '床', '', 12, 1),
('device_list', 'toilet', '卫生间', '', 13, 1),
('device_list', 'smartlock', '智能门锁', '', 14, 1),
('device_list', 'balcony', '阳台', '', 15, 1),
('device_list', 'heating', '暖气', '', 16, 1),
-- 租期
('rent_time', 'thirty_seconds', '30秒', '测试用短租期', 1, 1),
('rent_time', 'half_year', '半年', '', 2, 1),
('rent_time', 'one_year', '一年', '', 3, 1);

-- 5. 插入示例房源数据（方便立即测试查询接口）
INSERT IGNORE INTO `house` (
    `id`, `title`, `city_id`, `city_name`, `region_id`, `region_name`,
    `community_name`, `address`, `longitude`, `latitude`,
    `price`, `area`, `floor`, `total_floor`,
    `rent_type`, `room_num`, `position`, `tags`, `devices`, `rent_time`,
    `cover_image`, `description`, `landlord_id`, `landlord_name`, `landlord_phone`, `status`
) VALUES
(
    20000001, '望京SOHO旁 精装南向两居 近地铁15号线', 35, '北京', NULL, '朝阳区',
    '望京花园', '北京市朝阳区望京西园三区', 116.4730200, 39.9974600,
    6200.00, 78.50, 12, 24,
    'whole', 'two', 'south', 'subway,with_elevator,high_decoration,central_heating', 'soft,washer,heater,broadband,icebox,hood,gas,cook,tv,aircondition,wardrobe,bed,toilet,smartlock,balcony,heating', 'one_year',
    'https://example.com/house/beijing-wangjing-1.jpg', '采光极佳，家电齐全，拎包入住，步行5分钟到地铁站。', 10000001, '张房东', '13800138001', 'UP'
),
(
    20000002, '中关村软件园 独立一居公寓 民水民电', 35, '北京', NULL, '海淀区',
    '软件园公寓', '北京市海淀区东北旺西路8号', 116.2981200, 40.0493100,
    4300.00, 45.00, 8, 18,
    'apartment', 'one', 'south', 'subway,with_elevator,residential,high_decoration', 'washer,heater,broadband,icebox,aircondition,wardrobe,bed,toilet,smartlock,balcony', 'half_year',
    'https://example.com/house/beijing-zhongguancun-1.jpg', '通勤方便，适合互联网上班族，独立卫浴带阳台。', 10000001, '李房东', '13800138002', 'UP'
),
(
    20000003, '陆家嘴金融中心 朝南主卧合租 拎包入住', 108, '上海', NULL, '浦东新区',
    '菊园小区', '上海市浦东新区浦东南路360号', 121.5112300, 31.2361200,
    2800.00, 22.00, 6, 15,
    'shared', 'three', 'south', 'subway,residential', 'washer,heater,broadband,icebox,aircondition,wardrobe,bed,toilet,smartlock', 'half_year',
    'https://example.com/house/shanghai-lujiazui-1.jpg', '室友作息规律，公共区域每周保洁一次，近地铁2号线。', 10000001, '王房东', '13800138003', 'UP'
);

INSERT IGNORE INTO `house_image` (`id`, `house_id`, `image_url`, `sort`, `is_cover`) VALUES
(30000001, 20000001, 'https://example.com/house/beijing-wangjing-1.jpg', 1, 1),
(30000002, 20000001, 'https://example.com/house/beijing-wangjing-2.jpg', 2, 0),
(30000003, 20000002, 'https://example.com/house/beijing-zhongguancun-1.jpg', 1, 1),
(30000004, 20000003, 'https://example.com/house/shanghai-lujiazui-1.jpg', 1, 1);

COMMIT;
