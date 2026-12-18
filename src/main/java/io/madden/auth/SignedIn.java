package io.madden.auth;

public record SignedIn(String email, String name) implements java.io.Serializable {}
