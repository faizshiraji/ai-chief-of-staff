package com.stardust.assistant.contact;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateContactReportServiceTest {

    @Test
    void normalizesNames() {
        assertEquals("md hasibul islam", DuplicateContactReportService.normalizeName("  Md   Hasibul  Islam "));
    }

    @Test
    void classifiesEmailOnlyAndPhoneOnly() {
        Contact email = new Contact();
        email.setEmail("a@x.com");
        assertTrue(DuplicateContactReportService.isEmailOnly(email));
        assertFalse(DuplicateContactReportService.isPhoneOnly(email));

        Contact phone = new Contact();
        phone.setPhone("8801711111111");
        assertTrue(DuplicateContactReportService.isPhoneOnly(phone));
        assertFalse(DuplicateContactReportService.isEmailOnly(phone));

        Contact both = new Contact();
        both.setEmail("a@x.com");
        both.setPhone("8801711111111");
        assertFalse(DuplicateContactReportService.isEmailOnly(both));
        assertFalse(DuplicateContactReportService.isPhoneOnly(both));
    }
}
