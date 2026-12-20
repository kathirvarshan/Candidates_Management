package com.candidates.candidate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import com.candidates.candidate.dto.CandidateRequest;
import com.candidates.candidate.dto.CandidateResponse;
import com.candidates.candidate.filter.CandidateSpecifications;
import com.candidates.candidate.filter.FilterParser;
import com.candidates.candidate.search.SearchSpecifications;
import com.candidates.common.api.PageResult;
import com.candidates.common.api.Paging;
import com.candidates.common.api.WriteResult;
import com.candidates.common.error.ApiException;
import com.candidates.common.error.ErrorCode;
import com.candidates.common.time.TimeMapper;
import com.candidates.education.EducationService;
import com.candidates.education.dto.EducationResponse;
import com.candidates.skill.SkillCache;
import com.candidates.workexperience.WorkExperienceService;
import com.candidates.workexperience.dto.WorkExperienceResponse;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** The candidate use cases: reads, and the coordination of writes done by CandidateWriter. */
@Service
public class CandidateService {

    private static final String INCLUDE_WORK_EXPERIENCE = "$.work_experience";
    private static final String INCLUDE_EDUCATION = "$.education_details";
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final int MIN_SEARCH_LENGTH = 2;

    private final CandidateRepository candidates;
    private final CandidateQueryRepository queries;
    private final CandidateWriter writer;
    private final CandidateMapper mapper;
    private final FilterParser filterParser;
    private final SkillCache skillCache;
    private final TimeMapper timeMapper;
    private final WorkExperienceService workExperienceService;
    private final EducationService educationService;

    public CandidateService(CandidateRepository candidates, CandidateQueryRepository queries,
                            CandidateWriter writer, CandidateMapper mapper, FilterParser filterParser,
                            SkillCache skillCache, TimeMapper timeMapper,
                            WorkExperienceService workExperienceService, EducationService educationService) {
        this.candidates = candidates;
        this.queries = queries;
        this.writer = writer;
        this.mapper = mapper;
        this.filterParser = filterParser;
        this.skillCache = skillCache;
        this.timeMapper = timeMapper;
        this.workExperienceService = workExperienceService;
        this.educationService = educationService;
    }

    /** Creates each candidate in its own transaction and returns one result per record, in order. */
    public List<WriteResult> createAll(List<CandidateRequest> requests) {
        List<WriteResult> results = new ArrayList<>();
        for (CandidateRequest request : requests) {
            try {
                CandidateEntity created = writer.create(request);
                results.add(WriteResult.success("candidate created", ApiException.detailsOf(
                        "id", created.getUuid(),
                        "created_time", timeMapper.toIso(created.getCreatedTime()),
                        "modified_time", timeMapper.toIso(created.getModifiedTime()))));
            } catch (ApiException e) {
                results.add(WriteResult.error(e));
            } catch (DataIntegrityViolationException e) {
                results.add(WriteResult.error(duplicateEmailOrRethrow(request, e)));
            }
        }
        return results;
    }

    /** The unique index on email rejected the insert: report which candidate already has it. */
    private ApiException duplicateEmailOrRethrow(CandidateRequest request, DataIntegrityViolationException cause) {
        CandidateEntity existing = candidates.findByEmail(request.email().trim()).orElseThrow(() -> cause);
        return new ApiException(ErrorCode.DUPLICATE_DATA, ErrorCode.DUPLICATE_DATA.message(),
                ApiException.detailsOf("api_name", "email", "id", existing.getUuid()));
    }

    /**
     * @param include the include_inner_details parameter, or null
     * @return the candidate, or empty when no candidate has the id
     */
    public Optional<CandidateResponse> get(String uuid, String include) {
        boolean withWorkExperience = false;
        boolean withEducation = false;
        if (include != null && !include.isBlank()) {
            for (String part : include.split(",")) {
                String value = part.trim();
                if (value.equals(INCLUDE_WORK_EXPERIENCE)) {
                    withWorkExperience = true;
                } else if (value.equals(INCLUDE_EDUCATION)) {
                    withEducation = true;
                } else {
                    throw ApiException.invalidData("include_inner_details",
                            INCLUDE_WORK_EXPERIENCE + " and/or " + INCLUDE_EDUCATION + ", separated by commas");
                }
            }
        }
        Optional<CandidateEntity> found = candidates.findByUuid(uuid);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        CandidateEntity candidate = found.get();
        // Entries are loaded only when asked for: one extra indexed query each.
        List<WorkExperienceResponse> workExperience =
                withWorkExperience ? workExperienceService.listByCandidateId(candidate.getId()) : null;
        List<EducationResponse> education =
                withEducation ? educationService.listByCandidateId(candidate.getId()) : null;
        return Optional.of(mapper.toResponse(candidate, workExperience, education));
    }

    /** One page of candidates matching the filter, most recently modified first. One SQL query. */
    public PageResult<CandidateResponse> list(String filters, Paging paging) {
        Specification<CandidateEntity> where = CandidateSpecifications.fromFilter(filterParser.parse(filters));
        return toResponses(queries.findPage(where, paging));
    }

    /** One page of candidates matching every term of the search word, and the filter if given. */
    public PageResult<CandidateResponse> search(String word, String filters, Paging paging) {
        if (word == null || word.isBlank()) {
            throw ApiException.mandatory("word");
        }
        String trimmed = word.trim();
        if (trimmed.length() < MIN_SEARCH_LENGTH || trimmed.length() > MAX_SEARCH_LENGTH) {
            throw ApiException.invalidData("word", MIN_SEARCH_LENGTH + " to " + MAX_SEARCH_LENGTH + " characters");
        }
        List<String> terms = Arrays.asList(trimmed.split("\\s+"));
        Specification<CandidateEntity> where = SearchSpecifications.forTerms(terms, skillCache);
        Specification<CandidateEntity> filter = CandidateSpecifications.fromFilter(filterParser.parse(filters));
        if (filter != null) {
            where = where.and(filter);
        }
        return toResponses(queries.findPage(where, paging));
    }

    public WriteResult update(String uuid, ObjectNode record) {
        CandidateEntity updated = writer.update(uuid, record);
        return WriteResult.success("candidate updated", ApiException.detailsOf(
                "id", updated.getUuid(),
                "modified_time", timeMapper.toIso(updated.getModifiedTime()),
                "version", updated.getVersion()));
    }

    public WriteResult delete(String uuid) {
        writer.delete(uuid);
        return WriteResult.success("candidate deleted", ApiException.detailsOf("id", uuid));
    }

    private PageResult<CandidateResponse> toResponses(PageResult<CandidateEntity> page) {
        return new PageResult<>(page.items().stream().map(mapper::toResponse).toList(), page.moreRecords());
    }
}
