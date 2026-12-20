package com.candidates.candidate.filter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A field that can be filtered on: its API name, the entity attribute behind it, its value type
 * and the comparators it allows. This list is the allow-list: nothing outside it reaches a query.
 */
public record FilterField(String apiName, String attribute, Type type, List<String> comparators) {

    public enum Type { TEXT, NUMBER, TIME, SKILL }

    public static final String EQUAL = "equal";
    public static final String NOT_EQUAL = "not_equal";
    public static final String IN = "in";
    public static final String STARTS_WITH = "starts_with";
    public static final String GREATER_THAN = "greater_than";
    public static final String GREATER_EQUAL = "greater_equal";
    public static final String LESS_THAN = "less_than";
    public static final String LESS_EQUAL = "less_equal";
    public static final String BETWEEN = "between";

    private static final List<String> NAME_OPS = List.of(EQUAL, NOT_EQUAL, STARTS_WITH);
    private static final List<String> TEXT_OPS = List.of(EQUAL, NOT_EQUAL, IN, STARTS_WITH);
    private static final List<String> CHOICE_OPS = List.of(EQUAL, NOT_EQUAL, IN);
    private static final List<String> CODE_OPS = List.of(EQUAL, IN);
    private static final List<String> NUMBER_OPS =
            List.of(EQUAL, GREATER_THAN, GREATER_EQUAL, LESS_THAN, LESS_EQUAL, BETWEEN);
    private static final List<String> TIME_OPS = List.of(GREATER_THAN, LESS_THAN, BETWEEN);

    private static final Map<String, FilterField> FIELDS = new LinkedHashMap<>();

    static {
        add("first_name", "firstName", Type.TEXT, NAME_OPS);
        add("last_name", "lastName", Type.TEXT, NAME_OPS);
        add("email", "email", Type.TEXT, List.of(EQUAL, STARTS_WITH));
        add("city", "city", Type.TEXT, TEXT_OPS);
        add("current_title", "currentTitle", Type.TEXT, TEXT_OPS);
        add("current_company", "currentCompany", Type.TEXT, TEXT_OPS);
        add("country", "country", Type.TEXT, CHOICE_OPS);
        add("status", "status", Type.TEXT, CHOICE_OPS);
        add("skills", "skills", Type.SKILL, CHOICE_OPS);
        add("total_experience_months", "totalExperienceMonths", Type.NUMBER, NUMBER_OPS);
        add("notice_period_days", "noticePeriodDays", Type.NUMBER, NUMBER_OPS);
        add("current_ctc_amount", "currentCtcAmount", Type.NUMBER, NUMBER_OPS);
        add("current_ctc_currency", "currentCtcCurrency", Type.TEXT, CODE_OPS);
        add("current_ctc_duration", "currentCtcDuration", Type.TEXT, CODE_OPS);
        add("expected_ctc_amount", "expectedCtcAmount", Type.NUMBER, NUMBER_OPS);
        add("expected_ctc_currency", "expectedCtcCurrency", Type.TEXT, CODE_OPS);
        add("expected_ctc_duration", "expectedCtcDuration", Type.TEXT, CODE_OPS);
        add("created_time", "createdTime", Type.TIME, TIME_OPS);
        add("modified_time", "modifiedTime", Type.TIME, TIME_OPS);
    }

    private static void add(String apiName, String attribute, Type type, List<String> comparators) {
        FIELDS.put(apiName, new FilterField(apiName, attribute, type, comparators));
    }

    /** @return the field, or null if the name is not filterable */
    public static FilterField byApiName(String apiName) {
        return FIELDS.get(apiName);
    }
}
