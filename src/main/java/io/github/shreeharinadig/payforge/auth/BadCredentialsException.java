package io.github.shreeharinadig.payforge.auth;

public class BadCredentialsException extends RuntimeException {

    public BadCredentialsException() {
        super("Email or password is wrong"); // never say which one
    }
}
