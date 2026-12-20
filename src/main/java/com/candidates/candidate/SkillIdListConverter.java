package com.candidates.candidate;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Stores a list of skill ids in the candidates.skills column as a JSON array, e.g. [7,12,45]. */
@Converter
public class SkillIdListConverter implements AttributeConverter<List<Long>, String> {

    @Override
    public String convertToDatabaseColumn(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return "[]";
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
    }

    @Override
    public List<Long> convertToEntityAttribute(String column) {
        List<Long> ids = new ArrayList<>();
        if (column == null) {
            return ids;
        }
        String body = column.replace("[", "").replace("]", "").trim();
        if (body.isEmpty()) {
            return ids;
        }
        for (String part : body.split(",")) {
            ids.add(Long.parseLong(part.trim()));
        }
        return ids;
    }
}
