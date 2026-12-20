package com.candidates.common.time;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * A month and a year, the precision the API uses for work and education periods.
 * Stored as epoch millis at midnight UTC: the first day of the month for a start,
 * the last day of the month for an end.
 */
public record Period(
        @NotNull @Min(value = 1, message = "1 to 12") @Max(value = 12, message = "1 to 12") Integer month,
        @NotNull @Min(value = 1900, message = "a four-digit year from 1900")
        @Max(value = 9999, message = "a four-digit year") Integer year) {

    public YearMonth yearMonth() {
        return YearMonth.of(year, month);
    }

    public long startMillis() {
        return yearMonth().atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    public long endMillis() {
        return yearMonth().atEndOfMonth().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    public static Period fromMillis(Long epochMillis) {
        if (epochMillis == null) {
            return null;
        }
        YearMonth ym = YearMonth.from(Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC));
        return new Period(ym.getMonthValue(), ym.getYear());
    }
}
