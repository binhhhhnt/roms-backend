package com.roms.repository;

import com.roms.entity.BillItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BillItemRepository extends JpaRepository<BillItem, Long> {
    List<BillItem> findByBillId(Long billId);

    @Query("SELECT bi.orderItem.id, COALESCE(SUM(bi.quantity), 0) " +
           "FROM BillItem bi WHERE bi.bill.serviceSession.id = :sessionId " +
           "GROUP BY bi.orderItem.id")
    List<Object[]> sumBilledQuantitiesBySessionId(@Param("sessionId") Long sessionId);
}

