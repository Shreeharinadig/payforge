package io.github.shreeharinadig.payforge.common.api;

import java.util.List;

/**
 * @param code    stable value that client code can check
 * @param message text for a person
 * @param fields  validation problems, empty for other errors
 */
public record ApiError(String code, String message, List<FieldProblem> fields) {

    public record FieldProblem(String field, String message) {
    }
}
