package com.candidates.candidate;

import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

import com.candidates.common.api.PageResult;
import com.candidates.common.api.Paging;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Runs the list, filter and search queries.
 *
 * It is written by hand instead of using Spring Data's Page, because Page always runs a second
 * COUNT query. Here one query fetches per_page + 1 rows: the extra row only tells whether
 * another page exists.
 */
@Repository
public class CandidateQueryRepository {

    private final EntityManager entityManager;

    public CandidateQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** @param where the conditions to apply, or null for none */
    public PageResult<CandidateEntity> findPage(Specification<CandidateEntity> where, Paging paging) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<CandidateEntity> query = cb.createQuery(CandidateEntity.class);
        Root<CandidateEntity> root = query.from(CandidateEntity.class);

        Predicate predicate = where == null ? null : where.toPredicate(root, query, cb);
        if (predicate != null) {
            query.where(predicate);
        }
        // Most recently modified first; id breaks ties so the order is stable across pages.
        query.orderBy(cb.desc(root.get("modifiedTime")), cb.desc(root.get("id")));

        List<CandidateEntity> rows = entityManager.createQuery(query)
                .setFirstResult(paging.offset())
                .setMaxResults(paging.perPage() + 1)
                .getResultList();

        boolean moreRecords = rows.size() > paging.perPage();
        return new PageResult<>(moreRecords ? rows.subList(0, paging.perPage()) : rows, moreRecords);
    }
}
