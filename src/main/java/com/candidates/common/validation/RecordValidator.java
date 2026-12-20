package com.candidates.common.validation;

import java.util.Comparator;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.candidates.common.error.ApiException;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;

/**
 * Runs the Bean Validation annotations of one record and reports the first violation as an ApiException.
 *
 * Services call this for each record, instead of putting @Valid on the controller parameter,
 * so that a bulk request gets one result per record rather than failing as a whole.
 */
@Component
public class RecordValidator {

    private final Validator validator;

    public RecordValidator(Validator validator) {
        this.validator = validator;
    }

    /** Validates the rules that always apply, plus the create-only rules. */
    public void validateForCreate(Object record) {
        validate(record, Default.class, OnCreate.class);
    }

    /** Validates only the rules that always apply. Fields that are absent (null) pass. */
    public void validateForUpdate(Object record) {
        validate(record, Default.class);
    }

    private void validate(Object record, Class<?>... groups) {
        Set<ConstraintViolation<Object>> violations = validator.validate(record, groups);
        if (violations.isEmpty()) {
            return;
        }
        // Sort so the reported violation is the same on every run.
        ConstraintViolation<Object> first = violations.stream()
                .min(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .orElseThrow();
        String apiName = toApiName(first.getPropertyPath().toString());
        Class<?> constraint = first.getConstraintDescriptor().getAnnotation().annotationType();
        if (constraint == NotNull.class || constraint == NotBlank.class || constraint == NotEmpty.class) {
            throw ApiException.mandatory(apiName);
        }
        throw ApiException.invalidData(apiName, first.getMessage());
    }

    /** currentCtc.amount -> current_ctc.amount, matching the JSON field names. */
    static String toApiName(String propertyPath) {
        return propertyPath.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }
}
