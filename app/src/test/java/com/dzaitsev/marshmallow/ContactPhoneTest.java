package com.dzaitsev.marshmallow;

import com.dzaitsev.marshmallow.utils.ContactPhone;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ContactPhoneTest {
    @Test public void acceptsCommonLocalAndInternationalFormats() {
        for (String number : new String[]{"+7 (912) 345-67-89", "89123456789", "79123456789",
                "9123456789", "8 912 345–67‑89", " +7 912.345.67.89 "}) {
            assertEquals(number, "9123456789", ContactPhone.normalize(number));
        }
    }

    @Test public void rejectsIncompleteOrAmbiguousNumbers() {
        for (String number : new String[]{null, "", "112", "+1 912 345 67 89", "+7 912345678",
                "89123456789 доб. 7", "9123456789;1", "91234*56789", "++79123456789"}) {
            assertNull(number, ContactPhone.normalize(number));
        }
    }
}
