package com.candidates.common.api;

/** The "info" block of a list response. There is no total count by design. */
public record PageInfo(int page, int perPage, int count, boolean moreRecords) {
}
