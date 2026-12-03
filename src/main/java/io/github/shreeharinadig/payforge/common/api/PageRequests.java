package io.github.shreeharinadig.payforge.common.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** One place for paging limits and the sort order. */
public final class PageRequests {

    public static final int MAX_SIZE = 100;
    public static final int MAX_PAGE = 100_000;

    private PageRequests() {
    }

    /** Newest first. The id breaks ties, so rows keep a fixed order between pages. */
    public static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    }
}
