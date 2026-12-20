package com.candidates.workexperience;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkExperienceRepository extends JpaRepository<WorkExperienceEntity, Long> {

    /**
     * The ownership check: an entry is always looked up by its own id together with its candidate,
     * so it cannot be reached through another candidate's URL.
     */
    Optional<WorkExperienceEntity> findByUuidAndCandidateId(String uuid, Long candidateId);

    List<WorkExperienceEntity> findByCandidateIdOrderByStartDateDescIdDesc(Long candidateId);

    int countByCandidateId(Long candidateId);
}
