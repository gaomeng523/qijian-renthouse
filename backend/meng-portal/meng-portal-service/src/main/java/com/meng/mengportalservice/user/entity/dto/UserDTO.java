package com.meng.mengportalservice.user.entity.dto;

import com.meng.mengcommonsecurity.domain.dto.LoginUserDTO;
import com.meng.mengportalservice.user.entity.vo.UserVo;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * C端用户DTO
 */
@Data
public class UserDTO extends LoginUserDTO {

    /**
     * 当前用户昵称
     */
    private String nickName;

    /**
     * 用户头像
     */
    private String avatar;

    /**
     * 对象转换
     * @return
     */
    public UserVo convertToVO() {
        UserVo userVo = new UserVo();
        BeanUtils.copyProperties(this, userVo);
        if (nickName != null) {
            userVo.setUserName(nickName);
        } else {
            userVo.setNickName(this.getUserName());
        }
        return userVo;
    }
}
