package com.roms.repository;

import com.roms.entity.Order;
import com.roms.entity.ServiceSession;
import com.roms.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
        List<Order> findByServiceSessionId(Long serviceSessionId);

        List<Order> findByStatus(OrderStatus status);

        List<Order> findByServiceSessionIdAndStatus(Long serviceSessionId, OrderStatus status);

        @Modifying(clearAutomatically = true, flushAutomatically = true)
        @Query("UPDATE Order o SET o.serviceSession = :targetSession WHERE o.serviceSession.id IN :sourceSessionIds")
        int reassignSessionForOrders(@Param("sourceSessionIds") Collection<Long> sourceSessionIds,
                        @Param("targetSession") ServiceSession targetSession);

        @Query("SELECT o FROM Order o WHERE (:sessionId IS NULL OR o.serviceSession.id = :sessionId) AND (:status IS NULL OR o.status = :status) ORDER BY o.createdAt DESC")
        List<Order> findOrdersFiltered(@Param("sessionId") Long sessionId, @Param("status") OrderStatus status);

        @Query(value = "SELECT o FROM Order o " +
                        "LEFT JOIN FETCH o.serviceSession s " +
                        "LEFT JOIN FETCH s.table " +
                        "WHERE o.status IN :statuses " +
                        "AND (:orderId IS NULL OR o.id = :orderId) " +
                        "AND o.createdAt >= :fromDateTime " +
                        "AND o.createdAt < :toDateTime", countQuery = "SELECT COUNT(o) FROM Order o " +
                                        "WHERE o.status IN :statuses " +
                                        "AND (:orderId IS NULL OR o.id = :orderId) " +
                                        "AND o.createdAt >= :fromDateTime " +
                                        "AND o.createdAt < :toDateTime")
        Page<Order> findOrdersPaged(
                        @Param("statuses") Collection<OrderStatus> statuses,
                        @Param("orderId") Long orderId,
                        @Param("fromDateTime") LocalDateTime fromDateTime,
                        @Param("toDateTime") LocalDateTime toDateTime,
                        Pageable pageable);

        @Query("SELECT o FROM Order o " +
                        "LEFT JOIN FETCH o.serviceSession s " +
                        "LEFT JOIN FETCH s.table " +
                        "WHERE ((:status IS NULL AND o.status NOT IN (com.roms.enums.OrderStatus.COMPLETED, com.roms.enums.OrderStatus.CANCELLED)) "
                        +
                        "OR o.status = :status) " +
                        "ORDER BY o.createdAt ASC")
        List<Order> findKitchenOrdersFifo(@Param("status") OrderStatus status);

        @Query("SELECT o FROM Order o " +
                        "LEFT JOIN FETCH o.serviceSession s " +
                        "LEFT JOIN FETCH s.table " +
                        "WHERE ((:status IS NULL AND o.status NOT IN (com.roms.enums.OrderStatus.COMPLETED, com.roms.enums.OrderStatus.CANCELLED)) "
                        +
                        "OR o.status = :status) " +
                        "AND EXISTS (SELECT 1 FROM OrderItem oi WHERE oi.order = o " +
                        "AND oi.station.id IN :stationIds " +
                        "AND oi.status <> com.roms.enums.OrderItemStatus.CANCELLED) " +
                        "ORDER BY o.createdAt ASC")
        List<Order> findKitchenOrdersFifoByStationIds(@Param("status") OrderStatus status,
                        @Param("stationIds") List<Long> stationIds);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT o FROM Order o WHERE o.id = :id")
        Optional<Order> findByIdForUpdate(@Param("id") Long id);

        @Query("SELECT o FROM Order o LEFT JOIN FETCH o.serviceSession s LEFT JOIN FETCH s.table WHERE o.id = :id")
        Optional<Order> findByIdWithSessionAndTable(@Param("id") Long id);

        @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status AND " +
                        "o.createdAt BETWEEN :startDate AND :endDate")
        long countByStatusAndCreatedAtBetween(
                        @Param("status") OrderStatus status,
                        @Param("startDate") java.time.LocalDateTime startDate,
                        @Param("endDate") java.time.LocalDateTime endDate);

        boolean existsByServiceSessionIdAndStatusIn(Long serviceSessionId, Collection<OrderStatus> statuses);

        boolean existsByServiceSessionIdAndStatusNot(Long serviceSessionId, OrderStatus status);
}
