package io.madden.domain;

public final class Phones {
    private Phones() {}

    /** Returns the Kenyan mobile number as 07XXXXXXXX or 01XXXXXXXX, or null if it is not one. */
    public static String normalise(String input) {
        if (input == null) return null;
        var digits = input.replaceAll("\\D", "");
        if (digits.startsWith("254")) digits = "0" + digits.substring(3);
        else if (digits.length() == 9) digits = "0" + digits;
        return digits.matches("0[17]\\d{8}") ? digits : null;
    }
}
