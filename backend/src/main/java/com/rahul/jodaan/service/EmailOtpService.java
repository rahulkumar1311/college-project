package com.rahul.jodaan.service;

/**
 * Channel abstraction for sending college email OTPs and booking notifications.
 */
public interface EmailOtpService {
    OtpDispatchResult sendOtp(String collegeEmail, String purpose, String plainOtp);
    void sendNotification(String targetEmail, String subject, String body);
    boolean isDemoMode();

    record OtpDispatchResult(boolean sent, boolean demoMode, String maskedEmail, String noticeMessage) {}
}
