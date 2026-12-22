package com.dzaitsev.marshmallow.utils;

/** The client card stores the ten digits following the fixed +7 prefix. */
public final class ContactPhone {
    private ContactPhone() {}

    public static String normalize(String number) {
        if (number == null) return null;
        String compact = number.replaceAll("[\\s\\p{Z}\\p{Pd}().]", "");
        if (compact.matches("[0-9]{10}")) return compact;
        if (compact.matches("(?:[+]7|7|8)[0-9]{10}")) {
            return compact.substring(compact.length() - 10);
        }
        // Never guess a local number by truncating an extension or a foreign prefix.
        return null;
    }
}
