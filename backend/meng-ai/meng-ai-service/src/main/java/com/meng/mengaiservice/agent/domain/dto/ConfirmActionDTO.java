package com.meng.mengaiservice.agent.domain.dto;

import lombok.Data;
import jakarta.validation.constraints.*;

/** 租客主动确认看房 */
@Data
public class ConfirmActionDTO {

    /** 十分钟内有效的单次确认凭据 */
    @NotBlank @Size(max = 80)
    private String confirmToken;

    /** 联系电话，空则沿用草稿 */
    @Pattern(regexp = "^$|^1[0-9]{10}$")
    private String userPhone;

    /** 补充说明，不传沿用草稿 */
    @Size(max = 255)
    private String remark;
}
