package com.candidates.candidate.dto;

import jakarta.validation.constraints.NotNull;

/** A reference to a system skill in a create request: {"id": 7}. */
public record SkillRef(@NotNull Long id) {
}
