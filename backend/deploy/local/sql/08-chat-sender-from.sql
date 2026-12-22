-- 旧库升级前暂停聊天服务。可重复执行，保留原用户、会话和消息编号。
SET NAMES utf8mb4;
USE `renthousejava_dev`;

SET @ddl = IF(
    EXISTS(SELECT 1 FROM information_schema.columns
           WHERE table_schema = DATABASE() AND table_name = 'chat_message' AND column_name = 'sender_from'),
    'SELECT 1',
    'ALTER TABLE chat_message ADD COLUMN sender_from varchar(8) DEFAULT NULL COMMENT ''发送方来源 app租客 sys接待'' AFTER sender_id,
     ADD KEY idx_receiver_from_read (receiver_id, sender_from, is_read)'
);
PREPARE chat_upgrade FROM @ddl;
EXECUTE chat_upgrade;
DEALLOCATE PREPARE chat_upgrade;

-- 旧版不允许同号咨询，按会话双方的编号还原发送方，异常记录留空待核实。
UPDATE chat_message m
JOIN chat_session s ON s.id = m.session_id
SET m.sender_from = IF(m.sender_id = s.user_id, 'app', 'sys')
WHERE m.sender_from IS NULL AND s.user_id <> s.target_id
  AND ((m.sender_id = s.user_id AND m.receiver_id = s.target_id)
    OR (m.sender_id = s.target_id AND m.receiver_id = s.user_id));

SELECT COUNT(*) AS unresolved_messages FROM chat_message WHERE sender_from IS NULL;
