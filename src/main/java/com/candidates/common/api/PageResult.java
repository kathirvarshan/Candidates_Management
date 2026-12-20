package com.candidates.common.api;

import java.util.List;

/** One page of rows, plus whether another page exists. */
public record PageResult<T>(List<T> items, boolean moreRecords) {
}
