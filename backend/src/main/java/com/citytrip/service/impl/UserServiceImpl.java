package com.citytrip.service.impl;

import com.citytrip.common.BadRequestException;
import com.citytrip.common.UnauthorizedException;
import com.citytrip.mapper.UserMapper;
import com.citytrip.model.dto.LoginReqDTO;
import com.citytrip.model.dto.RegisterReqDTO;
import com.citytrip.model.dto.ResetPasswordReqDTO;
import com.citytrip.model.entity.User;
import com.citytrip.model.vo.UserSessionVO;
import com.citytrip.service.UserService;
import com.citytrip.util.JwtUtil;
import com.citytrip.util.PasswordUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 用户服务实现，处理邮箱验证码、BCrypt 密码、JWT 登录态和内存登录失败锁定。
 */
@Service
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);
    private static final int MAX_DAILY_PASSWORD_FAILURES = 5;
    private static final ZoneId LOGIN_LIMIT_ZONE = ZoneId.of("Asia/Shanghai");

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final EmailVerificationCodeService emailVerificationCodeService;
    private final Map<String, AtomicInteger> loginFailureStore = new ConcurrentHashMap<>();

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    @Autowired
    public UserServiceImpl(UserMapper userMapper,
                           JwtUtil jwtUtil,
                           EmailVerificationCodeService emailVerificationCodeService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.emailVerificationCodeService = emailVerificationCodeService;
    }

    /**
     * 接收邮箱地址，生成注册验证码、写入内存 TTL 存储并发送邮件。
     */
    @Override
    public void sendRegisterCode(String email) {
        emailVerificationCodeService.sendRegisterCode(EmailVerificationCodeService.normalizeEmail(email));
    }

    /**
     * 接收邮箱地址，生成重置密码验证码、写入独立内存存储并发送邮件。
     */
    @Override
    public void sendPasswordResetCode(String email) {
        String normalizedEmail = EmailVerificationCodeService.normalizeEmail(email);
        User existingEmail = userMapper.selectByEmail(normalizedEmail);
        if (existingEmail == null) {
            throw new BadRequestException("该邮箱尚未注册");
        }
        if (existingEmail.getStatus() != null && existingEmail.getStatus() == 0) {
            throw new BadRequestException("抱歉，该账号已被冻结，无法找回密码");
        }
        emailVerificationCodeService.sendPasswordResetCode(normalizedEmail);
    }

    /**
     * 校验注册表单、消费邮箱验证码、加密密码并新增 user 表记录。
     */
    @Override
    public UserSessionVO register(RegisterReqDTO req) {
        String username = normalize(req == null ? null : req.getUsername());
        String nickname = normalize(req == null ? null : req.getNickname());
        String password = req == null ? null : req.getPassword();
        String email = EmailVerificationCodeService.normalizeEmail(req == null ? null : req.getEmail());
        String emailCode = normalize(req == null ? null : req.getEmailCode());

        validateRegister(username, nickname, password, email, emailCode);

        User existing = userMapper.selectByUsername(username);
        if (existing != null) {
            throw new BadRequestException("用户名已存在");
        }
        User existingEmail = userMapper.selectByEmail(email);
        if (existingEmail != null) {
            throw new BadRequestException("邮箱已被注册");
        }

        emailVerificationCodeService.verifyAndConsume(email, emailCode);

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setNickname(nickname);
        user.setPasswordSalt(PasswordUtils.bcryptStorageMarker());
        user.setPasswordHash(PasswordUtils.hashPassword(password));
        user.setRole(0);
        user.setStatus(1);
        userMapper.insert(user);
        return toSessionVO(user);
    }

    /**
     * 校验账号密码和账号状态，成功后签发 JWT，失败时记录当日错误次数。
     */
    @Override
    public UserSessionVO login(LoginReqDTO req) {
        String username = normalize(req == null ? null : req.getUsername());
        String password = req == null ? null : req.getPassword();

        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new BadRequestException("用户名和密码不能为空");
        }

        assertLoginNotLocked(username);

        User user = userMapper.selectByUsername(username);
        if (user == null) {
            recordPasswordFailure(username);
            throw new UnauthorizedException("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new UnauthorizedException("账号已被冻结");
        }
        if (!PasswordUtils.matchesPassword(password, user.getPasswordHash(), user.getPasswordSalt())) {
            recordPasswordFailure(username);
            throw new UnauthorizedException("用户名或密码错误");
        }
        clearPasswordFailures(username);
        return toSessionVO(user);
    }

    /**
     * 根据 userId 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public UserSessionVO getSessionUser(Long userId) {
        if (userId == null) {
            return null;
        }
        User user = userMapper.selectById(userId);
        if (user == null || (user.getStatus() != null && user.getStatus() == 0)) {
            return null;
        }
        return toSessionVO(user);
    }

    /**
     * 校验重置密码验证码后，把新密码加密并更新到 user 表。
     */
    @Override
    public void resetPassword(ResetPasswordReqDTO req) {
        String email = EmailVerificationCodeService.normalizeEmail(req == null ? null : req.getEmail());
        String emailCode = normalize(req == null ? null : req.getEmailCode());
        String password = req == null ? null : req.getPassword();
        validatePasswordReset(email, emailCode, password);
        emailVerificationCodeService.verifyPasswordResetAndConsume(email, emailCode);
        User user = userMapper.selectByEmail(email);
        user.setPasswordHash(PasswordUtils.hashPassword(password));
        userMapper.updateById(user);
    }

    /**
     * Cleans expired daily login failure counters at midnight.
     */
    @Scheduled(cron = "0 1 0 * * ?")
    public void evictStaleLoginFailures() {
        int before = loginFailureStore.size();
        String todayPrefix = LocalDate.now(LOGIN_LIMIT_ZONE).toString();
        Iterator<String> it = loginFailureStore.keySet().iterator();
        while (it.hasNext()) {
            String key = it.next();
            if (!key.startsWith(todayPrefix)) {
                it.remove();
            }
        }
        int removed = before - loginFailureStore.size();
        if (removed > 0) {
            log.info("Evicted {} stale login-failure counters from previous days", removed);
        }
    }

    /**
     * 按账号和当天日期读取失败次数，超过 5 次时阻止继续登录。
     */
    private void assertLoginNotLocked(String username) {
        if (!StringUtils.hasText(username)) {
            return;
        }
        AtomicInteger counter = loginFailureStore.get(loginFailureKey(username));
        int failures = counter == null ? 0 : counter.get();
        if (failures >= MAX_DAILY_PASSWORD_FAILURES) {
            throw new UnauthorizedException("今日密码错误次数已达 5 次，请明天再试或通过找回密码重置");
        }
    }

    /**
     * 在登录失败 Map 中按账号和日期累加密码错误次数。
     */
    private void recordPasswordFailure(String username) {
        if (!StringUtils.hasText(username)) {
            return;
        }
        AtomicInteger counter = loginFailureStore.computeIfAbsent(loginFailureKey(username), k -> new AtomicInteger(0));
        int failures = counter.incrementAndGet();
        if (failures >= MAX_DAILY_PASSWORD_FAILURES) {
            throw new UnauthorizedException("今日密码错误次数已达 5 次，请明天再试或通过找回密码重置");
        }
    }

    /**
     * 登录成功后清除该账号当天失败计数，恢复正常登录机会。
     */
    private void clearPasswordFailures(String username) {
        if (!StringUtils.hasText(username)) {
            return;
        }
        loginFailureStore.remove(loginFailureKey(username));
    }

    /**
     * 按账号和当天日期生成登录失败计数 Key，实现单日隔离。
     */
    private String loginFailureKey(String username) {
        LocalDate today = LocalDate.now(LOGIN_LIMIT_ZONE);
        return today + ":" + username.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * 把 user 转换成 Controller 或前端需要的返回对象。
     */
    private UserSessionVO toSessionVO(User user) {
        UserSessionVO vo = new UserSessionVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole() == null ? 0 : user.getRole());
        vo.setToken(jwtUtil.generateToken(vo.getId(), vo.getRole()));
        return vo;
    }

    /**
     * 校验注册用户名、昵称、邮箱、验证码和密码格式，防止无效数据写入 user 表。
     */
    private void validateRegister(String username, String nickname, String password, String email, String emailCode) {
        if (!StringUtils.hasText(username)) {
            throw new BadRequestException("用户名不能为空");
        }
        if (!StringUtils.hasText(email)) {
            throw new BadRequestException("邮箱不能为空");
        }
        if (!StringUtils.hasText(emailCode)) {
            throw new BadRequestException("验证码不能为空");
        }
        if (!StringUtils.hasText(nickname)) {
            throw new BadRequestException("昵称不能为空");
        }
        if (!StringUtils.hasText(password)) {
            throw new BadRequestException("密码不能为空");
        }
        if (username.length() < 4 || username.length() > 20) {
            throw new BadRequestException("用户名长度需在 4 到 20 位之间");
        }
        if (email.length() > 128 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BadRequestException("邮箱格式不正确");
        }
        if (!emailCode.matches("^\\d{6}$")) {
            throw new BadRequestException("验证码格式不正确");
        }
        if (!username.matches("^[A-Za-z0-9_]+$")) {
            throw new BadRequestException("用户名仅支持字母、数字和下划线");
        }
        if (nickname.length() < 2 || nickname.length() > 20) {
            throw new BadRequestException("昵称长度需在 2 到 20 位之间");
        }
        if (password.length() < 6 || password.length() > 20) {
            throw new BadRequestException("密码长度需在 6 到 20 位之间");
        }
    }

    /**
     * 校验重置密码的邮箱、验证码和新密码格式，再允许更新密码哈希。
     */
    private void validatePasswordReset(String email, String emailCode, String password) {
        if (!StringUtils.hasText(email)) {
            throw new BadRequestException("邮箱不能为空");
        }
        if (email.length() > 128 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BadRequestException("邮箱格式不正确");
        }
        if (!StringUtils.hasText(emailCode)) {
            throw new BadRequestException("验证码不能为空");
        }
        if (!emailCode.matches("^\\d{6}$")) {
            throw new BadRequestException("验证码格式不正确");
        }
        if (!StringUtils.hasText(password)) {
            throw new BadRequestException("密码不能为空");
        }
        if (password.length() < 6 || password.length() > 20) {
            throw new BadRequestException("密码长度需在 6 到 20 位之间");
        }
    }

    /**
     * 规范化 value，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalize(String value) {
        return value == null ? null : value.trim();
    }
}
