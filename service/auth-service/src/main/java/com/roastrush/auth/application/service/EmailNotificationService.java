package com.roastrush.auth.application.service;

import com.roastrush.common.util.PiiMaskingUtil;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final Environment environment;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:no-reply@roastrush.vn}")
    private String fromAddress;

    public void sendPasswordResetOtpEmail(String toEmail, String fullName, String otp) {
        if (!StringUtils.hasText(toEmail) || !StringUtils.hasText(otp)) {
            return;
        }
        String safeName = StringUtils.hasText(fullName) ? fullName : "Quý khách";
        String subject = "[RoastRush] Mã OTP đặt lại mật khẩu của bạn";
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;padding:24px;border:1px solid #e7e5e4;border-radius:16px;color:#1c1917;">
                  <h2 style="color:#92400e;margin:0 0 12px;">RoastRush Specialty Coffee</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản <strong>%s</strong>.</p>
                  <div style="margin:20px 0;padding:16px;background:#fef3c7;border-radius:12px;text-align:center;">
                    <div style="font-size:12px;color:#78350f;margin-bottom:6px;">MÃ XÁC THỰC OTP (HIỆU LỰC 10 PHÚT)</div>
                    <div style="font-size:32px;font-weight:bold;letter-spacing:6px;color:#78350f;">%s</div>
                  </div>
                  <p style="font-size:13px;color:#57534e;">Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email và đổi mật khẩu để bảo vệ tài khoản.</p>
                </div>
                """.formatted(escapeHtml(safeName), escapeHtml(toEmail), escapeHtml(otp));

        if (!deliverHtml(toEmail, subject, html)) {
            if (!environment.acceptsProfiles(Profiles.of("prod"))) {
                log.info("[DEV MAIL FALLBACK] Password reset OTP prepared for email={}",
                        PiiMaskingUtil.maskEmail(toEmail));
            }
        }
    }

    public void sendOrderStatusEmail(
            String toEmail,
            String customerName,
            String orderCode,
            long amountVnd,
            String eventType
    ) {
        if (!StringUtils.hasText(toEmail) || !StringUtils.hasText(orderCode)) {
            return;
        }
        boolean isRefund = "REFUNDED".equalsIgnoreCase(eventType);
        boolean isCod = "COD_CONFIRMED".equalsIgnoreCase(eventType);
        String safeName = StringUtils.hasText(customerName) ? customerName : "Quý khách";
        String formattedAmount = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                .format(Math.max(0L, amountVnd)) + "₫";
        String subject = isRefund
                ? "[RoastRush] Xác nhận hoàn tiền đơn hàng #" + orderCode
                : isCod
                ? "[RoastRush] Xác nhận đặt hàng COD #" + orderCode
                : "[RoastRush] Xác nhận thanh toán đơn hàng #" + orderCode;
        String headline = isRefund
                ? "Giao dịch hoàn tiền đã được xử lý thành công"
                : isCod
                ? "Đơn hàng COD của bạn đã được xác nhận"
                : "Đơn hàng của bạn đã được thanh toán thành công";
        String bodyDesc = isRefund
                ? "Khoản thanh toán cho đơn hàng <strong>#" + escapeHtml(orderCode) + "</strong> đã được hoàn tiền và tồn kho đã được cập nhật."
                : isCod
                ? "Đơn hàng thanh toán khi nhận hàng (COD) <strong>#" + escapeHtml(orderCode) + "</strong> đang được xưởng rang RoastRush chuẩn bị và sẽ thu hộ khi giao."
                : "Đơn hàng <strong>#" + escapeHtml(orderCode) + "</strong> đã được xác nhận thanh toán. Xưởng rang RoastRush sẽ tiến hành chuẩn bị mẻ rang mới nhất cho bạn.";

        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;padding:24px;border:1px solid #e7e5e4;border-radius:16px;color:#1c1917;">
                  <h2 style="color:#92400e;margin:0 0 12px;">%s</h2>
                  <p>Xin chào <strong>%s</strong>,</p>
                  <p>%s</p>
                  <div style="margin:16px 0;padding:14px;background:#f5f5f4;border-radius:12px;">
                    <div><strong>Mã đơn hàng:</strong> #%s</div>
                    <div><strong>Số tiền:</strong> %s</div>
                  </div>
                  <p style="font-size:13px;color:#57534e;">Cảm ơn bạn đã tin chọn RoastRush Specialty Roastery.</p>
                </div>
                """.formatted(headline, escapeHtml(safeName), bodyDesc, escapeHtml(orderCode), formattedAmount);

        deliverHtml(toEmail, subject, html);
    }

    private boolean deliverHtml(String toEmail, String subject, String htmlContent) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (!mailEnabled || mailSender == null) {
            return false;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);
            mailSender.send(message);
            return true;
        } catch (MessagingException | RuntimeException ex) {
            log.warn("Failed to send SMTP email to {}: {}", PiiMaskingUtil.maskEmail(toEmail), ex.getMessage());
            return false;
        }
    }

    private String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}

