package com.candidates.education.dto;

import com.candidates.common.time.Period;
import com.candidates.common.validation.OnCreate;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The fields of an education entry in a create or update request.
 * Rules in the OnCreate group apply only on create. The rules that involve more than one
 * field (status against end period, end not before start) are in EntryRules.
 */
public record EducationRequest(
        @NotBlank(groups = OnCreate.class)
        @Size(min = 1, max = 256, message = "1 to 256 characters")
        String instituteName,

        @Size(max = 256, message = "up to 256 characters")
        String department,

        @NotBlank(groups = OnCreate.class)
        @Size(min = 1, max = 256, message = "1 to 256 characters")
        String degree,

        @Pattern(regexp = "diploma|bachelor|master|doctorate", message = "diploma, bachelor, master or doctorate")
        String degreeType,

        @NotNull(groups = OnCreate.class)
        @Valid
        Period startPeriod,

        @Valid
        Period endPeriod,

        @NotBlank(groups = OnCreate.class)
        @Pattern(regexp = "ON_GOING|COMPLETED", message = "ON_GOING or COMPLETED")
        String educationStatus) {
}
