package com.candidates.workexperience;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.candidates.candidate.CandidateEntity;
import com.candidates.candidate.CandidateRepository;
import com.candidates.common.api.JsonRecords;
import com.candidates.common.api.WriteResult;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.common.id.UuidV7Generator;
import com.candidates.common.time.Period;
import com.candidates.common.time.TimeMapper;
import com.candidates.common.validation.RecordValidator;
import com.candidates.entry.EntryRules;
import com.candidates.workexperience.dto.WorkExperienceRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * The transactional writes for work experience. Each method is one transaction.
 *
 * Every write first locks the owning candidate's row. That serialises writes for one candidate,
 * which makes the 50-entry limit check safe, and it lets the write update the candidate's
 * modified time and version in the same transaction.
 */
@Service
public class WorkExperienceWriter {

    private static final String STATUS_FIELD = "work_status";

    private final CandidateRepository candidates;
    private final WorkExperienceRepository entries;
    private final RecordValidator validator;
    private final EntryRules entryRules;
    private final UuidV7Generator uuidGenerator;
    private final TimeMapper timeMapper;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final Clock clock;

    public WorkExperienceWriter(CandidateRepository candidates, WorkExperienceRepository entries,
                                RecordValidator validator, EntryRules entryRules, UuidV7Generator uuidGenerator,
                                TimeMapper timeMapper, ObjectMapper objectMapper, AppProperties properties,
                                Clock clock) {
        this.candidates = candidates;
        this.entries = entries;
        this.validator = validator;
        this.entryRules = entryRules;
        this.uuidGenerator = uuidGenerator;
        this.timeMapper = timeMapper;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public WriteResult add(String candidateUuid, WorkExperienceRequest request) {
        validator.validateForCreate(request);
        entryRules.check(request.startPeriod(), request.endPeriod(), request.workStatus(), STATUS_FIELD);

        CandidateEntity candidate = lockCandidate(candidateUuid);
        int max = properties.limits().maxEntriesPerCandidate();
        if (entries.countByCandidateId(candidate.getId()) >= max) {
            throw ApiException.limitExceeded("work experience entries for one candidate", max);
        }

        long now = clock.millis();
        WorkExperienceEntity entry = new WorkExperienceEntity();
        entry.setUuid(uuidGenerator.next());
        entry.setCandidateId(candidate.getId());
        entry.setCompanyName(request.companyName());
        entry.setJobTitle(request.jobTitle());
        entry.setLocation(request.location());
        entry.setJobType(request.jobType());
        entry.setWorkSummary(request.workSummary());
        entry.setStartDate(request.startPeriod().startMillis());
        entry.setEndDate(request.endPeriod() == null ? null : request.endPeriod().endMillis());
        entry.setWorkStatus(request.workStatus());
        entry.setCreatedTime(now);
        entry.setModifiedTime(now);
        entries.save(entry);
        candidate.touch(now);

        return WriteResult.success("work experience added", ApiException.detailsOf(
                "id", entry.getUuid(),
                "created_time", timeMapper.toIso(now),
                "modified_time", timeMapper.toIso(now),
                "candidate_version", candidate.getVersion()));
    }

    @Transactional
    public WriteResult update(String candidateUuid, String entryUuid, ObjectNode record) {
        JsonRecords.rejectFields(record, "id", "created_time", "modified_time");
        JsonRecords.rejectNulls(record, "company_name", "job_title", "start_period", STATUS_FIELD);
        WorkExperienceRequest request = JsonRecords.bind(objectMapper, record, WorkExperienceRequest.class);
        validator.validateForUpdate(request);

        CandidateEntity candidate = lockCandidate(candidateUuid);
        WorkExperienceEntity entry = findOwned(entryUuid, candidate);

        // Only the fields that were sent are changed. A field sent as null is cleared.
        if (record.has("company_name")) entry.setCompanyName(request.companyName());
        if (record.has("job_title")) entry.setJobTitle(request.jobTitle());
        if (record.has("location")) entry.setLocation(request.location());
        if (record.has("job_type")) entry.setJobType(request.jobType());
        if (record.has("work_summary")) entry.setWorkSummary(request.workSummary());
        if (record.has("start_period")) entry.setStartDate(request.startPeriod().startMillis());
        if (record.has("end_period")) {
            entry.setEndDate(request.endPeriod() == null ? null : request.endPeriod().endMillis());
        }
        if (record.has(STATUS_FIELD)) entry.setWorkStatus(request.workStatus());

        // The entry as it will be stored must still satisfy the cross-field rules.
        entryRules.check(Period.fromMillis(entry.getStartDate()), Period.fromMillis(entry.getEndDate()),
                entry.getWorkStatus(), STATUS_FIELD);

        long now = clock.millis();
        entry.setModifiedTime(now);
        candidate.touch(now);

        return WriteResult.success("work experience updated", ApiException.detailsOf(
                "id", entry.getUuid(),
                "modified_time", timeMapper.toIso(now),
                "candidate_version", candidate.getVersion()));
    }

    @Transactional
    public WriteResult delete(String candidateUuid, String entryUuid) {
        CandidateEntity candidate = lockCandidate(candidateUuid);
        WorkExperienceEntity entry = findOwned(entryUuid, candidate);
        entries.delete(entry);
        candidate.touch(clock.millis());

        return WriteResult.success("work experience deleted", ApiException.detailsOf(
                "id", entry.getUuid(),
                "candidate_version", candidate.getVersion()));
    }

    private CandidateEntity lockCandidate(String candidateUuid) {
        return candidates.findByUuidForUpdate(candidateUuid)
                .orElseThrow(() -> ApiException.notFound("candidate"));
    }

    /** An entry that belongs to another candidate is reported exactly like one that does not exist. */
    private WorkExperienceEntity findOwned(String entryUuid, CandidateEntity candidate) {
        return entries.findByUuidAndCandidateId(entryUuid, candidate.getId())
                .orElseThrow(() -> ApiException.notFound("work experience"));
    }
}
