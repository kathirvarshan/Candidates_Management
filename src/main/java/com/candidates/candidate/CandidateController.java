package com.candidates.candidate;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.candidates.candidate.dto.CandidateListBody;
import com.candidates.candidate.dto.CandidateRequest;
import com.candidates.candidate.dto.CandidateResponse;
import com.candidates.common.api.JsonRecords;
import com.candidates.common.api.PageResult;
import com.candidates.common.api.Paging;
import com.candidates.common.api.Responses;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * The candidate endpoints. The controller only reads the request, calls one service method
 * and chooses the HTTP status. Path ids are read as text, so a malformed id is treated as
 * "no such candidate" instead of failing in the framework.
 */
@RestController
@RequestMapping("/candidates")
public class CandidateController {

    private static final String KEY = "candidates";

    private final CandidateService service;
    private final AppProperties properties;

    public CandidateController(CandidateService service, AppProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    /** The body is not annotated with @Valid: each record is validated separately by the service. */
    @PostMapping
    public ResponseEntity<Object> create(@RequestBody CandidateListBody body) {
        List<CandidateRequest> requests = body.candidates();
        if (requests == null || requests.isEmpty() || requests.contains(null)) {
            throw ApiException.invalidRequest("\"" + KEY + "\" must be a non-empty array of objects");
        }
        int max = properties.limits().maxCandidatesPerCreate();
        if (requests.size() > max) {
            throw ApiException.limitExceeded("records in one request", max);
        }
        return Responses.created(KEY, service.createAll(requests));
    }

    @GetMapping
    public ResponseEntity<Object> list(@RequestParam(required = false) String filters,
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(name = "per_page", required = false) Integer perPage) {
        Paging paging = Paging.of(page, perPage, properties.limits());
        PageResult<CandidateResponse> result = service.list(filters, paging);
        return Responses.page(KEY, result.items(), paging, result.moreRecords());
    }

    @GetMapping("/search")
    public ResponseEntity<Object> search(@RequestParam(required = false) String word,
                                         @RequestParam(required = false) String filters,
                                         @RequestParam(required = false) Integer page,
                                         @RequestParam(name = "per_page", required = false) Integer perPage) {
        Paging paging = Paging.of(page, perPage, properties.limits());
        PageResult<CandidateResponse> result = service.search(word, filters, paging);
        return Responses.page(KEY, result.items(), paging, result.moreRecords());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Object> get(@PathVariable String id,
                                      @RequestParam(name = "include_inner_details", required = false) String include) {
        return service.get(id, include)
                .map(candidate -> ResponseEntity.ok((Object) Responses.body(KEY, List.of(candidate))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Object> update(@PathVariable String id, @RequestBody JsonNode body) {
        return Responses.written(KEY, service.update(id, JsonRecords.singleRecord(body, KEY)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Object> delete(@PathVariable String id) {
        return Responses.written(KEY, service.delete(id));
    }
}
