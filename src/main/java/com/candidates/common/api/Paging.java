package com.candidates.common.api;

import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;

/** Validated page and per_page values. */
public record Paging(int page, int perPage) {

    public static Paging of(Integer page, Integer perPage, AppProperties.Limits limits) {
        int p = page == null ? 1 : page;
        int size = perPage == null ? limits.defaultPerPage() : perPage;
        if (p < 1) {
            throw ApiException.invalidData("page", "1 or more");
        }
        if (size < 1 || size > limits.maxPerPage()) {
            throw ApiException.invalidData("per_page", "1 to " + limits.maxPerPage());
        }
        if ((long) (p - 1) * size > Integer.MAX_VALUE - size - 1) {
            throw ApiException.invalidData("page", "a smaller page number");
        }
        return new Paging(p, size);
    }

    public int offset() {
        return (page - 1) * perPage;
    }
}
