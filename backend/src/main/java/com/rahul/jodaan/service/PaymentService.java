package com.rahul.jodaan.service;

import com.rahul.jodaan.model.PaymentRecord;

/**
 * Payment gateway abstraction for mentor session bookings.
 * Never collects or stores full card numbers, CVV, or UPI PIN.
 */
public interface PaymentService {
    PaymentRecord processSessionPayment(int bookingId, int studentId, int mentorId, int amountInr,
                                        String maskedMethod, boolean simulateSuccess);
    boolean isDemoMode();
}
