package com.meng.mengaiservice.agent.mapper;

import com.meng.mengaiservice.agent.domain.vo.MessageVO;
import com.meng.mengaiservice.agent.domain.vo.SessionVO;
import org.apache.ibatis.annotations.*;

import java.util.List;

/** 会话和消息存取均限定租客与逻辑删除标记。 */
public interface AiSessionMapper {

    /** 创建租客会话。 */
    @Insert("INSERT INTO ai_chat_session(user_id,title,scene,context_house_id) VALUES(#{userId},#{title},#{scene},#{contextHouseId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int create(SessionVO session);

    /** 按本人编号查询未删除会话。 */
    @Select("SELECT * FROM ai_chat_session WHERE id=#{id} AND user_id=#{user} AND is_deleted=0")
    SessionVO owned(@Param("id") Long id, @Param("user") Long user);

    /** 按最近活跃时间倒排。 */
    @Select("SELECT * FROM ai_chat_session WHERE user_id=#{user} AND is_deleted=0 ORDER BY update_time DESC,id DESC")
    List<SessionVO> list(@Param("user") Long user);

    /** 保存用户提问或预留助手消息编号。 */
    @Insert("INSERT INTO ai_chat_message(session_id,role,content,trace_id) VALUES(#{sessionId},#{role},#{content},#{traceId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int append(MessageVO message);

    /** 保存本轮消息，不覆盖并发确认后已提交的卡片。 */
    @Update("""
            UPDATE ai_chat_message m JOIN ai_chat_session s ON m.session_id=s.id
            SET m.content=#{msg.content}, m.cards_json=IF(
                JSON_UNQUOTE(JSON_EXTRACT(m.cards_json,'$.action_confirm.status'))='SUBMITTED',
                JSON_SET(#{msg.cardsJson},'$.action_confirm',JSON_EXTRACT(m.cards_json,'$.action_confirm')),
                #{msg.cardsJson}), s.update_time=NOW()
            WHERE s.user_id=#{user} AND s.is_deleted=0 AND s.id=#{msg.sessionId}
                AND m.id=#{msg.id} AND m.role='ASSISTANT'
            """)
    int finish(@Param("msg") MessageVO msg, @Param("user") Long user);

    /** 读取本人历史，按消息顺序回显。 */
    @Select("""
            SELECT m.* FROM ai_chat_message m JOIN ai_chat_session s ON s.id=m.session_id
            WHERE s.id=#{id} AND s.user_id=#{user} AND s.is_deleted=0 ORDER BY m.id
            """)
    List<MessageVO> messages(@Param("id") Long id, @Param("user") Long user);

    /** 最近十二条已生成记录，倒序。 */
    @Select("""
            SELECT m.* FROM ai_chat_message m JOIN ai_chat_session s ON s.id=m.session_id
            WHERE s.id=#{id} AND s.user_id=#{user} AND s.is_deleted=0 AND m.content!=''
            ORDER BY m.id DESC LIMIT 12
            """)
    List<MessageVO> recent(@Param("id") Long id, @Param("user") Long user);

    /** 原子更新确认卡状态，清除已消费凭据。 */
    @Update("""
            UPDATE ai_chat_message m JOIN ai_chat_session s ON s.id=m.session_id
            SET m.cards_json=JSON_REMOVE(JSON_SET(m.cards_json,'$.action_confirm.status','SUBMITTED',
                '$.action_confirm.appointmentId',#{appointment}),'$.action_confirm.confirmToken')
            WHERE s.id=#{session} AND s.user_id=#{user} AND m.id=#{message}
              AND JSON_UNQUOTE(JSON_EXTRACT(m.cards_json,'$.action_confirm.confirmToken'))=#{token}
            """)
    int submitted(@Param("user") Long user, @Param("session") Long session, @Param("message") Long message,
                  @Param("token") String token, @Param("appointment") Long appointment);

    /** 建立人工会话关联。 */
    @Update("UPDATE ai_chat_session SET handoff_session_id=#{chat} WHERE id=#{id} AND user_id=#{user} AND is_deleted=0")
    int handoff(@Param("id") Long id, @Param("user") Long user, @Param("chat") Long chat);

    /** 仅逻辑删除本人会话。 */
    @Update("UPDATE ai_chat_session SET is_deleted=1 WHERE id=#{id} AND user_id=#{user} AND is_deleted=0")
    int delete(@Param("id") Long id, @Param("user") Long user);
}
