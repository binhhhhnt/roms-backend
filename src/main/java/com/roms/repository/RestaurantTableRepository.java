package com.roms.repository;

import com.roms.entity.RestaurantTable;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RestaurantTableRepository extends JpaRepository<RestaurantTable, Long> {

    @EntityGraph(attributePaths = {"area"})
    Optional<RestaurantTable> findByTableCode(String tableCode);

    @EntityGraph(attributePaths = {"area", "mergedIntoSession"})
    Optional<RestaurantTable> findByQrToken(String qrToken);

    @EntityGraph(attributePaths = {"area", "mergedIntoSession", "mergedIntoSession.table"})
    Optional<RestaurantTable> findWithAreaById(Long id);

    @EntityGraph(attributePaths = {"area"})
    List<RestaurantTable> findByIdInOrderByIdAsc(Collection<Long> ids);

    List<RestaurantTable> findByMergedIntoSessionIdOrderByTableCodeAsc(Long sessionId);

    List<RestaurantTable> findByMergedIntoSessionIdInOrderByTableCodeAsc(Collection<Long> sessionIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RestaurantTable t LEFT JOIN FETCH t.area LEFT JOIN FETCH t.mergedIntoSession WHERE t.id IN :ids ORDER BY t.id ASC")
    List<RestaurantTable> findByIdInForUpdateOrderByIdAsc(@Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RestaurantTable t WHERE t.mergedIntoSession.id = :sessionId ORDER BY t.id ASC")
    List<RestaurantTable> findByMergedIntoSessionIdForUpdateOrderByIdAsc(@Param("sessionId") Long sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RestaurantTable t JOIN FETCH t.area WHERE t.area.id = :areaId ORDER BY t.id ASC")
    List<RestaurantTable> findAllByAreaIdForUpdateOrderByIdAsc(@Param("areaId") Long areaId);

    boolean existsByTableCode(String tableCode);

    long countByAreaIdAndIsActiveTrue(Long areaId);

    @Query("SELECT t.area.id, COUNT(t) FROM RestaurantTable t WHERE t.isActive = true GROUP BY t.area.id")
    List<Object[]> countActiveTablesGroupByArea();

    @Query(value = "SELECT t FROM RestaurantTable t JOIN FETCH t.area a " +
           "LEFT JOIN FETCH t.mergedIntoSession ms LEFT JOIN FETCH ms.table WHERE " +
           "(:isActive IS NULL OR t.isActive = :isActive) AND " +
           "(:areaId IS NULL OR a.id = :areaId) AND " +
           "(:search IS NULL OR LOWER(t.tableCode) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
           "   OR LOWER(a.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))",
           countQuery = "SELECT COUNT(t) FROM RestaurantTable t JOIN t.area a WHERE " +
           "(:isActive IS NULL OR t.isActive = :isActive) AND " +
           "(:areaId IS NULL OR a.id = :areaId) AND " +
           "(:search IS NULL OR LOWER(t.tableCode) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
           "   OR LOWER(a.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<RestaurantTable> findWithFilters(
            @Param("isActive") Boolean isActive,
            @Param("areaId") Long areaId,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("SELECT DISTINCT a.name FROM RestaurantTable t JOIN t.area a WHERE a.isActive = true ORDER BY a.name")
    List<String> findDistinctAreas();
}
