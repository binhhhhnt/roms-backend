package com.roms.repository;

import com.roms.entity.KitchenStation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KitchenStationRepository extends JpaRepository<KitchenStation, Long> {

    List<KitchenStation> findByIsActiveTrueOrderByCreatedAtDescIdDesc();

    List<KitchenStation> findAllByOrderByCreatedAtDescIdDesc();

    Optional<KitchenStation> findByIsDefaultTrue();

    Optional<KitchenStation> findByIdAndIsActiveTrue(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM KitchenStation s WHERE s.id = :id")
    Optional<KitchenStation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM KitchenStation s WHERE s.isDefault = true")
    Optional<KitchenStation> findDefaultForUpdate();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE menu_items SET station_id = NULL WHERE station_id = :stationId", nativeQuery = true)
    int clearStationFromMenuItems(@Param("stationId") Long stationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE menu_items SET station_id = :stationId WHERE id IN (:menuItemIds) AND is_deleted = FALSE", nativeQuery = true)
    int assignStationToMenuItems(@Param("stationId") Long stationId,
                                 @Param("menuItemIds") java.util.Collection<Long> menuItemIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE menu_items SET station_id = NULL WHERE station_id = :stationId AND id NOT IN (:menuItemIds)", nativeQuery = true)
    int clearStationFromMenuItemsExcept(@Param("stationId") Long stationId,
                                        @Param("menuItemIds") java.util.Collection<Long> menuItemIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE menu_items SET station_id = NULL WHERE id IN (:menuItemIds) AND is_deleted = FALSE", nativeQuery = true)
    int clearStationFromMenuItemsIn(@Param("menuItemIds") java.util.Collection<Long> menuItemIds);
}
