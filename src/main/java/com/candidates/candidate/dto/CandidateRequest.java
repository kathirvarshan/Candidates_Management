package com.candidates.candidate.dto;

import java.util.List;

import com.candidates.common.validation.OnCreate;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The candidate fields of a create or update request.
 *
 * Format and length rules apply whenever a value is present. Rules in the OnCreate group
 * (mandatory fields) apply only on create; on update an absent field is simply left unchanged.
 * Rules that need stored data, such as a duplicate email, are checked in the service.
 */
public record CandidateRequest(
        @NotBlank(groups = OnCreate.class)
        @Size(max = 100, message = "up to 100 characters")
        @Pattern(regexp = NAME, message = NAME_RULE)
        String firstName,

        @Size(max = 100, message = "up to 100 characters")
        @Pattern(regexp = NAME, message = NAME_RULE)
        String lastName,

        @NotBlank(groups = OnCreate.class)
        @Email(message = "a valid email address")
        @Size(max = 254, message = "up to 254 characters")
        String email,

        @Size(max = 30, message = "a phone number in international format, e.g. +919800000001")
        String mobileNo,

        @Size(max = 512, message = "up to 512 characters")
        @Pattern(regexp = "^(?!/)(?!.*\\.\\.)[A-Za-z0-9!_.*'()/-]+$", message = "an S3 object key, not a URL")
        String photo,

        @Size(max = 250, message = "up to 250 characters")
        String address,

        @Size(max = 100, message = "up to 100 characters")
        String city,

        @Pattern(regexp = "[A-Z]{2}", message = "a 2-letter ISO-3166 country code")
        String country,

        @Valid
        List<@NotNull @Valid SkillRef> skills,

        @Size(max = 2500, message = "up to 2500 characters")
        String summary,

        @Size(max = 256, message = "up to 256 characters")
        String currentTitle,

        @Size(max = 256, message = "up to 256 characters")
        String currentCompany,

        @Min(value = 0, message = "0 or more")
        Integer totalExperienceMonths,

        @Min(value = 0, message = "0 or more")
        Integer noticePeriodDays,

        @Pattern(regexp = "ACTIVE|PLACED|BLACKLISTED", message = "ACTIVE, PLACED or BLACKLISTED")
        String status,

        @Valid
        CtcDto currentCtc,

        @Valid
        CtcDto expectedCtc,

        @Size(max = 250, message = "up to 250 characters")
        @Pattern(regexp = "^https://www\\.linkedin\\.com/.*", message = "a URL starting with https://www.linkedin.com/")
        String linkedinUrl) {

    /** Starts with a letter; then letters, spaces, dots, apostrophes and hyphens. */
    static final String NAME = "^\\p{L}[\\p{L} .'-]*$";
    static final String NAME_RULE = "letters, spaces, dots, apostrophes and hyphens, starting with a letter";
}
