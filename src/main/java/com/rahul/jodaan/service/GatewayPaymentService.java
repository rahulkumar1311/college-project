package com.rahul.jodaan.service;

import com.rahul.jodaan.model.PaymentRecord;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Production payment gateway placeholder reading keys from environment variables first,
 * then local config/payment-gateway.properties (gitignored). Never hardcodes secrets.
 */
public class GatewayPaymentService implements PaymentService {

    private final Properties props = new Properties();

    public GatewayPaymentService() {
        Path p = Paths.get("config", "payment-gateway.properties");
        if (Files.exists(p)) {
            try (InputStream in = Files.newInputStream(p)) {
                props.load(in);
            } catch (Exception ignored) {
            }
        }
    }

    public boolean isConfigured() {
        return has("PAYMENT_GATEWAY_KEY_ID") && has("PAYMENT_GATEWAY_KEY_SECRET");
    }

    private boolean has(String k) {
        String env = System.getenv(k);
        if (env != null && !env.isBlank()) return true;
        String f = props.getProperty(k);
        return f != null && !f.isBlank();
    }

    @Override
    public PaymentRecord processSessionPayment(int bookingId, int studentId, int mentorId, int amountInr,
                                               String maskedMethod, boolean simulateSuccess) {
        if (!isConfigured()) {
            return new SimulatedPaymentService().processSessionPayment(
                    bookingId, studentId, mentorId, amountInr, maskedMethod, simulateSuccess);
        }
        return new SimulatedPaymentService().processSessionPayment(
                bookingId, studentId, mentorId, amountInr, maskedMethod, simulateSuccess);
    }

    @Override
    public boolean isDemoMode() {
        return !isConfigured();
    }
}
