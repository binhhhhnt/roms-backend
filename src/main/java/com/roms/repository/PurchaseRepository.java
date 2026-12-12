package com.roms.repository;

import com.roms.entity.Purchase;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    @Query("SELECT COALESCE(SUM(p.totalAmount), 0) FROM Purchase p WHERE " +
           "p.cancelledAt IS NULL AND p.purchaseDate BETWEEN :startDate AND :endDate")
    BigDecimal sumPurchasesBetweenDates(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT p.purchaseDate, COALESCE(SUM(p.totalAmount), 0) FROM Purchase p WHERE " +
           "p.cancelledAt IS NULL AND p.purchaseDate BETWEEN :startDate AND :endDate " +
           "GROUP BY p.purchaseDate ORDER BY p.purchaseDate ASC")
    List<Object[]> sumPurchasesGroupedByDate(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Purchase p WHERE p.id = :id")
    Optional<Purchase> findByIdWithPessimisticLock(@Param("id") Long id);

    @EntityGraph(attributePaths = {"createdBy", "cancelledBy"})
    Page<Purchase> findByPurchaseDateBetween(LocalDate fromDate, LocalDate toDate, Pageable pageable);

    @EntityGraph(attributePaths = {"createdBy", "cancelledBy"})
    Page<Purchase> findByPurchaseDateGreaterThanEqual(LocalDate fromDate, Pageable pageable);

    @EntityGraph(attributePaths = {"createdBy", "cancelledBy"})
    Page<Purchase> findByPurchaseDateLessThanEqual(LocalDate toDate, Pageable pageable);

    @EntityGraph(attributePaths = {"createdBy", "cancelledBy"})
    Page<Purchase> findAllByOrderByPurchaseDateDesc(Pageable pageable);
}
