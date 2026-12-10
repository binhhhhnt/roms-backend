package com.roms.repository;

import com.roms.entity.ProductionBatch;
import com.roms.enums.ProductionBatchStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductionBatchRepository extends JpaRepository<ProductionBatch, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM ProductionBatch b WHERE b.id = :id")
    Optional<ProductionBatch> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT b FROM ProductionBatch b
            JOIN FETCH b.preparation
            LEFT JOIN FETCH b.createdBy
            LEFT JOIN FETCH b.completedBy
            WHERE b.id = :id
            """)
    Optional<ProductionBatch> findByIdWithDetails(@Param("id") Long id);

    @Query(
        value = """
                SELECT b FROM ProductionBatch b
                JOIN FETCH b.preparation
                LEFT JOIN FETCH b.createdBy
                LEFT JOIN FETCH b.completedBy
                WHERE (:status IS NULL OR b.status = :status)
                  AND (:preparationId IS NULL OR b.preparation.id = :preparationId)
                """,
        countQuery = """
                SELECT COUNT(b) FROM ProductionBatch b
                WHERE (:status IS NULL OR b.status = :status)
                  AND (:preparationId IS NULL OR b.preparation.id = :preparationId)
                """
    )
    Page<ProductionBatch> searchBatches(
            @Param("status") ProductionBatchStatus status,
            @Param("preparationId") Long preparationId,
            Pageable pageable
    );
}
