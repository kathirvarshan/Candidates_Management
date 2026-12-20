package com.candidates.candidate.dto;

import java.util.List;

/** The body of a create request: {"candidates": [...]}. */
public record CandidateListBody(List<CandidateRequest> candidates) {
}
