package com.roms.repository;

import com.roms.entity.OrderItem;
import com.roms.enums.OrderItemStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
       boolean existsByMenuItemId(Long menuItemId);

       boolean existsByStationIdAndStatusIn(Long stationId, java.util.Collection<OrderItemStatus> statuses);

       @Query("SELECT COALESCE(SUM(oi.quantity), 0) FROM OrderItem oi " +
                     "WHERE oi.splitFromItem.id = :rootItemId " +
                     "AND oi.status <> com.roms.enums.OrderItemStatus.CANCELLED")
       int sumUncancelledSplitQuantity(@Param("rootItemId") Long rootItemId);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.order o " +
                     "LEFT JOIN FETCH o.serviceSession s " +
                     "LEFT JOIN FETCH s.table " +
                     "WHERE oi.menuItem.id = :menuItemId " +
                     "AND oi.status IN (com.roms.enums.OrderItemStatus.PENDING, com.roms.enums.OrderItemStatus.COOKING) "
                     +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findInFlightByMenuItemIdWithTable(@Param("menuItemId") Long menuItemId);

       @Query("SELECT oi.order.id FROM OrderItem oi WHERE oi.id = :itemId")
       Optional<Long> findOrderIdById(@Param("itemId") Long itemId);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.order o " +
                     "LEFT JOIN FETCH o.serviceSession s " +
                     "LEFT JOIN FETCH s.table " +
                     "JOIN FETCH oi.menuItem mi " +
                     "LEFT JOIN FETCH oi.station st " +
                     "LEFT JOIN FETCH oi.terminatedBy tb " +
                     "WHERE oi.cancelRequestStatus = 'PENDING' " +
                     "ORDER BY oi.terminatedAt ASC, oi.id ASC")
       List<OrderItem> findPendingCancelRequestsWithDetails();

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.order o " +
                     "LEFT JOIN FETCH o.serviceSession s " +
                     "LEFT JOIN FETCH s.table " +
                     "JOIN FETCH oi.menuItem mi " +
                     "LEFT JOIN FETCH oi.station st " +
                     "LEFT JOIN FETCH oi.terminatedBy tb " +
                     "WHERE oi.cancelRequestStatus = 'PENDING' " +
                     "AND st.id IN :stationIds " +
                     "ORDER BY oi.terminatedAt ASC, oi.id ASC")
       List<OrderItem> findPendingCancelRequestsByStationIdsWithDetails(@Param("stationIds") List<Long> stationIds);

       List<OrderItem> findByOrderId(Long orderId);

       List<OrderItem> findByStatus(OrderItemStatus status);

       @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.menuItem LEFT JOIN FETCH oi.station WHERE oi.order.id = :orderId ORDER BY oi.id ASC")
       List<OrderItem> findByOrderIdWithMenuItem(@Param("orderId") Long orderId);

       @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.menuItem LEFT JOIN FETCH oi.station WHERE oi.order.id IN :orderIds ORDER BY oi.id ASC")
       List<OrderItem> findByOrderIdInWithMenuItem(@Param("orderIds") java.util.Collection<Long> orderIds);

       @Query("SELECT oi FROM OrderItem oi LEFT JOIN FETCH oi.menuItem LEFT JOIN FETCH oi.station WHERE oi.id IN :ids ORDER BY oi.id ASC")
       List<OrderItem> findAllByIdWithMenuItem(@Param("ids") java.util.Collection<Long> ids);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem " +
                     "LEFT JOIN FETCH oi.station " +
                     "WHERE oi.order.id IN :orderIds " +
                     "AND oi.status <> com.roms.enums.OrderItemStatus.CANCELLED " +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findActiveByOrderIdInWithMenuItemAndStation(
                     @Param("orderIds") java.util.Collection<Long> orderIds);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem " +
                     "LEFT JOIN FETCH oi.station " +
                     "WHERE oi.order.id IN :orderIds " +
                     "AND oi.station.id IN :stationIds " +
                     "AND oi.status <> com.roms.enums.OrderItemStatus.CANCELLED " +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findActiveByOrderIdInAndStationIdInWithMenuItemAndStation(
                     @Param("orderIds") java.util.Collection<Long> orderIds,
                     @Param("stationIds") java.util.Collection<Long> stationIds);

       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem " +
                     "LEFT JOIN FETCH oi.station " +
                     "WHERE oi.order.id = :orderId " +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findByOrderIdForUpdateWithMenuItemAndStation(@Param("orderId") Long orderId);

       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem " +
                     "LEFT JOIN FETCH oi.station " +
                     "WHERE oi.order.id = :orderId AND oi.station.id IN :stationIds " +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findByOrderIdAndStationIdInForUpdateWithMenuItemAndStation(
                     @Param("orderId") Long orderId,
                     @Param("stationIds") java.util.Collection<Long> stationIds);

       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT oi FROM OrderItem oi WHERE oi.id = :id")
       Optional<OrderItem> findByIdForUpdate(@Param("id") Long id);

       @Lock(LockModeType.PESSIMISTIC_WRITE)
       @Query("SELECT oi FROM OrderItem oi JOIN FETCH oi.menuItem mi JOIN FETCH oi.order o WHERE oi.id IN :ids ORDER BY oi.id ASC")
       List<OrderItem> findAllByIdInForUpdate(@Param("ids") List<Long> ids);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem mi " +
                     "JOIN FETCH oi.order o " +
                     "WHERE o.serviceSession.id = :sessionId " +
                     "ORDER BY oi.id ASC")
       List<OrderItem> findAllBySessionIdWithMenuItem(@Param("sessionId") Long sessionId);

       @Query("SELECT oi FROM OrderItem oi " +
                     "JOIN FETCH oi.menuItem mi " +
                     "JOIN FETCH oi.order o " +
                     "LEFT JOIN FETCH oi.returnedBy rb " +
                     "WHERE o.serviceSession.id = :sessionId " +
                     "AND oi.status = com.roms.enums.OrderItemStatus.COMPLETED " +
                     "ORDER BY mi.isDirectSale DESC, oi.id ASC")
       List<OrderItem> findReturnableCompletedItemsBySessionId(@Param("sessionId") Long sessionId);

       @Query("SELECT COALESCE(SUM((oi.quantity - COALESCE(oi.returnedQuantity, 0)) * oi.unitPrice), 0) FROM OrderItem oi "
                     +
                     "WHERE oi.status = com.roms.enums.OrderItemStatus.COMPLETED AND oi.order.status = com.roms.enums.OrderStatus.COMPLETED "
                     +
                     "AND oi.order.createdAt BETWEEN :startDate AND :endDate")
       java.math.BigDecimal sumRevenueBetweenDates(
                     @Param("startDate") java.time.LocalDateTime startDate,
                     @Param("endDate") java.time.LocalDateTime endDate);

       @Query("SELECT CAST(oi.order.createdAt AS LocalDate), COALESCE(SUM((oi.quantity - COALESCE(oi.returnedQuantity, 0)) * oi.unitPrice), 0) FROM OrderItem oi "
                     +
                     "WHERE oi.status = com.roms.enums.OrderItemStatus.COMPLETED AND oi.order.status = com.roms.enums.OrderStatus.COMPLETED "
                     +
                     "AND oi.order.createdAt BETWEEN :startDate AND :endDate " +
                     "GROUP BY CAST(oi.order.createdAt AS LocalDate) ORDER BY CAST(oi.order.createdAt AS LocalDate) ASC")
       List<Object[]> sumRevenueGroupedByDate(
                     @Param("startDate") java.time.LocalDateTime startDate,
                     @Param("endDate") java.time.LocalDateTime endDate);

       @Query("SELECT oi.menuItem.id, oi.menuItem.name, SUM(oi.quantity - COALESCE(oi.returnedQuantity, 0)), SUM((oi.quantity - COALESCE(oi.returnedQuantity, 0)) * oi.unitPrice) "
                     +
                     "FROM OrderItem oi WHERE oi.status = com.roms.enums.OrderItemStatus.COMPLETED AND oi.order.status = com.roms.enums.OrderStatus.COMPLETED "
                     +
                     "AND oi.order.createdAt BETWEEN :startDate AND :endDate " +
                     "GROUP BY oi.menuItem.id, oi.menuItem.name ORDER BY SUM(oi.quantity - COALESCE(oi.returnedQuantity, 0)) DESC")
       List<Object[]> findTopSellingDishes(
                     @Param("startDate") java.time.LocalDateTime startDate,
                     @Param("endDate") java.time.LocalDateTime endDate,
                     org.springframework.data.domain.Pageable pageable);

       @Query(value = "SELECT oi.id, o.id, ss.id, ss.sessionCode, t.tableCode, mi.name, mi.isDirectSale, " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN 'CANCELLED' " +
                     "     WHEN mi.isDirectSale = true THEN 'RETURN_DIRECT' " +
                     "     ELSE 'RETURN_COOKED' END, " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN oi.quantity " +
                     "     ELSE oi.returnedQuantity END, " +
                     "oi.unitPrice, " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN oi.terminationReason " +
                     "     ELSE oi.returnReason END, " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN tb.fullName " +
                     "     ELSE rb.fullName END, " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) " +
                     "     ELSE COALESCE(oi.updatedAt, oi.createdAt) END " +
                     "FROM OrderItem oi " +
                     "JOIN oi.order o " +
                     "JOIN o.serviceSession ss " +
                     "JOIN ss.table t " +
                     "JOIN oi.menuItem mi " +
                     "LEFT JOIN oi.terminatedBy tb " +
                     "LEFT JOIN oi.returnedBy rb " +
                     "WHERE (" +
                     "  (:type = 'ALL' AND (oi.status = com.roms.enums.OrderItemStatus.CANCELLED OR COALESCE(oi.returnedQuantity, 0) > 0)) " +
                     "  OR (:type = 'CANCELLED' AND oi.status = com.roms.enums.OrderItemStatus.CANCELLED) " +
                     "  OR (:type = 'RETURN_COOKED' AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = false) " +
                     "  OR (:type = 'RETURN_DIRECT' AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = true)" +
                     ") " +
                     "AND (" +
                     "  (oi.status = com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate) " +
                     "  OR (oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND COALESCE(oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate)" +
                     ") " +
                     "AND (:keywordPattern IS NULL OR LOWER(mi.name) LIKE :keywordPattern) " +
                     "ORDER BY CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) " +
                     "              ELSE COALESCE(oi.updatedAt, oi.createdAt) END DESC, oi.id DESC",
              countQuery = "SELECT COUNT(oi.id) " +
                     "FROM OrderItem oi " +
                     "JOIN oi.menuItem mi " +
                     "WHERE (" +
                     "  (:type = 'ALL' AND (oi.status = com.roms.enums.OrderItemStatus.CANCELLED OR COALESCE(oi.returnedQuantity, 0) > 0)) " +
                     "  OR (:type = 'CANCELLED' AND oi.status = com.roms.enums.OrderItemStatus.CANCELLED) " +
                     "  OR (:type = 'RETURN_COOKED' AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = false) " +
                     "  OR (:type = 'RETURN_DIRECT' AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = true)" +
                     ") " +
                     "AND (" +
                     "  (oi.status = com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate) " +
                     "  OR (oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND COALESCE(oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate)" +
                     ") " +
                     "AND (:keywordPattern IS NULL OR LOWER(mi.name) LIKE :keywordPattern)")
       Page<Object[]> findCancelReturnAuditPage(
                     @Param("startDate") LocalDateTime startDate,
                     @Param("endDate") LocalDateTime endDate,
                     @Param("type") String type,
                     @Param("keywordPattern") String keywordPattern,
                     Pageable pageable);

       @Query("SELECT " +
                     "COALESCE(SUM(CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN oi.quantity * oi.unitPrice ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN oi.quantity ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = false THEN oi.returnedQuantity * oi.unitPrice ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = false THEN oi.returnedQuantity ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = true THEN oi.returnedQuantity * oi.unitPrice ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND mi.isDirectSale = true THEN oi.returnedQuantity ELSE 0 END), 0) " +
                     "FROM OrderItem oi JOIN oi.menuItem mi " +
                     "WHERE (oi.status = com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate) " +
                     "   OR (oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND COALESCE(oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate)")
       List<Object[]> summarizeCancelReturnAudit(
                     @Param("startDate") LocalDateTime startDate,
                     @Param("endDate") LocalDateTime endDate);

       @Query("SELECT " +
                     "CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN TRIM(oi.terminationReason) " +
                     "     ELSE TRIM(oi.returnReason) END, " +
                     "COUNT(oi.id) " +
                     "FROM OrderItem oi " +
                     "WHERE (" +
                     "  (oi.status = com.roms.enums.OrderItemStatus.CANCELLED AND oi.terminationReason IS NOT NULL AND TRIM(oi.terminationReason) <> '' AND COALESCE(oi.terminatedAt, oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate) " +
                     "  OR (oi.status <> com.roms.enums.OrderItemStatus.CANCELLED AND COALESCE(oi.returnedQuantity, 0) > 0 AND oi.returnReason IS NOT NULL AND TRIM(oi.returnReason) <> '' AND COALESCE(oi.updatedAt, oi.createdAt) BETWEEN :startDate AND :endDate)" +
                     ") " +
                     "GROUP BY CASE WHEN oi.status = com.roms.enums.OrderItemStatus.CANCELLED THEN TRIM(oi.terminationReason) ELSE TRIM(oi.returnReason) END " +
                     "ORDER BY COUNT(oi.id) DESC")
       List<Object[]> findTopCancelReturnReasons(
                     @Param("startDate") LocalDateTime startDate,
                     @Param("endDate") LocalDateTime endDate,
                     Pageable pageable);
}
