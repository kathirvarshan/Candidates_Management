package com.candidates.candidate;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface CandidateRepository extends JpaRepository<CandidateEntity, Long> {

    Optional<CandidateEntity> findByUuid(String uuid);

    Optional<CandidateEntity> findByEmail(String email);

    /**
     * Loads the candidate with a row lock (SELECT ... FOR UPDATE), held until the transaction ends.
     * Every write to a candidate or to its entries starts here, so concurrent writes to the same
     * candidate run one after another.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CandidateEntity c where c.uuid = :uuid")
    Optional<CandidateEntity> findByUuidForUpdate(@Param("uuid") String uuid);
}
