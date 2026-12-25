package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.dto.AuthSessionLoginDTO;
import com.cloudflow.auth.domain.dto.AuthSessionTotpDTO;
import com.cloudflow.auth.domain.vo.AuthBootstrapVO;
import com.cloudflow.auth.domain.vo.AuthSessionLoginVO;
import com.cloudflow.auth.domain.vo.ProfileWorkspaceVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 统一会话认证与单接口引导服务
 */
public interface AuthSessionService {

    AuthBootstrapVO getBootstrap(String tenantCode);

    AuthSessionLoginVO login(AuthSessionLoginDTO dto,
                             HttpServletRequest request,
                             HttpServletResponse response);

    AuthSessionLoginVO verifyTotp(AuthSessionTotpDTO dto,
                                  HttpServletRequest request,
                                  HttpServletResponse response);

    AuthSessionLoginVO getCurrentSession(HttpServletRequest request,
                                         HttpServletResponse response);

    void logout(HttpServletRequest request, HttpServletResponse response);

    ProfileWorkspaceVO getProfileWorkspace(HttpServletRequest request);
}
