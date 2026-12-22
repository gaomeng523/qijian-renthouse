package com.meng.mengchatservice.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.meng.mengchatservice.chat.domain.entity.ChatSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ChatSessionMapper extends BaseMapper<ChatSession> {

    /**
     * 同一会话的消息写入与已读标记按顺序执行
     */
    @Select("SELECT * FROM chat_session WHERE id = #{id} FOR UPDATE")
    ChatSession selectForUpdate(@Param("id") Long id);
}
