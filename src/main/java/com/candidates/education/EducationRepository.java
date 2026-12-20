package com.candidates.education;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EducationRepository extends JpaRepository<EducationEntity, Long> {

    /**
     * The ownership check: an entry is always looked up by its own id together with its candidate,
     * so it cannot be reached through another candidate's URL.
     */
    Optional<EducationEntity> findByUuidAndCandidateId(String uuid, Long candidateId);

    List<EducationEntity> findByCandidateIdOrderByStartDateDescIdDesc(Long candidateId);

    int countByCandidateId(Long candidateId);
}
