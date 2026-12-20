package com.candidates.candidate;

import java.util.List;

import org.springframework.stereotype.Component;

import com.candidates.candidate.dto.CandidateRequest;
import com.candidates.candidate.dto.CandidateResponse;
import com.candidates.candidate.dto.CtcDto;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.common.time.TimeMapper;
import com.candidates.education.dto.EducationResponse;
import com.candidates.skill.SkillCache;
import com.candidates.workexperience.dto.WorkExperienceResponse;

/** Converts between the API's candidate classes and the database entity. */
@Component
public class CandidateMapper {

    private static final String DEFAULT_STATUS = "ACTIVE";
    private static final String DEFAULT_DURATION = "year";

    private final SkillCache skillCache;
    private final TimeMapper timeMapper;
    private final AppProperties properties;

    public CandidateMapper(SkillCache skillCache, TimeMapper timeMapper, AppProperties properties) {
        this.skillCache = skillCache;
        this.timeMapper = timeMapper;
        this.properties = properties;
    }

    /** Builds a new entity from a validated create request. Ids, times and skills are set by the caller. */
    public CandidateEntity toNewEntity(CandidateRequest request) {
        CandidateEntity entity = new CandidateEntity();
        entity.setFirstName(request.firstName().trim());
        entity.setLastName(request.lastName());
        entity.setEmail(request.email().trim());
        entity.setMobileNo(normaliseMobile(request.mobileNo()));
        entity.setPhotoKey(request.photo());
        entity.setAddress(request.address());
        entity.setCity(request.city());
        entity.setCountry(request.country());
        entity.setSummary(request.summary());
        entity.setCurrentTitle(request.currentTitle());
        entity.setCurrentCompany(request.currentCompany());
        entity.setTotalExperienceMonths(request.totalExperienceMonths());
        entity.setNoticePeriodDays(request.noticePeriodDays());
        entity.setStatus(request.status() == null ? DEFAULT_STATUS : request.status());
        applyCurrentCtc(entity, request.currentCtc());
        applyExpectedCtc(entity, request.expectedCtc());
        entity.setLinkedinUrl(request.linkedinUrl());
        return entity;
    }

    /** A null CTC clears all three columns. A missing currency or period gets its default. */
    public void applyCurrentCtc(CandidateEntity entity, CtcDto ctc) {
        entity.setCurrentCtcAmount(ctc == null ? null : ctc.amount());
        entity.setCurrentCtcCurrency(ctc == null ? null : currencyOrDefault(ctc));
        entity.setCurrentCtcDuration(ctc == null ? null : durationOrDefault(ctc));
    }

    public void applyExpectedCtc(CandidateEntity entity, CtcDto ctc) {
        entity.setExpectedCtcAmount(ctc == null ? null : ctc.amount());
        entity.setExpectedCtcCurrency(ctc == null ? null : currencyOrDefault(ctc));
        entity.setExpectedCtcDuration(ctc == null ? null : durationOrDefault(ctc));
    }

    private String currencyOrDefault(CtcDto ctc) {
        return ctc.currency() == null ? properties.defaultCurrency() : ctc.currency();
    }

    private String durationOrDefault(CtcDto ctc) {
        return ctc.duration() == null ? DEFAULT_DURATION : ctc.duration();
    }

    /** Removes spaces, dashes and brackets, then requires the international format +<country><number>. */
    public String normaliseMobile(String mobile) {
        if (mobile == null) {
            return null;
        }
        String digits = mobile.replaceAll("[\\s()-]", "");
        if (!digits.matches("^\\+[1-9]\\d{7,14}$")) {
            throw ApiException.invalidData("mobile_no", "a phone number in international format, e.g. +919800000001");
        }
        return digits;
    }

    public CandidateResponse toResponse(CandidateEntity entity) {
        return toResponse(entity, null, null);
    }

    public CandidateResponse toResponse(CandidateEntity entity, List<WorkExperienceResponse> workExperience,
                                        List<EducationResponse> educationDetails) {
        return new CandidateResponse(
                entity.getUuid(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getEmail(),
                entity.getMobileNo(),
                entity.getPhotoKey(),
                entity.getAddress(),
                entity.getCity(),
                entity.getCountry(),
                // The ids come from the candidate row; the names come from the cache. No join.
                entity.getSkills().stream().map(skillCache::toResponse).toList(),
                entity.getSummary(),
                entity.getCurrentTitle(),
                entity.getCurrentCompany(),
                entity.getTotalExperienceMonths(),
                entity.getNoticePeriodDays(),
                entity.getStatus(),
                ctc(entity.getCurrentCtcAmount(), entity.getCurrentCtcCurrency(), entity.getCurrentCtcDuration()),
                ctc(entity.getExpectedCtcAmount(), entity.getExpectedCtcCurrency(), entity.getExpectedCtcDuration()),
                entity.getLinkedinUrl(),
                timeMapper.toIso(entity.getCreatedTime()),
                timeMapper.toIso(entity.getModifiedTime()),
                entity.getVersion(),
                workExperience,
                educationDetails);
    }

    private static CtcDto ctc(Long amount, String currency, String duration) {
        return amount == null ? null : new CtcDto(amount, currency, duration);
    }
}
