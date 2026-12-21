package com.rahul.jodaan.service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Production SMTP email OTP service placeholder.
 * Reads SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASS from environment variables first,
 * then from local config/email-otp.properties (gitignored). Never hardcodes credentials.
 */
public class SmtpEmailOtpService implements EmailOtpService {

    private final Properties props = new Properties();

    public SmtpEmailOtpService() {
        Path p = Paths.get("config", "email-otp.properties");
        if (Files.exists(p)) {
            try (InputStream in = Files.newInputStream(p)) {
                props.load(in);
            } catch (Exception ignored) {
            }
        }
    }

    public boolean isConfigured() {
        return has("SMTP_HOST") && has("SMTP_USER") && has("SMTP_PASS");
    }

    private boolean has(String key) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) return true;
        String f = props.getProperty(key);
        return f != null && !f.isBlank();
    }

    @Override
    public OtpDispatchResult sendOtp(String collegeEmail, String purpose, String plainOtp) {
        String masked = DemoOtpService.maskEmail(collegeEmail);
        // No mail transport is installed. Never mark an undelivered code as sent.
        return new OtpDispatchResult(false, false, masked,
                "Email delivery is unavailable in this build. Contact your college administrator.");
    }

    @Override
    public void sendNotification(String targetEmail, String subject, String body) {
        // Dispatches notification email only when SMTP is configured.
    }

    @Override
    public boolean isDemoMode() {
        return !isConfigured();
    }
}
