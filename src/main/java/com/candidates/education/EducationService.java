package com.candidates.education;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.candidates.candidate.CandidateEntity;
import com.candidates.candidate.CandidateRepository;
import com.candidates.common.api.WriteResult;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.common.time.Period;
import com.candidates.common.time.TimeMapper;
import com.candidates.education.dto.EducationRequest;
import com.candidates.education.dto.EducationResponse;

/** Reads education entries and coordinates adding several at once. */
@Service
public class EducationService {

    private final CandidateRepository candidates;
    private final EducationRepository entries;
    private final EducationWriter writer;
    private final TimeMapper timeMapper;
    private final AppProperties properties;

    public EducationService(CandidateRepository candidates, EducationRepository entries,
                                 EducationWriter writer, TimeMapper timeMapper, AppProperties properties) {
        this.candidates = candidates;
        this.entries = entries;
        this.writer = writer;
        this.timeMapper = timeMapper;
        this.properties = properties;
    }

    /**
     * Adds each entry in its own transaction and returns one result per entry, in order.
     * If the candidate's existing entries plus the new ones would exceed the limit,
     * the whole request fails and nothing is added.
     */
    public List<WriteResult> addAll(String candidateUuid, List<EducationRequest> requests) {
        CandidateEntity candidate = candidates.findByUuid(candidateUuid)
                .orElseThrow(() -> ApiException.notFound("candidate"));
        int max = properties.limits().maxEntriesPerCandidate();
        if (entries.countByCandidateId(candidate.getId()) + requests.size() > max) {
            throw ApiException.limitExceeded("education entries for one candidate", max);
        }
        List<WriteResult> results = new ArrayList<>();
        for (EducationRequest request : requests) {
            try {
                results.add(writer.add(candidateUuid, request));
            } catch (ApiException e) {
                results.add(WriteResult.error(e));
            }
        }
        return results;
    }

    /** All entries of the candidate, newest start first. Empty if the candidate does not exist. */
    public List<EducationResponse> list(String candidateUuid) {
        return candidates.findByUuid(candidateUuid)
                .map(candidate -> listByCandidateId(candidate.getId()))
                .orElse(List.of());
    }

    public List<EducationResponse> listByCandidateId(Long candidateId) {
        return entries.findByCandidateIdOrderByStartDateDescIdDesc(candidateId).stream()
                .map(this::toResponse)
                .toList();
    }

    public Optional<EducationResponse> get(String candidateUuid, String entryUuid) {
        return candidates.findByUuid(candidateUuid)
                .flatMap(candidate -> entries.findByUuidAndCandidateId(entryUuid, candidate.getId()))
                .map(this::toResponse);
    }

    private EducationResponse toResponse(EducationEntity entry) {
        return new EducationResponse(
                entry.getUuid(),
                entry.getInstituteName(),
                entry.getDepartment(),
                entry.getDegree(),
                entry.getDegreeType(),
                Period.fromMillis(entry.getStartDate()),
                Period.fromMillis(entry.getEndDate()),
                entry.getEducationStatus(),
                timeMapper.toIso(entry.getCreatedTime()),
                timeMapper.toIso(entry.getModifiedTime()));
    }
}
