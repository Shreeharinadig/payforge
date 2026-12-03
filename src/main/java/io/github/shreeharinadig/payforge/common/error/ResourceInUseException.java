package io.github.shreeharinadig.payforge.common.error;

/** Something cannot be removed because other data still refers to it. */
public class ResourceInUseException extends RuntimeException {

    public ResourceInUseException(String message) {
        super(message);
    }
}
