package com.candidates.candidate.filter;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.candidates.candidate.CandidateEntity;
import com.candidates.candidate.filter.FilterNode.Condition;
import com.candidates.candidate.filter.FilterNode.Group;
import com.candidates.skill.CandidateSkillEntity;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/**
 * Builds the WHERE clause of a candidate query from a validated filter.
 *
 * Every value is passed to the criteria API as a value, never concatenated into query text,
 * so it reaches the database as a bound parameter.
 */
public final class CandidateSpecifications {

    /** The escape character for LIKE patterns. */
    public static final char LIKE_ESCAPE = '!';

    private CandidateSpecifications() {
    }

    /** @return the filter as a specification, or null when there is no filter */
    public static Specification<CandidateEntity> fromFilter(FilterNode filter) {
        if (filter == null) {
            return null;
        }
        return (root, query, cb) -> toPredicate(filter, root, query, cb);
    }

    private static Predicate toPredicate(FilterNode node, Root<CandidateEntity> root, CriteriaQuery<?> query,
                                         CriteriaBuilder cb) {
        if (node instanceof Group group) {
            Predicate[] parts = group.children().stream()
                    .map(child -> toPredicate(child, root, query, cb))
                    .toArray(Predicate[]::new);
            return group.and() ? cb.and(parts) : cb.or(parts);
        }
        return condition((Condition) node, root, query, cb);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate condition(Condition condition, Root<CandidateEntity> root, CriteriaQuery<?> query,
                                       CriteriaBuilder cb) {
        if (condition.field().type() == FilterField.Type.SKILL) {
            return skills(condition, root, query, cb);
        }
        Expression path = root.get(condition.field().attribute());
        Class<?> columnType = path.getJavaType();
        List<Object> values = condition.values().stream().map(v -> coerce(v, columnType)).toList();
        Comparable first = (Comparable) values.get(0);

        switch (condition.comparator()) {
            case FilterField.EQUAL:
                return cb.equal(path, first);
            case FilterField.NOT_EQUAL:
                // A candidate with no value in the field also counts as "not equal".
                return cb.or(cb.isNull(path), cb.notEqual(path, first));
            case FilterField.IN:
                return path.in(values);
            case FilterField.STARTS_WITH:
                return cb.like(path, escapeLike((String) first) + "%", LIKE_ESCAPE);
            case FilterField.GREATER_THAN:
                return cb.greaterThan(path, first);
            case FilterField.GREATER_EQUAL:
                return cb.greaterThanOrEqualTo(path, first);
            case FilterField.LESS_THAN:
                return cb.lessThan(path, first);
            case FilterField.LESS_EQUAL:
                return cb.lessThanOrEqualTo(path, first);
            case FilterField.BETWEEN:
                return cb.between(path, first, (Comparable) values.get(1));
            default:
                throw new IllegalStateException("Unhandled comparator " + condition.comparator());
        }
    }

    /**
     * A skills condition is a subquery on candidate_skills, which is served by its
     * (skill_id, candidate_id) index: c.id IN (SELECT candidate_id FROM candidate_skills WHERE skill_id ...).
     * A subquery is used instead of a join so a candidate with several matching skills is not repeated.
     */
    private static Predicate skills(Condition condition, Root<CandidateEntity> root, CriteriaQuery<?> query,
                                    CriteriaBuilder cb) {
        Predicate hasAny = hasAnySkill(condition.values(), root, query, cb);
        return condition.comparator().equals(FilterField.NOT_EQUAL) ? cb.not(hasAny) : hasAny;
    }

    public static Predicate hasAnySkill(Collection<?> skillIds, Root<CandidateEntity> root, CriteriaQuery<?> query,
                                        CriteriaBuilder cb) {
        Subquery<Long> candidateIds = query.subquery(Long.class);
        Root<CandidateSkillEntity> link = candidateIds.from(CandidateSkillEntity.class);
        candidateIds.select(link.get("candidateId")).where(link.get("skillId").in(skillIds));
        return root.get("id").in(candidateIds);
    }

    /** Filter numbers are parsed as Long; an Integer column needs an Integer value. */
    private static Object coerce(Object value, Class<?> columnType) {
        if (value instanceof Long number && columnType == Integer.class) {
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, number));
        }
        return value;
    }

    /** Makes %, _ and the escape character match themselves in a LIKE pattern. */
    public static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
