package com.rahul.jodaan;

import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.service.ScamShieldService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScamShieldServiceTests {
    private final ScamShieldService shield = new ScamShieldService();

    @Test
    void explicitFeeWaiversDoNotCountAsPaymentRequests() {
        for (String waiver : new String[]{"Zero registration fee.", "No training fees.", "Registration fee: ₹0.00."}) {
            ScamResult result = check(waiver, "0");
            assertFalse(hasFeeWarning(result), waiver);
            assertEquals("Low", result.getRiskLevel(), waiver);
        }
    }

    @Test
    void aWaiverCannotHideAnotherPaymentRequest() {
        assertTrue(hasFeeWarning(check("No registration fee.\nA training\nfee of ₹1,570 applies.", "")));
        assertTrue(hasFeeWarning(check("No registration fee.", "1,570")));
        assertTrue(hasFeeWarning(check("Registration fee: ₹0.50", "")));
    }

    @Test
    void multilineOffersRetainOriginalTextAndTriggerSalaryAndFeeRules() {
        String text = "Summer internship\nSalary 45000 per month\nPay the joining fee today.";
        ScamResult result = check(text, "");
        assertEquals(text, result.getInputText());
        assertTrue(hasFeeWarning(result));
        assertTrue(result.getReasons().stream().anyMatch(r -> r.contains("stipend/salary")));
    }

    private ScamResult check(String text, String fee) {
        return shield.analyze(text, "BharatTech Labs", fee, "careers@bharattechlabs.in", "");
    }

    private boolean hasFeeWarning(ScamResult result) {
        return result.getReasons().stream().anyMatch(r -> r.contains("fee demanded"));
    }
}
