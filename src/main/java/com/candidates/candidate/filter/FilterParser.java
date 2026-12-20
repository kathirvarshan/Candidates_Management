package com.candidates.candidate.filter;

import static com.candidates.candidate.filter.FilterField.BETWEEN;
import static com.candidates.candidate.filter.FilterField.IN;

import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.candidates.candidate.filter.FilterNode.Condition;
import com.candidates.candidate.filter.FilterNode.Group;
import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.common.error.ErrorCode;
import com.candidates.common.time.TimeMapper;
import com.candidates.skill.SkillCache;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Turns the "filters" query parameter into a validated FilterNode tree.
 *
 * The JSON is {"criteria": <condition or group>}. A condition is
 * {"field": {"api_name": ...}, "comparator": ..., "value": ...}; a group is
 * {"group": [...], "group_operator": "and" | "or"}.
 *
 * Everything is checked here: the structure, the field against the allow-list, the comparator
 * against the field, the shape of the value against the comparator, and the type of each value
 * against the field. Every failure is INVALID_QUERY with the path of the failing element,
 * so nothing unchecked reaches the query builder.
 */
@Component
public class FilterParser {

    private final ObjectMapper objectMapper;
    private final TimeMapper timeMapper;
    private final SkillCache skillCache;
    private final AppProperties.Limits limits;

    public FilterParser(ObjectMapper objectMapper, TimeMapper timeMapper, SkillCache skillCache,
                        AppProperties properties) {
        this.objectMapper = objectMapper;
        this.timeMapper = timeMapper;
        this.skillCache = skillCache;
        this.limits = properties.limits();
    }

    /** @return the parsed filter, or null when no filter was sent */
    public FilterNode parse(String filters) {
        if (filters == null || filters.isBlank()) {
            return null;
        }
        if (filters.length() > limits.maxFilterLength()) {
            throw error("filters", "reason", "longer than " + limits.maxFilterLength() + " characters");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(filters);
        } catch (JsonProcessingException e) {
            throw error("filters", "reason", "malformed JSON");
        }
        if (root == null || !root.isObject() || !root.has("criteria")) {
            throw error("filters", "reason", "must be an object with a \"criteria\" key");
        }
        int[] conditionCount = {0};
        return parseNode(root.get("criteria"), "criteria", 1, conditionCount);
    }

    private FilterNode parseNode(JsonNode node, String path, int depth, int[] conditionCount) {
        if (node == null || !node.isObject()) {
            throw error(path, "reason", "must be a condition or a group object");
        }
        if (depth > limits.maxFilterDepth()) {
            throw error(path, "reason", "nested deeper than " + limits.maxFilterDepth() + " levels");
        }
        return node.has("group")
                ? parseGroup(node, path, depth, conditionCount)
                : parseCondition(node, path, conditionCount);
    }

    private Group parseGroup(JsonNode node, String path, int depth, int[] conditionCount) {
        JsonNode members = node.get("group");
        if (!members.isArray() || members.size() < 2) {
            throw error(path + ".group", "reason", "must be an array of 2 or more conditions or groups");
        }
        String operator = node.path("group_operator").asText("");
        if (!operator.equals("and") && !operator.equals("or")) {
            throw error(path + ".group_operator", "expected", "and, or");
        }
        List<FilterNode> children = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            children.add(parseNode(members.get(i), path + ".group[" + i + "]", depth + 1, conditionCount));
        }
        return new Group(children, operator.equals("and"));
    }

    private Condition parseCondition(JsonNode node, String path, int[] conditionCount) {
        if (++conditionCount[0] > limits.maxFilterConditions()) {
            throw new ApiException(ErrorCode.LIMIT_EXCEEDED, "too many filter conditions",
                    ApiException.detailsOf("limit", limits.maxFilterConditions()));
        }
        JsonNode apiNameNode = node.path("field").path("api_name");
        if (!apiNameNode.isTextual()) {
            throw error(path + ".field.api_name", "reason", "is required");
        }
        FilterField field = FilterField.byApiName(apiNameNode.asText());
        if (field == null) {
            throw error(path + ".field.api_name", "reason", "unknown field '" + apiNameNode.asText() + "'");
        }
        String comparator = node.path("comparator").asText("");
        if (!field.comparators().contains(comparator)) {
            throw new ApiException(ErrorCode.INVALID_QUERY, "unsupported comparator", ApiException.detailsOf(
                    "path", path + ".comparator",
                    "api_name", field.apiName(),
                    "comparator", comparator,
                    "supported_comparators", field.comparators()));
        }
        return new Condition(field, comparator, parseValues(field, comparator, node.get("value"), path + ".value"));
    }

    /** Checks that the value's shape matches the comparator, then converts each value. */
    private List<Object> parseValues(FilterField field, String comparator, JsonNode value, String path) {
        if (value == null || value.isNull()) {
            throw shapeError(path, comparator, "a value");
        }
        if (comparator.equals(IN)) {
            if (!value.isArray() || value.isEmpty() || value.size() > limits.maxInValues()) {
                throw shapeError(path, comparator, "an array of 1 to " + limits.maxInValues() + " values");
            }
            return convertAll(field, value, path);
        }
        if (comparator.equals(BETWEEN)) {
            if (!value.isArray() || value.size() != 2) {
                throw shapeError(path, comparator, "an array of exactly 2 values");
            }
            List<Object> range = convertAll(field, value, path);
            if (compare(range.get(0), range.get(1)) > 0) {
                throw shapeError(path, comparator, "the lower value first");
            }
            return range;
        }
        if (value.isArray() || value.isObject()) {
            throw shapeError(path, comparator, "a single value, not an array");
        }
        return List.of(convert(field, value, path));
    }

    private List<Object> convertAll(FilterField field, JsonNode array, String path) {
        List<Object> values = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            values.add(convert(field, array.get(i), path + "[" + i + "]"));
        }
        return values;
    }

    /** Converts one JSON value to the field's type, or fails if it is the wrong type. */
    private Object convert(FilterField field, JsonNode value, String path) {
        switch (field.type()) {
            case TEXT:
                if (!value.isTextual()) {
                    throw error(path, "expected", "a string");
                }
                return value.asText();
            case NUMBER:
                if (!value.isIntegralNumber() || !value.canConvertToLong()) {
                    throw error(path, "expected", "a whole number");
                }
                return value.asLong();
            case TIME:
                if (!value.isTextual()) {
                    throw error(path, "expected", "an ISO 8601 time, e.g. 2026-12-17T13:24:37+05:30");
                }
                try {
                    return timeMapper.toEpochMillis(value.asText());
                } catch (DateTimeParseException e) {
                    throw error(path, "expected", "an ISO 8601 time, e.g. 2026-12-17T13:24:37+05:30");
                }
            case SKILL:
            default:
                return convertSkill(value, path);
        }
    }

    /** A number is a skill id; a string is a skill name. Either must be a system skill. */
    private Long convertSkill(JsonNode value, String path) {
        if (value.isIntegralNumber() && skillCache.exists(value.asLong())) {
            return value.asLong();
        }
        if (value.isTextual()) {
            Long id = skillCache.idOf(value.asText()).orElse(null);
            if (id != null) {
                return id;
            }
        }
        throw error(path, "reason", "not a system skill: " + value.asText());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compare(Object lower, Object upper) {
        return ((Comparable) lower).compareTo(upper);
    }

    private static ApiException shapeError(String path, String comparator, String expected) {
        return new ApiException(ErrorCode.INVALID_QUERY, "comparator and value do not match",
                ApiException.detailsOf("path", path, "comparator", comparator, "expected", expected));
    }

    private static ApiException error(String path, String key, Object value) {
        Map<String, Object> details = ApiException.detailsOf("path", path, key, value);
        return new ApiException(ErrorCode.INVALID_QUERY, ErrorCode.INVALID_QUERY.message(), details);
    }
}
