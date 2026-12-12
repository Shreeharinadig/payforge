package io.github.shreeharinadig.payforge.common.error;

/**
 * The request is well formed, but breaks a business rule. The code is a stable value
 * that client programs can check, such as REFUND_EXCEEDS_PAYMENT.
 */
public class UnprocessableException extends RuntimeException {

    private final String code;

    public UnprocessableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
