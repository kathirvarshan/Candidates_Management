package com.candidates.candidate.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** A CTC as entered: amount, currency and period. Nothing is converted. */
public record CtcDto(
        @NotNull @Min(value = 0, message = "0 or more") Long amount,
        @Pattern(regexp = "[A-Z]{3}", message = "a 3-letter ISO-4217 currency code") String currency,
        @Pattern(regexp = "day|month|year", message = "day, month or year") String duration) {
}
