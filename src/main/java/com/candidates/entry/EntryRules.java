package com.candidates.entry;

import java.time.Clock;
import java.time.YearMonth;

import org.springframework.stereotype.Component;

import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;
import com.candidates.common.time.Period;

/**
 * The rules shared by work experience and education entries that involve more than one field.
 * They are checked on the complete entry: on create, and again on update after the change is applied.
 */
@Component
public class EntryRules {

    public static final String ON_GOING = "ON_GOING";
    public static final String COMPLETED = "COMPLETED";

    private final Clock clock;
    private final AppProperties properties;

    public EntryRules(Clock clock, AppProperties properties) {
        this.clock = clock;
        this.properties = properties;
    }

    /**
     * @param statusField the API name of the status field, used in error details
     */
    public void check(Period start, Period end, String status, String statusField) {
        YearMonth currentMonth = YearMonth.now(clock.withZone(properties.zone()));
        if (start.yearMonth().isAfter(currentMonth)) {
            throw ApiException.invalidData("start_period", "the current month or earlier");
        }
        if (ON_GOING.equals(status) && end != null) {
            throw ApiException.invalidData("end_period", "no end period when " + statusField + " is ON_GOING");
        }
        if (COMPLETED.equals(status) && end == null) {
            throw ApiException.mandatory("end_period");
        }
        if (end != null && end.yearMonth().isBefore(start.yearMonth())) {
            throw ApiException.invalidData("end_period", "the start period or later");
        }
    }
}
