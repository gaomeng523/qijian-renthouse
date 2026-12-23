SET NAMES utf8mb4;
USE `renthousejava_dev`;

CREATE TABLE IF NOT EXISTS `ai_chat_session` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '会话主键（起始 80000001）',
    `user_id` bigint unsigned NOT NULL DEFAULT 0 COMMENT '租客用户 ID（未登录临时访客可用设备标识映射或限制会话落库）',
    `scene` varchar(24) NOT NULL DEFAULT 'GUIDE' COMMENT '会话模式：GUIDE 找房导购 / CONTRACT 租务与合同排雷',
    `title` varchar(128) NOT NULL DEFAULT '新对话' COMMENT '会话标题（取首轮提问自动截断生成）',
    `context_house_id` bigint unsigned DEFAULT NULL COMMENT '从房源详情页唤起时绑定的初始房源 ID',
    `handoff_session_id` bigint unsigned DEFAULT NULL COMMENT '转人工后关联的 chat_session.id',
    `is_deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 正常 1 已删除',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后活跃时间',
    PRIMARY KEY (id),
    KEY idx_user_update (user_id, is_deleted, update_time)
) ENGINE=InnoDB AUTO_INCREMENT=80000001 DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `ai_chat_message` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '消息主键（起始 81000001）',
    `session_id` bigint unsigned NOT NULL COMMENT '所属 ai_chat_session.id',
    `role` varchar(16) NOT NULL COMMENT '角色：USER / ASSISTANT / SYSTEM',
    `content` mediumtext NOT NULL COMMENT '文本正文内容',
    `cards_json` json DEFAULT NULL COMMENT '挂载的结构化卡片数据（房源卡、对比卡、预约确认卡状态、引用来源列表）',
    `trace_id` varchar(64) DEFAULT '' COMMENT '关联 ai_invocation_log.trace_id 便于排障',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_session_id (session_id, id),
    KEY idx_trace_id (trace_id)
) ENGINE=InnoDB AUTO_INCREMENT=81000001 DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `ai_knowledge_doc` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '文档主键（起始 82000001）',
    `title` varchar(128) NOT NULL COMMENT '文档名称（如《栖间平台押金与退租结算细则》）',
    `category` varchar(32) NOT NULL DEFAULT 'RULE' COMMENT '分类：DEPOSIT 押金退租 / REPAIR 维修权责 / BILL 账单费用 / CONTRACT 合同避坑',
    `markdown_content` mediumtext NOT NULL COMMENT 'Markdown 完整原文',
    `chunk_count` int NOT NULL DEFAULT 0 COMMENT '当前生成的切片数量',
    `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态：1 启用检索 0 停用',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_status_update (status, update_time)
) ENGINE=InnoDB AUTO_INCREMENT=82000001 DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `ai_knowledge_chunk` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '切片主键',
    `doc_id` bigint unsigned NOT NULL COMMENT '关联 ai_knowledge_doc.id',
    `chunk_index` int NOT NULL DEFAULT 0 COMMENT '文档内序号',
    `point_uuid` varchar(64) NOT NULL COMMENT '对应 Qdrant 中的 Point UUID（用于精准增删更新）',
    `section_path` varchar(255) NOT NULL DEFAULT '' COMMENT '章节层级路径（如 押金规则 > 3.2 提前退租）',
    `content` text NOT NULL COMMENT '切片正文（建立 FULLTEXT 或关键词索引辅助稀疏召回）',
    `token_estimate` int NOT NULL DEFAULT 0 COMMENT '预估字数/Token 数',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_doc_id (doc_id, chunk_index),
    UNIQUE KEY uk_point_uuid (point_uuid),
    FULLTEXT KEY ft_content (section_path, content) WITH PARSER ngram
) ENGINE=InnoDB AUTO_INCREMENT=83000001 DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `ai_tenant_profile` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id` bigint unsigned NOT NULL COMMENT '租客用户 ID（唯一索引 uk_user_id）',
    `budget_min` decimal(10,2) DEFAULT NULL COMMENT '意向最低月租',
    `budget_max` decimal(10,2) DEFAULT NULL COMMENT '意向最高月租',
    `preferred_regions` varchar(255) NOT NULL DEFAULT '' COMMENT '意向区域/商圈（逗号分隔）',
    `preferred_room_num` varchar(64) NOT NULL DEFAULT '' COMMENT '偏好居室（如 one,two）',
    `rent_type` varchar(32) NOT NULL DEFAULT '' COMMENT '偏好类型（whole / shared）',
    `feature_tags` varchar(255) NOT NULL DEFAULT '' COMMENT '核心诉求标签（如 近地铁,可做饭,养猫,朝南）',
    `intent_level` varchar(16) NOT NULL DEFAULT 'MEDIUM' COMMENT '意向等级：HIGH / MEDIUM / LOW',
    `ai_summary` varchar(512) NOT NULL DEFAULT '' COMMENT 'AI 生成的一句话管家跟进建议',
    `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近画像更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id)
) ENGINE=InnoDB AUTO_INCREMENT=84000001 DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `ai_invocation_log` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `trace_id` varchar(64) NOT NULL COMMENT '请求追踪 ID（唯一索引 uk_trace_id）',
    `session_id` bigint unsigned DEFAULT NULL COMMENT '会话 ID',
    `user_id` bigint unsigned DEFAULT 0 COMMENT '调用用户 ID',
    `scene` varchar(32) NOT NULL COMMENT '场景：CHAT_GUIDE / CONTRACT_RAG / PROFILE_EXTRACT / RAG_DEBUG',
    `model_name` varchar(64) NOT NULL DEFAULT 'qwen-plus' COMMENT '实际调用模型名称',
    `prompt_tokens` int NOT NULL DEFAULT 0 COMMENT '输入 Token 数',
    `completion_tokens` int NOT NULL DEFAULT 0 COMMENT '输出 Token 数',
    `total_tokens` int NOT NULL DEFAULT 0 COMMENT '总 Token 数',
    `estimated_cost` decimal(10,6) NOT NULL DEFAULT 0.000000 COMMENT '按模型单价折算的预估人民币成本',
    `ttft_ms` int DEFAULT NULL COMMENT '首字响应耗时（毫秒）',
    `total_latency_ms` int NOT NULL DEFAULT 0 COMMENT '全链路总耗时（毫秒）',
    `tools_called` varchar(255) NOT NULL DEFAULT '' COMMENT '本轮触发的工具名列表（逗号分隔）',
    `rag_hit_count` int NOT NULL DEFAULT 0 COMMENT '命中的知识切片数',
    `status` varchar(16) NOT NULL DEFAULT 'SUCCESS' COMMENT 'SUCCESS / FALLBACK / ERROR',
    `error_msg` varchar(512) NOT NULL DEFAULT '' COMMENT '异常摘要',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_trace_id (trace_id),
    KEY idx_create_scene (create_time, scene)
) ENGINE=InnoDB AUTO_INCREMENT=85000001 DEFAULT CHARSET=utf8mb4;
