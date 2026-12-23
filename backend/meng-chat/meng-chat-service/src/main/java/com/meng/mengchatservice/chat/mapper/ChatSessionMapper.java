package com.meng.mengchatservice.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengchatservice.chat.domain.entity.ChatSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 人工咨询会话与接待账号选择。 */
public interface ChatSessionMapper extends BaseMapper<ChatSession> {

    /**
     * 同一会话的消息写入与已读标记按顺序执行
     */
    @Select("SELECT * FROM chat_session WHERE id = #{id} FOR UPDATE")
    ChatSession selectForUpdate(@Param("id") Long id);

    /** 按编号选择启用的接待账号，未指定时取首位可用管家。 */
    @Select("SELECT id FROM sys_user WHERE status = 'enable' AND (#{id} IS NULL OR id = #{id}) ORDER BY id LIMIT 1")
    Long findReception(@Param("id") Long id);
}
