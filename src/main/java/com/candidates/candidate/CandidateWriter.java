package com.candidates.candidate;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.candidates.candidate.dto.CandidateRequest;
import com.candidates.candidate.dto.SkillRef;
import com.candidates.common.api.JsonRecords;
import com.candidates.common.error.ApiException;
import com.candidates.common.error.ErrorCode;
import com.candidates.common.id.UuidV7Generator;
import com.candidates.common.validation.RecordValidator;
import com.candidates.skill.CandidateSkillService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * The transactional writes for candidates. Each method is one transaction.
 *
 * This is a separate class from CandidateService on purpose: Spring applies @Transactional only
 * when a method is called from another bean. A bulk create calls create() once per record,
 * so each record commits or rolls back by itself.
 */
@Service
public class CandidateWriter {

    private final CandidateRepository candidates;
    private final CandidateSkillService skillService;
    private final CandidateMapper mapper;
    private final RecordValidator validator;
    private final UuidV7Generator uuidGenerator;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public CandidateWriter(CandidateRepository candidates, CandidateSkillService skillService,
                           CandidateMapper mapper, RecordValidator validator, UuidV7Generator uuidGenerator,
                           ObjectMapper objectMapper, Clock clock) {
        this.candidates = candidates;
        this.skillService = skillService;
        this.mapper = mapper;
        this.validator = validator;
        this.uuidGenerator = uuidGenerator;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public CandidateEntity create(CandidateRequest request) {
        validator.validateForCreate(request);
        List<Long> skillIds = skillService.validateNew(skillIdsOf(request));

        long now = clock.millis();
        CandidateEntity candidate = mapper.toNewEntity(request);
        candidate.setUuid(uuidGenerator.next());
        candidate.setSkills(skillIds);
        candidate.setCreatedTime(now);
        candidate.setModifiedTime(now);
        candidate.setVersion(1);

        // A duplicate email fails here on the unique index, which is safe against two
        // concurrent creates. CandidateService turns that failure into DUPLICATE_DATA.
        candidates.saveAndFlush(candidate);
        skillService.insertAll(candidate.getId(), skillIds);
        return candidate;
    }

    @Transactional
    public CandidateEntity update(String uuid, ObjectNode record) {
        JsonRecords.rejectFields(record, "id", "email", "mobile_no", "created_time", "modified_time");
        JsonRecords.rejectNulls(record, "first_name", "status", "skills");
        int clientVersion = requireVersion(record);

        // Bind everything except version and skills to the request record, to validate the values.
        ObjectNode fields = record.deepCopy();
        fields.remove(List.of("version", "skills"));
        CandidateRequest request = JsonRecords.bind(objectMapper, fields, CandidateRequest.class);
        validator.validateForUpdate(request);

        // Lock the row, then compare versions. With the lock held, no other request can change
        // the candidate between the comparison and the write.
        CandidateEntity candidate = candidates.findByUuidForUpdate(uuid)
                .orElseThrow(() -> ApiException.notFound("candidate"));
        if (clientVersion != candidate.getVersion()) {
            throw new ApiException(ErrorCode.CONFLICT, ErrorCode.CONFLICT.message(),
                    ApiException.detailsOf("current_version", candidate.getVersion()));
        }

        // Only the fields that were sent are changed. A field sent as null is cleared.
        if (record.has("first_name")) candidate.setFirstName(request.firstName().trim());
        if (record.has("last_name")) candidate.setLastName(request.lastName());
        if (record.has("photo")) candidate.setPhotoKey(request.photo());
        if (record.has("address")) candidate.setAddress(request.address());
        if (record.has("city")) candidate.setCity(request.city());
        if (record.has("country")) candidate.setCountry(request.country());
        if (record.has("summary")) candidate.setSummary(request.summary());
        if (record.has("current_title")) candidate.setCurrentTitle(request.currentTitle());
        if (record.has("current_company")) candidate.setCurrentCompany(request.currentCompany());
        if (record.has("total_experience_months")) candidate.setTotalExperienceMonths(request.totalExperienceMonths());
        if (record.has("notice_period_days")) candidate.setNoticePeriodDays(request.noticePeriodDays());
        if (record.has("status")) candidate.setStatus(request.status());
        if (record.has("current_ctc")) mapper.applyCurrentCtc(candidate, request.currentCtc());
        if (record.has("expected_ctc")) mapper.applyExpectedCtc(candidate, request.expectedCtc());
        if (record.has("linkedin_url")) candidate.setLinkedinUrl(request.linkedinUrl());

        if (record.has("skills")) {
            applySkillChanges(candidate, record.get("skills"));
        }
        candidate.touch(clock.millis());
        return candidate;
    }

    @Transactional
    public void delete(String uuid) {
        CandidateEntity candidate = candidates.findByUuidForUpdate(uuid)
                .orElseThrow(() -> ApiException.notFound("candidate"));
        // The child tables' foreign keys use ON DELETE CASCADE, so this one delete
        // also removes the candidate's skills, work experience and education.
        candidates.delete(candidate);
    }

    private static List<Long> skillIdsOf(CandidateRequest request) {
        return request.skills() == null ? List.of() : request.skills().stream().map(SkillRef::id).toList();
    }

    private static int requireVersion(ObjectNode record) {
        JsonNode version = record.get("version");
        if (version == null || version.isNull()) {
            throw ApiException.mandatory("version");
        }
        if (!version.isIntegralNumber() || !version.canConvertToInt()) {
            throw ApiException.invalidData("version", "the version number last read");
        }
        return version.intValue();
    }

    /**
     * An update carries only the skill changes: {"id": 52} adds a skill and
     * {"id": 45, "_delete": null} removes one. Skills that are not mentioned stay as they are.
     */
    private void applySkillChanges(CandidateEntity candidate, JsonNode changes) {
        if (!changes.isArray()) {
            throw ApiException.invalidData("skills", "an array of {\"id\": ...} objects");
        }
        Set<Long> add = new LinkedHashSet<>();
        Set<Long> remove = new LinkedHashSet<>();
        for (JsonNode change : changes) {
            JsonNode id = change.get("id");
            if (!change.isObject() || id == null || !id.isIntegralNumber()) {
                throw ApiException.invalidData("skills", "objects with a numeric \"id\"");
            }
            if (change.has("_delete")) {
                if (!change.get("_delete").isNull()) {
                    throw ApiException.invalidData("skills", "\"_delete\": null to remove a skill");
                }
                remove.add(id.asLong());
            } else {
                add.add(id.asLong());
            }
        }
        // A new list object, so the skills column is rewritten.
        candidate.setSkills(skillService.applyChanges(candidate.getId(), add, remove));
    }
}
