package com.roms.repository;

import com.roms.entity.ProductionBatchInput;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProductionBatchInputRepository extends JpaRepository<ProductionBatchInput, Long> {

    @Query("SELECT i FROM ProductionBatchInput i JOIN FETCH i.ingredient WHERE i.batch.id = :batchId ORDER BY i.id ASC")
    List<ProductionBatchInput> findByBatchIdWithIngredient(@Param("batchId") Long batchId);

    @Query("SELECT i FROM ProductionBatchInput i JOIN FETCH i.ingredient WHERE i.batch.id IN :batchIds ORDER BY i.id ASC")
    List<ProductionBatchInput> findByBatchIdInWithIngredient(@Param("batchIds") Collection<Long> batchIds);

    @Query("SELECT i.ingredient.id, i.actualQuantity FROM ProductionBatchInput i WHERE i.batch.id = :batchId ORDER BY i.ingredient.id ASC")
    List<Object[]> findIngredientQuantitiesByBatchId(@Param("batchId") Long batchId);
}
