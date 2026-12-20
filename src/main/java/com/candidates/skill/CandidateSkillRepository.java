package com.candidates.skill;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateSkillRepository extends JpaRepository<CandidateSkillEntity, Long> {

    @Query("select cs.skillId from CandidateSkillEntity cs where cs.candidateId = :candidateId")
    List<Long> findSkillIdsByCandidateId(@Param("candidateId") Long candidateId);

    /** One DELETE statement for all the given skills, not one per row. */
    @Modifying
    @Query("delete from CandidateSkillEntity cs where cs.candidateId = :candidateId and cs.skillId in :skillIds")
    int deleteByCandidateIdAndSkillIdIn(@Param("candidateId") Long candidateId,
                                        @Param("skillIds") Collection<Long> skillIds);
}
