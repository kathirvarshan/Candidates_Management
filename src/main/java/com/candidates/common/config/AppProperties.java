package com.candidates.common.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code app.*} in application.properties. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String dcTimeZone, String defaultCurrency, Limits limits) {

    /** The data centre's time zone. API times are shown in it. */
    public ZoneId zone() {
        return ZoneId.of(dcTimeZone);
    }

    public record Limits(
            int maxCandidatesPerCreate,
            int maxEntriesPerCreate,
            int maxSkillsPerCandidate,
            int maxEntriesPerCandidate,
            int defaultPerPage,
            int maxPerPage,
            int maxFilterLength,
            int maxFilterConditions,
            int maxFilterDepth,
            int maxInValues) {
    }
}
