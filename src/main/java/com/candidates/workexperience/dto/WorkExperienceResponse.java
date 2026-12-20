package com.candidates.workexperience.dto;

import com.candidates.common.time.Period;

/** A work experience entry as the API returns it. */
public record WorkExperienceResponse(
        String id,
        String companyName,
        String jobTitle,
        String location,
        String jobType,
        String workSummary,
        Period startPeriod,
        Period endPeriod,
        String workStatus,
        String createdTime,
        String modifiedTime) {
}
