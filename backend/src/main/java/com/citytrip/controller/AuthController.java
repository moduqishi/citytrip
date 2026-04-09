package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.BaseContext;
import com.citytrip.common.AuthConstants;
import com.citytrip.common.UnauthorizedException;
import com.citytrip.model.dto.LoginReqDTO;
import com.citytrip.model.dto.RegisterReqDTO;
import com.citytrip.model.dto.ResetPasswordReqDTO;
import com.citytrip.model.dto.SendCodeReqDTO;
import com.citytrip.model.vo.UserSessionVO;
import com.citytrip.service.UserService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口，接收注册、登录、验证码、重置密码和当前会话查询请求，并转交 UserService。
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final UserService userService;

    /**
     * 接收 userService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 接收 RegisterReqDTO 注册表单，调用 UserService.register 校验邮箱验证码并创建用户。
     */
    @PostMapping({"/auth/register", "/users"})
    public ResponseEntity<UserSessionVO> register(@Valid @RequestBody RegisterReqDTO req) {
        UserSessionVO vo = userService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(vo);
    }

    /**
     * 接收 SendCodeReqDTO 邮箱地址，调用 UserService.sendRegisterCode 发送注册验证码。
     */
    @PostMapping({"/users/send-code", "/registration-verification-codes"})
    public ResponseEntity<Void> sendCode(@Valid @RequestBody SendCodeReqDTO req) {
        userService.sendRegisterCode(req.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        return ResponseEntity.noContent().build();
    }

    /**
     * 接收 SendCodeReqDTO 邮箱地址，调用 UserService.sendPasswordResetCode 发送找回密码验证码。
     */
    @PostMapping({"/auth/password/send-code", "/password-reset-verification-codes"})
    public ResponseEntity<Void> sendPasswordResetCode(@Valid @RequestBody SendCodeReqDTO req) {
        userService.sendPasswordResetCode(req.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        return ResponseEntity.noContent().build();
    }

    /**
     * 接收 ResetPasswordReqDTO 中的邮箱、验证码和新密码，调用 UserService.resetPassword 更新密码。
     */
    @PostMapping({"/auth/password/reset", "/password-reset-confirmations"})
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordReqDTO req) {
        userService.resetPassword(req);
        return ResponseEntity.noContent().build();
    }

    /**
     * 接收 LoginReqDTO 账号密码，调用 UserService.login 校验后返回 UserSessionVO 和 JWT。
     */
    @PostMapping({"/auth/login", "/sessions"})
    public UserSessionVO login(@Valid @RequestBody LoginReqDTO req) {
        return userService.login(req);
    }

    /**
     * 处理前端退出登录请求；JWT 无服务端会话状态，因此返回 204 让前端清理本地令牌。
     */
    @DeleteMapping({"/auth/logout", "/sessions/current"})
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }

    /**
     * 读取当前登录用户 ID，调用 UserService.getSessionUser 返回会话用户资料。
     */
    @LoginRequired
    @GetMapping({"/auth/me", "/users/me"})
    public UserSessionVO me() {
        Long userId = BaseContext.getCurrentUserId();
        UserSessionVO vo = userService.getSessionUser(userId);
        if (vo == null) {
            throw new UnauthorizedException("登录状态已失效，请重新登录");
        }
        return vo;
    }
}
