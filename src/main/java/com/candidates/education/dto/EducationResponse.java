package com.candidates.education.dto;

import com.candidates.common.time.Period;

/** An education entry as the API returns it. */
public record EducationResponse(
        String id,
        String instituteName,
        String department,
        String degree,
        String degreeType,
        Period startPeriod,
        Period endPeriod,
        String educationStatus,
        String createdTime,
        String modifiedTime) {
}
