package com.rahul.jodaan.service;

import com.rahul.jodaan.model.PaymentRecord;
import com.rahul.jodaan.repository.MentorBookingRepository;
import com.rahul.jodaan.repository.TrustGateRepository;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Clearly-labelled Simulated Payment Service for college demo:
 * "DEMO PAYMENT - real paisa nahi katega".
 */
public class SimulatedPaymentService implements PaymentService {

    public static final String DEMO_BANNER = "DEMO PAYMENT - no real money will be charged";

    private final MentorBookingRepository bookingRepo = new MentorBookingRepository();
    private final TrustGateRepository trustRepo = new TrustGateRepository();

    @Override
    public PaymentRecord processSessionPayment(int bookingId, int studentId, int mentorId, int amountInr,
                                               String maskedMethod, boolean simulateSuccess) {
        String txnId = "TXN-DEMO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String now = LocalDateTime.now().withNano(0).toString();

        PaymentRecord rec = new PaymentRecord();
        rec.setBookingId(bookingId);
        rec.setStudentId(studentId);
        rec.setMentorId(mentorId);
        rec.setAmountInr(amountInr);
        rec.setCurrency("INR");
        rec.setMethod(maskedMethod == null || maskedMethod.isBlank() ? "UPI (Demo)" : maskedMethod);
        rec.setStatus(simulateSuccess ? "SUCCESS" : "FAILED");
        rec.setTransactionId(txnId);
        rec.setRefundStatus("NONE");
        rec.setCreatedAt(now);

        bookingRepo.savePayment(rec);

        if (simulateSuccess) {
            bookingRepo.updateBookingAndSlotStatus(bookingId, "CONFIRMED", "BOOKED", null);
            trustRepo.addNotification(studentId, "Payment Confirmed (Demo)",
                    "Payment of ₹" + amountInr + " succeeded (" + txnId + "). Your mentor session is confirmed.");
        } else {
            // Release held slot immediately on failed payment
            bookingRepo.updateBookingAndSlotStatus(bookingId, "EXPIRED", "AVAILABLE", "Simulated payment failed");
            trustRepo.addNotification(studentId, "Payment Failed (Demo)",
                    "Payment failed (" + txnId + "). Held slot has been released.");
        }
        trustRepo.addAuditLog(studentId, simulateSuccess ? "PAYMENT_SUCCESS_DEMO" : "PAYMENT_FAILED_DEMO",
                "BOOKING", String.valueOf(bookingId), "Amount=INR " + amountInr + ", Txn=" + txnId);
        return rec;
    }

    @Override
    public boolean isDemoMode() {
        return true;
    }

    public static String maskUpi(String upiId) {
        if (upiId == null || !upiId.contains("@")) return "upi***@demo";
        String[] p = upiId.trim().split("@", 2);
        String prefix = p[0].length() <= 3 ? p[0].substring(0, 1) : p[0].substring(0, 3);
        return prefix + "***@" + p[1];
    }

    public static String maskCardLast4(String last4Digits, String brand) {
        String clean = last4Digits == null ? "" : last4Digits.replaceAll("[^0-9]", "");
        if (clean.length() != 4) {
            throw new IllegalArgumentException("Enter only the last 4 digits of the card.");
        }
        return (brand == null || brand.isBlank() ? "Card" : brand.trim()) + " •••• " + clean;
    }
}
