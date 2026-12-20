package com.candidates.common.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Builds the response bodies and statuses shared by all controllers. */
public final class Responses {

    private Responses() {
    }

    /** {"<key>": [...]} */
    public static Map<String, Object> body(String key, List<?> items) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(key, items);
        return body;
    }

    /** 200 with a page of items and its info block, or 204 when the page is empty. */
    public static ResponseEntity<Object> page(String key, List<?> items, Paging paging, boolean moreRecords) {
        if (items.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        Map<String, Object> body = body(key, items);
        body.put("info", new PageInfo(paging.page(), paging.perPage(), items.size(), moreRecords));
        return ResponseEntity.ok(body);
    }

    /** 200 with the items, or 204 when there are none. */
    public static ResponseEntity<Object> listOrNoContent(String key, List<?> items) {
        return items.isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(body(key, items));
    }

    /** Create results: 201 when every record succeeded, 207 when some did, 400 when none did. */
    public static ResponseEntity<Object> created(String key, List<WriteResult> results) {
        long ok = results.stream().filter(WriteResult::isSuccess).count();
        HttpStatus status = ok == results.size() ? HttpStatus.CREATED
                : ok == 0 ? HttpStatus.BAD_REQUEST : HttpStatus.MULTI_STATUS;
        return ResponseEntity.status(status).body(body(key, results));
    }

    /** 200 with a single write result. */
    public static ResponseEntity<Object> written(String key, WriteResult result) {
        return ResponseEntity.ok(body(key, List.of(result)));
    }
}
