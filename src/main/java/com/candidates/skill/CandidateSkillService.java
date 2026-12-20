package com.candidates.skill;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.candidates.common.config.AppProperties;
import com.candidates.common.error.ApiException;

/**
 * Writes a candidate's skill links. Callers run inside a transaction that already holds
 * the candidate's row lock, so two requests for the same candidate cannot interleave here.
 */
@Service
public class CandidateSkillService {

    private final CandidateSkillRepository repository;
    private final SkillCache skillCache;
    private final AppProperties properties;

    public CandidateSkillService(CandidateSkillRepository repository, SkillCache skillCache,
                                 AppProperties properties) {
        this.repository = repository;
        this.skillCache = skillCache;
        this.properties = properties;
    }

    /** Checks the ids of a new candidate's skills and returns them without duplicates. */
    public List<Long> validateNew(List<Long> skillIds) {
        Set<Long> unique = new LinkedHashSet<>(skillIds);
        unique.forEach(this::requireSystemSkill);
        requireWithinLimit(unique.size());
        return new ArrayList<>(unique);
    }

    public void insertAll(Long candidateId, List<Long> skillIds) {
        repository.saveAll(skillIds.stream().map(id -> new CandidateSkillEntity(candidateId, id)).toList());
    }

    /**
     * Applies the requested additions and removals and returns the candidate's new skill ids.
     * Only rows that really change are written: adding a skill the candidate already has,
     * or removing one they do not have, does nothing. Ignoring repeats is also what keeps the
     * table free of duplicate rows, since it has no unique constraint on the pair.
     */
    public List<Long> applyChanges(Long candidateId, Set<Long> add, Set<Long> remove) {
        add.forEach(this::requireSystemSkill);
        remove.forEach(this::requireSystemSkill);
        for (Long id : add) {
            if (remove.contains(id)) {
                throw ApiException.invalidData("skills", "a skill id to add or to remove, not both: " + id);
            }
        }
        // The mapping table is the source of truth, so the current set is read from it.
        Set<Long> current = new LinkedHashSet<>(repository.findSkillIdsByCandidateId(candidateId));

        List<Long> toInsert = add.stream().filter(id -> !current.contains(id)).toList();
        List<Long> toDelete = remove.stream().filter(current::contains).toList();

        Set<Long> result = new LinkedHashSet<>(current);
        result.addAll(toInsert);
        toDelete.forEach(result::remove);
        requireWithinLimit(result.size());

        if (!toInsert.isEmpty()) {
            insertAll(candidateId, toInsert);
        }
        if (!toDelete.isEmpty()) {
            repository.deleteByCandidateIdAndSkillIdIn(candidateId, toDelete);
        }
        return new ArrayList<>(result);
    }

    private void requireSystemSkill(Long id) {
        if (!skillCache.exists(id)) {
            throw ApiException.invalidData("skills", "the id of a system skill (see GET /skills); unknown id " + id);
        }
    }

    private void requireWithinLimit(int count) {
        int max = properties.limits().maxSkillsPerCandidate();
        if (count > max) {
            throw ApiException.limitExceeded("skills for one candidate", max);
        }
    }
}
