package io.github.shreeharinadig.payforge.common.error;

/** The request is fine, but the thing it acts on is in the wrong state for it. */
public class InvalidStateException extends RuntimeException {

    public InvalidStateException(String message) {
        super(message);
    }
}
