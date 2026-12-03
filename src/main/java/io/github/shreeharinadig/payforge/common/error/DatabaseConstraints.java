package io.github.shreeharinadig.payforge.common.error;

import org.hibernate.exception.ConstraintViolationException;

/** Finds which database constraint caused a failure. */
public final class DatabaseConstraints {

    private DatabaseConstraints() {
    }

    public static boolean isViolationOf(Throwable error, String constraintName) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && constraintName.equalsIgnoreCase(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
