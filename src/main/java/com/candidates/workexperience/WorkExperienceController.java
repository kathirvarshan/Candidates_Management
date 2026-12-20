package com.candidates.workexperience;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.candidates.common.api.JsonRecords;
import com.candidates.common.api.Responses;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.workexperience.dto.WorkExperienceListBody;
import com.candidates.workexperience.dto.WorkExperienceRequest;
import com.fasterxml.jackson.databind.JsonNode;

/** The work experience entries of one candidate. Ids are read as text so a malformed id is "not found". */
@RestController
@RequestMapping("/candidates/{candidateId}/work_experience")
public class WorkExperienceController {

    private static final String KEY = "work_experience";

    private final WorkExperienceService service;
    private final WorkExperienceWriter writer;
    private final AppProperties properties;

    public WorkExperienceController(WorkExperienceService service, WorkExperienceWriter writer,
                                    AppProperties properties) {
        this.service = service;
        this.writer = writer;
        this.properties = properties;
    }

    @PostMapping
    public ResponseEntity<Object> add(@PathVariable String candidateId, @RequestBody WorkExperienceListBody body) {
        List<WorkExperienceRequest> requests = body.workExperience();
        if (requests == null || requests.isEmpty() || requests.contains(null)) {
            throw ApiException.invalidRequest("\"" + KEY + "\" must be a non-empty array of objects");
        }
        int max = properties.limits().maxEntriesPerCreate();
        if (requests.size() > max) {
            throw ApiException.limitExceeded("records in one request", max);
        }
        return Responses.created(KEY, service.addAll(candidateId, requests));
    }

    @GetMapping
    public ResponseEntity<Object> list(@PathVariable String candidateId) {
        return Responses.listOrNoContent(KEY, service.list(candidateId));
    }

    @GetMapping("/{entryId}")
    public ResponseEntity<Object> get(@PathVariable String candidateId, @PathVariable String entryId) {
        return service.get(candidateId, entryId)
                .map(entry -> ResponseEntity.ok((Object) Responses.body(KEY, List.of(entry))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PatchMapping("/{entryId}")
    public ResponseEntity<Object> update(@PathVariable String candidateId, @PathVariable String entryId,
                                         @RequestBody JsonNode body) {
        return Responses.written(KEY, writer.update(candidateId, entryId, JsonRecords.singleRecord(body, KEY)));
    }

    @DeleteMapping("/{entryId}")
    public ResponseEntity<Object> delete(@PathVariable String candidateId, @PathVariable String entryId) {
        return Responses.written(KEY, writer.delete(candidateId, entryId));
    }
}
