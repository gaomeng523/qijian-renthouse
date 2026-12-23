package com.meng.mengaiservice.profile.mapper;

import com.meng.mengaiservice.profile.domain.vo.TenantProfileVO;
import org.apache.ibatis.annotations.*;

/** 租客画像单行增量维护。 */
public interface TenantProfileMapper {

    /** 未生成画像时返回空。 */
    @Select("SELECT * FROM ai_tenant_profile WHERE user_id=#{user}")
    TenantProfileVO find(@Param("user") Long user);

    /** 使用唯一租客索引更新已表达的偏好，缺失字段不覆盖旧值。 */
    @Insert("""
            INSERT INTO ai_tenant_profile(user_id,budget_min,budget_max,preferred_regions,preferred_room_num,
                rent_type,feature_tags,intent_level,ai_summary)
            VALUES(#{userId},#{budgetMin},#{budgetMax},COALESCE(#{preferredRegions},''),COALESCE(#{preferredRoomNum},''),
                COALESCE(#{rentType},''),COALESCE(#{featureTags},''),#{intentLevel},#{aiSummary})
            ON DUPLICATE KEY UPDATE
                budget_min=IF(#{budgetMin} IS NULL AND #{budgetMax} IS NULL,budget_min,#{budgetMin}),
                budget_max=IF(#{budgetMin} IS NULL AND #{budgetMax} IS NULL,budget_max,#{budgetMax}),
                preferred_regions=COALESCE(NULLIF(#{preferredRegions},''),preferred_regions),
                preferred_room_num=COALESCE(NULLIF(#{preferredRoomNum},''),preferred_room_num),
                rent_type=COALESCE(NULLIF(#{rentType},''),rent_type),
                feature_tags=COALESCE(NULLIF(#{featureTags},''),feature_tags),
                intent_level=#{intentLevel},ai_summary=#{aiSummary},update_time=NOW()
            """)
    int merge(TenantProfileVO profile);
}
