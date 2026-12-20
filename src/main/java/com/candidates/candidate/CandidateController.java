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
import com.candidates.education.EducationService;
import com.candidates.education.EducationWriter;
import com.candidates.education.dto.EducationListBody;
import com.candidates.workexperience.WorkExperienceService;
import com.candidates.workexperience.WorkExperienceWriter;
import com.candidates.workexperience.dto.WorkExperienceListBody;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * The candidate endpoints, including a candidate's work experience and education entries.
 *
 * The controller only reads the request, calls one service method and chooses the HTTP status.
 * Each kind of data has its own service, so this class stays a thin routing layer.
 * Path ids are read as text, so a malformed id is treated as "not found" instead of failing
 * in the framework.
 */
@RestController
@RequestMapping("/candidates")
public class CandidateController {

    private static final String KEY = "candidates";
    private static final String WORK_KEY = "work_experience";
    private static final String EDUCATION_KEY = "education_details";

    private final CandidateService service;
    private final WorkExperienceService workExperienceService;
    private final WorkExperienceWriter workExperienceWriter;
    private final EducationService educationService;
    private final EducationWriter educationWriter;
    private final AppProperties properties;

    public CandidateController(CandidateService service, WorkExperienceService workExperienceService,
                               WorkExperienceWriter workExperienceWriter, EducationService educationService,
                               EducationWriter educationWriter, AppProperties properties) {
        this.service = service;
        this.workExperienceService = workExperienceService;
        this.workExperienceWriter = workExperienceWriter;
        this.educationService = educationService;
        this.educationWriter = educationWriter;
        this.properties = properties;
    }

    // ---- Candidates

    /** The body is not annotated with @Valid: each record is validated separately by the service. */
    @PostMapping
    public ResponseEntity<Object> create(@RequestBody CandidateListBody body) {
        List<CandidateRequest> requests = body.candidates();
        requireRecords(requests, KEY, properties.limits().maxCandidatesPerCreate());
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

    // ---- Work experience of one candidate

    @PostMapping("/{id}/work_experience")
    public ResponseEntity<Object> addWorkExperience(@PathVariable String id,
                                                    @RequestBody WorkExperienceListBody body) {
        requireRecords(body.workExperience(), WORK_KEY, properties.limits().maxEntriesPerCreate());
        return Responses.created(WORK_KEY, workExperienceService.addAll(id, body.workExperience()));
    }

    @GetMapping("/{id}/work_experience")
    public ResponseEntity<Object> listWorkExperience(@PathVariable String id) {
        return Responses.listOrNoContent(WORK_KEY, workExperienceService.list(id));
    }

    @GetMapping("/{id}/work_experience/{entryId}")
    public ResponseEntity<Object> getWorkExperience(@PathVariable String id, @PathVariable String entryId) {
        return workExperienceService.get(id, entryId)
                .map(entry -> ResponseEntity.ok((Object) Responses.body(WORK_KEY, List.of(entry))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PatchMapping("/{id}/work_experience/{entryId}")
    public ResponseEntity<Object> updateWorkExperience(@PathVariable String id, @PathVariable String entryId,
                                                       @RequestBody JsonNode body) {
        return Responses.written(WORK_KEY,
                workExperienceWriter.update(id, entryId, JsonRecords.singleRecord(body, WORK_KEY)));
    }

    @DeleteMapping("/{id}/work_experience/{entryId}")
    public ResponseEntity<Object> deleteWorkExperience(@PathVariable String id, @PathVariable String entryId) {
        return Responses.written(WORK_KEY, workExperienceWriter.delete(id, entryId));
    }

    // ---- Education details of one candidate

    @PostMapping("/{id}/education_details")
    public ResponseEntity<Object> addEducation(@PathVariable String id, @RequestBody EducationListBody body) {
        requireRecords(body.educationDetails(), EDUCATION_KEY, properties.limits().maxEntriesPerCreate());
        return Responses.created(EDUCATION_KEY, educationService.addAll(id, body.educationDetails()));
    }

    @GetMapping("/{id}/education_details")
    public ResponseEntity<Object> listEducation(@PathVariable String id) {
        return Responses.listOrNoContent(EDUCATION_KEY, educationService.list(id));
    }

    @GetMapping("/{id}/education_details/{entryId}")
    public ResponseEntity<Object> getEducation(@PathVariable String id, @PathVariable String entryId) {
        return educationService.get(id, entryId)
                .map(entry -> ResponseEntity.ok((Object) Responses.body(EDUCATION_KEY, List.of(entry))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PatchMapping("/{id}/education_details/{entryId}")
    public ResponseEntity<Object> updateEducation(@PathVariable String id, @PathVariable String entryId,
                                                  @RequestBody JsonNode body) {
        return Responses.written(EDUCATION_KEY,
                educationWriter.update(id, entryId, JsonRecords.singleRecord(body, EDUCATION_KEY)));
    }

    @DeleteMapping("/{id}/education_details/{entryId}")
    public ResponseEntity<Object> deleteEducation(@PathVariable String id, @PathVariable String entryId) {
        return Responses.written(EDUCATION_KEY, educationWriter.delete(id, entryId));
    }

    // ---- Shared request checks

    /** A create body must hold a non-empty array of objects, within the per-request limit. */
    private static void requireRecords(List<?> records, String key, int max) {
        if (records == null || records.isEmpty() || records.contains(null)) {
            throw ApiException.invalidRequest("\"" + key + "\" must be a non-empty array of objects");
        }
        if (records.size() > max) {
            throw ApiException.limitExceeded("records in one request", max);
        }
    }
}
