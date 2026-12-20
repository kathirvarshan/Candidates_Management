package com.candidates.common.time;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.candidates.common.config.AppProperties;

/**
 * Converts between the database's epoch millis and the API's ISO 8601 times
 * in the data centre's time zone, e.g. 2026-12-17T13:24:37+05:30.
 */
@Component
public class TimeMapper {

    private final AppProperties properties;

    public TimeMapper(AppProperties properties) {
        this.properties = properties;
    }

    public String toIso(Long epochMillis) {
        if (epochMillis == null) {
            return null;
        }
        return OffsetDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), properties.zone())
                .truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /**
     * Parses an ISO 8601 time. A value without an offset is read in the data centre's time zone.
     *
     * @throws DateTimeParseException if the text is not an ISO 8601 date-time
     */
    public long toEpochMillis(String iso) {
        try {
            return OffsetDateTime.parse(iso).toInstant().toEpochMilli();
        } catch (DateTimeParseException noOffset) {
            return LocalDateTime.parse(iso).atZone(properties.zone()).toInstant().toEpochMilli();
        }
    }
}
