package com.candidates.candidate.dto;

import java.util.List;

import com.candidates.education.dto.EducationResponse;
import com.candidates.skill.dto.SkillResponse;
import com.candidates.workexperience.dto.WorkExperienceResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A candidate as the API returns it. The id is the public UUID and the times are ISO 8601.
 * work_experience and education_details appear only when the request asked for them.
 */
public record CandidateResponse(
        String id,
        String firstName,
        String lastName,
        String email,
        String mobileNo,
        String photo,
        String address,
        String city,
        String country,
        List<SkillResponse> skills,
        String summary,
        String currentTitle,
        String currentCompany,
        Integer totalExperienceMonths,
        Integer noticePeriodDays,
        String status,
        CtcDto currentCtc,
        CtcDto expectedCtc,
        String linkedinUrl,
        String createdTime,
        String modifiedTime,
        Integer version,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<WorkExperienceResponse> workExperience,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<EducationResponse> educationDetails) {
}
