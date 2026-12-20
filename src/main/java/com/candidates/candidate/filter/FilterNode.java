package com.candidates.candidate.filter;

import java.util.List;

/** A parsed and validated filter: one condition, or a group of conditions and nested groups. */
public sealed interface FilterNode permits FilterNode.Condition, FilterNode.Group {

    /**
     * One test on one field. The values are already converted to the field's type:
     * String for text, Long for numbers, epoch millis for times and skill ids for skills.
     * Every comparator has one value, except "in" (one or more) and "between" (exactly two).
     */
    record Condition(FilterField field, String comparator, List<Object> values) implements FilterNode {
    }

    /** Two or more nodes joined by "and" or by "or". */
    record Group(List<FilterNode> children, boolean and) implements FilterNode {
    }
}
