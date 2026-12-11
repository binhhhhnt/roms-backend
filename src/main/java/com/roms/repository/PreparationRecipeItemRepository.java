package com.roms.repository;

import com.roms.entity.PreparationRecipeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PreparationRecipeItemRepository extends JpaRepository<PreparationRecipeItem, Long> {

    @Query("SELECT p FROM PreparationRecipeItem p JOIN FETCH p.inputIngredient WHERE p.preparation.id = :preparationId ORDER BY p.id ASC")
    List<PreparationRecipeItem> findByPreparationIdWithInputIngredient(@Param("preparationId") Long preparationId);

    @Query("SELECT p.inputIngredient.id, p.quantityRequired FROM PreparationRecipeItem p WHERE p.preparation.id = :preparationId ORDER BY p.inputIngredient.id ASC")
    List<Object[]> findInputQuantitiesByPreparationId(@Param("preparationId") Long preparationId);

    @Query("SELECT p FROM PreparationRecipeItem p JOIN FETCH p.inputIngredient WHERE p.preparation.id IN :preparationIds ORDER BY p.id ASC")
    List<PreparationRecipeItem> findByPreparationIdInWithInputIngredient(@Param("preparationIds") Collection<Long> preparationIds);

    @Query("SELECT p.preparation.id, p.inputIngredient.id FROM PreparationRecipeItem p WHERE p.inputIngredient.ingredientType = com.roms.enums.IngredientType.PREPARATION")
    List<Object[]> findAllPreparationEdges();

    boolean existsByInputIngredientId(Long inputIngredientId);

    @Modifying
    @Query("DELETE FROM PreparationRecipeItem p WHERE p.preparation.id = :preparationId")
    void deleteByPreparationId(@Param("preparationId") Long preparationId);
}
