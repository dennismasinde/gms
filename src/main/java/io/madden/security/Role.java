package io.madden.security;

public enum Role {
    OWNER("dashboard"), MANAGER("dashboard"), TRAINER("operations"), FRONT_DESK("checkin"), MEMBER("my-pass");

    private final String home;
    Role(String home) { this.home = home; }
    public String home() { return home; }
}
