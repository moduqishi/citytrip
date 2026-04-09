package com.citytrip.service;

import com.citytrip.model.dto.LoginReqDTO;
import com.citytrip.model.dto.RegisterReqDTO;
import com.citytrip.model.dto.ResetPasswordReqDTO;
import com.citytrip.model.vo.UserSessionVO;

/**
 * 用户认证服务接口，定义验证码发送、注册、登录、会话查询和密码重置。
 */
public interface UserService {
    /**
     * 接收邮箱地址，生成注册验证码、写入内存 TTL 存储并发送邮件。
     */
    void sendRegisterCode(String email);

    /**
     * 接收邮箱地址，生成重置密码验证码、写入独立内存存储并发送邮件。
     */
    void sendPasswordResetCode(String email);

    /**
     * 校验注册表单、消费邮箱验证码、加密密码并新增 user 表记录。
     */
    UserSessionVO register(RegisterReqDTO req);

    /**
     * 校验账号密码和账号状态，成功后签发 JWT，失败时记录当日错误次数。
     */
    UserSessionVO login(LoginReqDTO req);

    /**
     * 校验重置密码验证码后，把新密码加密并更新到 user 表。
     */
    void resetPassword(ResetPasswordReqDTO req);

    /**
     * 根据 userId 读取业务数据，返回给调用方继续组装页面结果。
     */
    UserSessionVO getSessionUser(Long userId);
}
