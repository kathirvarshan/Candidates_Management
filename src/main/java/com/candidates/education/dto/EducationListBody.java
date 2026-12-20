package com.candidates.education.dto;

import java.util.List;

/** The body of an add request: {"education_details": [...]}. */
public record EducationListBody(List<EducationRequest> educationDetails) {
}
