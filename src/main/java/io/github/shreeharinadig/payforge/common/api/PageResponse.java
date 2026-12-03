package io.github.shreeharinadig.payforge.common.api;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * One page of a list. We define our own shape, so the API does not depend on how
 * Spring's {@link Page} happens to look as JSON.
 *
 * @param page starts at 0
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    /** Converts each stored object into its response form. */
    public static <E, T> PageResponse<T> from(Page<E> source, Function<E, T> convert) {
        return new PageResponse<>(source.getContent().stream().map(convert).toList(),
                source.getNumber(), source.getSize(),
                source.getTotalElements(), source.getTotalPages());
    }
}
