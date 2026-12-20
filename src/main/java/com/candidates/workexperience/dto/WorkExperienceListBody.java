package com.candidates.workexperience.dto;

import java.util.List;

/** The body of an add request: {"work_experience": [...]}. */
public record WorkExperienceListBody(List<WorkExperienceRequest> workExperience) {
}
