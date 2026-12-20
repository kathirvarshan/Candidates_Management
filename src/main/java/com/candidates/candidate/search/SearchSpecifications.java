package com.candidates.candidate.search;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.candidates.candidate.CandidateEntity;
import com.candidates.candidate.filter.CandidateSpecifications;
import com.candidates.skill.SkillCache;

import jakarta.persistence.criteria.Predicate;

/**
 * Builds the WHERE clause for free-text search.
 *
 * The search word is split into terms. Every term must be found, in any of the searched columns
 * or in the name of one of the candidate's skills. Matching uses LIKE '%term%' with no index
 * (see DD-25), so it reads every candidate that passes the filter.
 */
public final class SearchSpecifications {

    private static final List<String> SEARCHED_ATTRIBUTES = List.of(
            "firstName", "lastName", "email", "mobileNo", "currentTitle", "currentCompany", "summary");

    private SearchSpecifications() {
    }

    public static Specification<CandidateEntity> forTerms(List<String> terms, SkillCache skillCache) {
        return (root, query, cb) -> {
            List<Predicate> allTerms = new ArrayList<>();
            for (String term : terms) {
                String pattern = "%" + CandidateSpecifications.escapeLike(term) + "%";
                List<Predicate> anyField = new ArrayList<>();
                for (String attribute : SEARCHED_ATTRIBUTES) {
                    anyField.add(cb.like(root.get(attribute), pattern, CandidateSpecifications.LIKE_ESCAPE));
                }
                // Skill names are not on the candidate row. Find the matching skills in the cache,
                // then look for candidates who have any of them.
                List<Long> skillIds = skillCache.idsWithNameContaining(term);
                if (!skillIds.isEmpty()) {
                    anyField.add(CandidateSpecifications.hasAnySkill(skillIds, root, query, cb));
                }
                allTerms.add(cb.or(anyField.toArray(Predicate[]::new)));
            }
            return cb.and(allTerms.toArray(Predicate[]::new));
        };
    }
}
