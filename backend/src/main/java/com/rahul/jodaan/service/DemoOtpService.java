package com.rahul.jodaan.service;

/**
 * Offline college-demo OTP dispatcher.
 * Clearly labels demo mode and never pretends a real email was sent.
 * Never logs or stores plain OTP in the database.
 */
public class DemoOtpService implements EmailOtpService {

    private String lastDemoOtpForUi;

    @Override
    public OtpDispatchResult sendOtp(String collegeEmail, String purpose, String plainOtp) {
        this.lastDemoOtpForUi = plainOtp;
        String masked = maskEmail(collegeEmail);
        String msg = "DEMO OTP - in production this is sent to your college email (" + masked + ") | Demo Code: " + plainOtp;
        return new OtpDispatchResult(true, true, masked, msg);
    }

    @Override
    public void sendNotification(String targetEmail, String subject, String body) {
        // Offline demo mode: no SMTP configured, do not log sensitive OTP/secrets
    }

    @Override
    public boolean isDemoMode() {
        return true;
    }

    public String getLastDemoOtpForUi() {
        return lastDemoOtpForUi;
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String prefix = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return prefix + "***@" + parts[1];
    }
}
