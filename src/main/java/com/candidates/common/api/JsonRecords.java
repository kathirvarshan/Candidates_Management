package com.candidates.common.api;

import com.candidates.common.error.ApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Helpers for update requests, which are read as raw JSON.
 *
 * A partial update must tell a field that was not sent (leave it alone) from a field sent as null
 * (clear it). A plain record cannot: both arrive as null. So the update body is kept as JSON to
 * see which fields are present, and is also bound to the request record to validate their values.
 */
public final class JsonRecords {

    private JsonRecords() {
    }

    /** Returns the one object inside {"<key>": [ {...} ]}, or fails with INVALID_REQUEST. */
    public static ObjectNode singleRecord(JsonNode body, String key) {
        JsonNode records = body == null ? null : body.get(key);
        if (records == null || !records.isArray() || records.size() != 1 || !records.get(0).isObject()) {
            throw ApiException.invalidRequest("the body must be {\"" + key + "\": [ {...} ]} with exactly one record");
        }
        return (ObjectNode) records.get(0);
    }

    /** Binds the JSON to a record class. An unknown field or a wrong value type is INVALID_REQUEST. */
    public static <T> T bind(ObjectMapper objectMapper, JsonNode json, Class<T> type) {
        try {
            return objectMapper.treeToValue(json, type);
        } catch (UnrecognizedPropertyException e) {
            throw ApiException.invalidRequest("unknown field '" + e.getPropertyName() + "'");
        } catch (JsonProcessingException e) {
            throw ApiException.invalidRequest("malformed JSON or wrong value type");
        }
    }

    /** Fails with NOT_ALLOWED if the record carries any of the given fields. */
    public static void rejectFields(ObjectNode record, String... fields) {
        for (String field : fields) {
            if (record.has(field)) {
                throw ApiException.notAllowed(field);
            }
        }
    }

    /** Fails if a field that must always have a value was sent as null. */
    public static void rejectNulls(ObjectNode record, String... fields) {
        for (String field : fields) {
            if (record.has(field) && record.get(field).isNull()) {
                throw ApiException.invalidData(field, "a value; this field cannot be cleared");
            }
        }
    }
}
