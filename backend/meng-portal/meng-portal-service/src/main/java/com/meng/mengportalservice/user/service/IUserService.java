package com.meng.mengportalservice.user.service;

import com.meng.mengadminapi.appuser.domain.dto.AppUserDTO;
import com.meng.mengadminapi.appuser.domain.dto.UserEditReqDTO;
import com.meng.mengcommonsecurity.domain.dto.TokenDTO;
import com.meng.mengportalservice.user.entity.dto.LoginDTO;
import com.meng.mengportalservice.user.entity.dto.UserDTO;

/**
 * 门户用户服务接口
 */
public interface IUserService {

    TokenDTO login(LoginDTO loginDTO);

    void sendCode(String phone);

    void edit(UserEditReqDTO userEditReqDTO);

    UserDTO getLoginUser();

    void logout();
}
