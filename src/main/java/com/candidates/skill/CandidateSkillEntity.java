package com.candidates.skill;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row linking a candidate to a skill. This table is the source of truth for the skills filter.
 *
 * It is its own entity on purpose. A @ManyToMany mapping would make Hibernate delete and re-insert
 * all of a candidate's rows on every change; here the service writes only the rows that changed.
 */
@Entity
@Table(name = "candidate_skills")
public class CandidateSkillEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long candidateId;

    private Long skillId;

    protected CandidateSkillEntity() {
    }

    public CandidateSkillEntity(Long candidateId, Long skillId) {
        this.candidateId = candidateId;
        this.skillId = skillId;
    }

    public Long getId() {
        return id;
    }

    public Long getCandidateId() {
        return candidateId;
    }

    public Long getSkillId() {
        return skillId;
    }
}
