package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.ResourceItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfileAndResourceTests {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Test
    void cgpaAllowsMissingValuesAndRejectsInvalidNumbers() {
        assertNull(ProfileController.parseCgpa("  "));
        assertEquals(0.0, ProfileController.parseCgpa("0"));
        assertEquals(8.75, ProfileController.parseCgpa(" 8.75 "));
        assertEquals(10.0, ProfileController.parseCgpa("10"));
        for (String invalid : List.of("-1", "10.001", "NaN", "Infinity", "2e0", "eight")) {
            assertThrows(IllegalArgumentException.class, () -> ProfileController.parseCgpa(invalid));
        }
    }

    @Test
    void optionalProfileLinksRequireAWebHost() {
        assertEquals("", ProfileController.webLink(null, "portfolio"));
        assertEquals("https://example.org/me", ProfileController.webLink(" https://example.org/me ", "portfolio"));
        for (String invalid : List.of("https://", "https://bad host", "file:///doc", "https:///path")) {
            assertThrows(IllegalArgumentException.class, () -> ProfileController.webLink(invalid, "portfolio"));
        }
    }

    @Test
    void requestsRespectInclusiveAvailabilityAndCannotBeBackdated() {
        ResourceItem item = resource(-2, 3);
        var window = ResourceController.availability(item, TODAY).orElseThrow();
        assertEquals(TODAY, window.start());
        assertTrue(window.includes(TODAY));
        assertTrue(window.includes(TODAY.plusDays(3)));
        assertFalse(window.includes(TODAY.minusDays(1)));
        assertFalse(window.includes(TODAY.plusDays(4)));
        assertFalse(window.includes(null));

        var future = ResourceController.availability(resource(5, 5), TODAY).orElseThrow();
        assertEquals(TODAY.plusDays(5), future.start());
        assertTrue(future.includes(future.end()));
        assertFalse(future.includes(TODAY.plusDays(3)));
    }

    @Test
    void unavailableResourcesHaveNoSelectableDates() {
        ResourceItem item = resource(0, 1);
        item.setStatus("UNAVAILABLE");
        assertTrue(ResourceController.availability(item, TODAY).isEmpty());
        item.setStatus("AVAILABLE");
        item.setQuantity(0);
        assertTrue(ResourceController.availability(item, TODAY).isEmpty());
        item.setQuantity(1);
        item.setAvailableTo("invalid");
        assertTrue(ResourceController.availability(item, TODAY).isEmpty());
        assertTrue(ResourceController.availability(resource(-3, -1), TODAY).isEmpty());
        assertTrue(ResourceController.availability(resource(5, 1), TODAY).isEmpty());
    }

    private ResourceItem resource(long from, long to) {
        ResourceItem item = new ResourceItem();
        item.setAvailableFrom(TODAY.plusDays(from).toString());
        item.setAvailableTo(TODAY.plusDays(to).toString());
        item.setStatus("AVAILABLE");
        item.setQuantity(1);
        return item;
    }
}
