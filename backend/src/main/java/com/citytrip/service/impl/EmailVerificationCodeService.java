package com.citytrip.service.impl;

import com.citytrip.common.BadRequestException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 邮箱验证码服务，使用内存 Map 保存验证码和过期时间，并定时清理过期数据。
 */
@Service
@EnableScheduling
public class EmailVerificationCodeService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationCodeService.class);
    /**
     * 验证码默认有效期为 5 分钟，超时后不能继续用于注册或重置密码。
     */
    static final Duration CODE_TTL = Duration.ofMinutes(5);

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final Supplier<String> codeSupplier;
    private final Map<String, VerificationCodeEntry> registerCodeStore = new ConcurrentHashMap<>();
    private final Map<String, VerificationCodeEntry> passwordResetCodeStore = new ConcurrentHashMap<>();

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    @Autowired
    public EmailVerificationCodeService(JavaMailSender mailSender,
                                        @Value("${app.auth.mail.from:noreply@050923.xyz}") String fromAddress) {
        this(mailSender, fromAddress, secureSixDigitSupplier());
    }

    /**
     * 测试用构造器，允许注入固定验证码生成器，便于验证验证码存储、校验和过期逻辑。
     */
    EmailVerificationCodeService(JavaMailSender mailSender,
                                 String fromAddress,
                                 Supplier<String> codeSupplier) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.codeSupplier = codeSupplier;
    }

    /**
     * 接收邮箱地址，生成注册验证码、写入内存 TTL 存储并发送邮件。
     */
    public void sendRegisterCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        String code = codeSupplier.get();
        registerCodeStore.put(normalizedEmail, new VerificationCodeEntry(code, Instant.now().plus(CODE_TTL)));
        sendCodeMail(normalizedEmail, code, "行城有数注册验证码", "注册行城有数账号");
    }

    /**
     * 接收邮箱地址，生成重置密码验证码、写入独立内存存储并发送邮件。
     */
    public void sendPasswordResetCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        String code = codeSupplier.get();
        passwordResetCodeStore.put(normalizedEmail, new VerificationCodeEntry(code, Instant.now().plus(CODE_TTL)));
        sendCodeMail(normalizedEmail, code, "行城有数找回密码验证码", "找回或重置行城有数账号密码");
    }

    /**
     * 校验注册验证码是否匹配且未过期，成功后从注册验证码 Map 中删除。
     */
    public void verifyAndConsume(String email, String submittedCode) {
        verifyAndConsumeFromStore(registerCodeStore, email, submittedCode);
    }

    /**
     * 校验重置密码验证码是否匹配且未过期，成功后从重置验证码 Map 中删除。
     */
    public void verifyPasswordResetAndConsume(String email, String submittedCode) {
        verifyAndConsumeFromStore(passwordResetCodeStore, email, submittedCode);
    }

    /**
     * 在指定验证码 Map 中完成邮箱、验证码、过期时间校验和一次性消费。
     */
    private void verifyAndConsumeFromStore(Map<String, VerificationCodeEntry> store, String email, String submittedCode) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedCode = submittedCode == null ? "" : submittedCode.trim();

        VerificationCodeEntry entry = store.get(normalizedEmail);
        if (entry == null || entry.isExpired()) {
            store.remove(normalizedEmail);
            throw new BadRequestException("验证码错误或已过期");
        }
        if (!entry.code.equals(normalizedCode)) {
            throw new BadRequestException("验证码错误或已过期");
        }
        store.remove(normalizedEmail);
    }

    /**
     * Background cleanup task – removes expired entries every minute
     * to prevent memory leaks in long-running applications.
     */
    @Scheduled(cron = "0 */1 * * * ?")
    public void evictExpiredCodes() {
        evictExpired(registerCodeStore);
        evictExpired(passwordResetCodeStore);
    }

    /**
     * 遍历验证码 Map 并删除过期记录，防止内存验证码长期堆积。
     */
    private void evictExpired(Map<String, VerificationCodeEntry> store) {
        Instant now = Instant.now();
        Iterator<Map.Entry<String, VerificationCodeEntry>> it = store.entrySet().iterator();
        int removed = 0;
        while (it.hasNext()) {
            Map.Entry<String, VerificationCodeEntry> entry = it.next();
            if (entry.getValue().isExpiredAt(now)) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) {
            log.debug("Evicted {} expired verification codes", removed);
        }
    }

    /**
     * 根据邮箱、验证码、主题和场景文案组装邮件正文并发送。
     */
    private void sendCodeMail(String email, String code, String subject, String sceneText) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText("""
                    您正在%s。

                    验证码：%s

                    该验证码 5 分钟内有效，请勿转发给他人。"""
                    .formatted(sceneText, code), false);
            mailSender.send(message);
        } catch (MessagingException | MailException ex) {
            throw new BadRequestException("验证码邮件发送失败，请稍后重试");
        }
    }

    /**
     * 创建安全随机六位数字验证码生成器，供注册和找回密码复用。
     */
    private static Supplier<String> secureSixDigitSupplier() {
        SecureRandom random = new SecureRandom();
        return () -> String.format("%06d", random.nextInt(1_000_000));
    }

    /**
     * 规范化 email，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    static String normalizeEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!StringUtils.hasText(normalized)) {
            throw new BadRequestException("邮箱不能为空");
        }
        return normalized;
    }

    /**
     * Immutable entry holding a verification code and its expiry timestamp.
     */
    static class VerificationCodeEntry {
        final String code;
        final Instant expireTime;

        /**
         * 接收 code、expireTime 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
         */
        VerificationCodeEntry(String code, Instant expireTime) {
            this.code = code;
            this.expireTime = expireTime;
        }

        boolean isExpired() {
            return isExpiredAt(Instant.now());
        }

        boolean isExpiredAt(Instant now) {
            return now.isAfter(expireTime);
        }
    }
}
