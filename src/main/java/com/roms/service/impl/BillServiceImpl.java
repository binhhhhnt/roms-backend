package com.roms.service.impl;

import com.roms.dto.event.SessionStatusChangedEvent;
import com.roms.dto.request.CheckoutBillRequest;
import com.roms.dto.request.PaymentItemDto;
import com.roms.dto.response.*;
import com.roms.entity.*;
import com.roms.enums.DiscountType;
import com.roms.enums.OrderItemStatus;
import com.roms.enums.OrderStatus;
import com.roms.enums.QrOrderRequestStatus;
import com.roms.enums.ServiceSessionStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.UnauthorizedException;
import com.roms.repository.*;
import com.roms.security.SecurityUtils;
import com.roms.security.UserPrincipal;
import com.roms.service.BillCodeGenerator;
import com.roms.service.BillService;
import com.roms.service.RestaurantSettingService;
import com.roms.websocket.StompDestinations;
import com.roms.websocket.StompEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillServiceImpl implements BillService {

        private final BillRepository billRepository;
        private final BillItemRepository billItemRepository;
        private final RestaurantTableRepository tableRepository;
        private final ServiceSessionRepository sessionRepository;
        private final OrderRepository orderRepository;
        private final OrderItemRepository orderItemRepository;
        private final QrOrderRequestRepository qrOrderRequestRepository;
        private final PromotionRepository promotionRepository;
        private final UserRepository userRepository;
        private final RestaurantSettingService restaurantSettingService;
        private final StompEventPublisher stompEventPublisher;
        private final BillCodeGenerator billCodeGenerator;

        @Override
        @Transactional(readOnly = true)
        public BillPreviewResponse getBillPreview(Long sessionId) {
                ServiceSession session = sessionRepository.findByIdWithDetails(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));

                if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException("Service session is not ACTIVE", "SESSION_NOT_ACTIVE");
                }

                if (qrOrderRequestRepository.existsByServiceSessionIdAndStatus(
                                sessionId, QrOrderRequestStatus.PENDING_CONFIRMATION)) {
                        throw new BusinessRuleException(
                                        "Table still has QR order requests pending confirmation. Please confirm or cancel before checkout.",
                                        "PENDING_QR_ORDERS_EXIST");
                }

                List<OrderItem> allItems = orderItemRepository.findAllBySessionIdWithMenuItem(sessionId);

                // Precondition check: all non-cancelled order items must be COMPLETED
                boolean hasUnfinished = allItems.stream()
                                .anyMatch(i -> i.getStatus() == OrderItemStatus.PENDING
                                                || i.getStatus() == OrderItemStatus.COOKING
                                                || i.getStatus() == OrderItemStatus.READY);
                if (hasUnfinished) {
                        throw new BusinessRuleException(
                                        "Table still has items pending preparation or serving. Please complete or cancel them before checkout.",
                                        "SESSION_HAS_UNFINISHED_ITEMS");
                }

                // Filter effective completed items minus already-billed quantities
                Map<Long, Integer> billedQtyMap = getBilledQtyMap(sessionId);
                List<BillPreviewItemDto> previewItems = allItems.stream()
                                .filter(i -> i.getStatus() == OrderItemStatus.COMPLETED)
                                .map(i -> {
                                        int returnedQty = i.getReturnedQuantity() != null ? i.getReturnedQuantity() : 0;
                                        int effectiveQty = (i.getQuantity() != null ? i.getQuantity() : 0)
                                                        - returnedQty;
                                        int alreadyBilled = billedQtyMap.getOrDefault(i.getId(), 0);
                                        int remainingQty = effectiveQty - alreadyBilled;
                                        if (remainingQty <= 0)
                                                return null;

                                        BigDecimal unitPrice = i.getUnitPrice() != null ? i.getUnitPrice()
                                                        : BigDecimal.ZERO;
                                        BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(remainingQty));

                                        return BillPreviewItemDto.builder()
                                                        .orderItemId(i.getId())
                                                        .menuItemId(i.getMenuItem() != null ? i.getMenuItem().getId()
                                                                        : null)
                                                        .itemName(i.getMenuItem() != null ? i.getMenuItem().getName()
                                                                        : "Món")
                                                        .quantity(remainingQty)
                                                        .unitPrice(unitPrice)
                                                        .taxRate(i.getTaxRate() != null ? i.getTaxRate()
                                                                        : BigDecimal.ZERO)
                                                        .isVatInclusive(Boolean.TRUE.equals(i.getIsVatInclusive()))
                                                        .subtotal(subtotal)
                                                        .build();
                                })
                                .filter(Objects::nonNull)
                                .toList();

                BigDecimal subtotal = previewItems.stream()
                                .map(BillPreviewItemDto::getSubtotal)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                boolean menuPriceIncludesVat = restaurantSettingService.isMenuPriceIncludesVat();
                List<TaxBreakdownDto> taxBreakdowns = new ArrayList<>();
                BigDecimal totalTax = BigDecimal.ZERO;

                if (!menuPriceIncludesVat) {
                        Map<BigDecimal, BigDecimal> taxGroup = previewItems.stream()
                                        .collect(Collectors.groupingBy(
                                                        BillPreviewItemDto::getTaxRate,
                                                        Collectors.reducing(BigDecimal.ZERO,
                                                                        BillPreviewItemDto::getSubtotal,
                                                                        BigDecimal::add)));
                        taxBreakdowns = buildTaxBreakdowns(taxGroup);
                        totalTax = taxBreakdowns.stream()
                                        .map(TaxBreakdownDto::getTaxAmount)
                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                }

                BigDecimal amountBeforeDiscount = subtotal.add(totalTax);

                // Fetch valid promotions
                List<Promotion> validPromos = promotionRepository.findValidPromotions(LocalDate.now());
                List<PromotionDto> availablePromos = validPromos.stream()
                                .map(p -> {
                                        long usedCount = promotionRepository.countUsedBills(p.getId());
                                        if (p.getMaxUses() != null && usedCount >= p.getMaxUses()) {
                                                return null;
                                        }
                                        return PromotionDto.builder()
                                                        .id(p.getId())
                                                        .name(p.getName())
                                                        .code(p.getCode())
                                                        .discountType(p.getDiscountType())
                                                        .discountValue(p.getDiscountValue())
                                                        .maxUses(p.getMaxUses())
                                                        .usedCount(usedCount)
                                                        .startDate(p.getStartDate())
                                                        .endDate(p.getEndDate())
                                                        .build();
                                })
                                .filter(Objects::nonNull)
                                .toList();

                List<BillResponse> paidBills = billRepository.findAllByServiceSessionIdOrderByIdAsc(sessionId)
                                .stream()
                                .map(this::mapToBillResponse)
                                .toList();

                return BillPreviewResponse.builder()
                                .sessionId(session.getId())
                                .sessionCode(session.getSessionCode())
                                .tableCode(resolveCombinedTableCode(session))
                                .openedAt(session.getOpenedAt())
                                .items(previewItems)
                                .subtotal(subtotal)
                                .menuPriceIncludesVat(menuPriceIncludesVat)
                                .taxBreakdowns(taxBreakdowns)
                                .totalTax(totalTax)
                                .amountBeforeDiscount(amountBeforeDiscount)
                                .availablePromotions(availablePromos)
                                .paidBills(paidBills)
                                .build();
        }

        @Override
        @Transactional
        public BillResponse checkout(Long sessionId, CheckoutBillRequest request) {
                UserPrincipal principal = SecurityUtils.getCurrentUserPrincipal()
                                .orElseThrow(() -> new UnauthorizedException("User not authenticated"));

                User createdByUser = userRepository.findById(principal.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "USER_NOT_FOUND",
                                                "User not found with id: " + principal.getId()));

                // Pessimistic write lock on service session to prevent double-checkout race
                // conditions
                ServiceSession session = sessionRepository.findByIdForUpdate(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));

                if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException("Service session is not ACTIVE", "SESSION_NOT_ACTIVE");
                }

                if (qrOrderRequestRepository.existsByServiceSessionIdAndStatus(
                                sessionId, QrOrderRequestStatus.PENDING_CONFIRMATION)) {
                        throw new BusinessRuleException(
                                        "Pending QR order requests exist for this table",
                                        "PENDING_QR_ORDERS_EXIST");
                }

                List<OrderItem> allItems = orderItemRepository.findAllBySessionIdWithMenuItem(sessionId);

                // Precondition check: all non-cancelled order items must be COMPLETED
                boolean hasUnfinished = allItems.stream()
                                .anyMatch(i -> i.getStatus() == OrderItemStatus.PENDING
                                                || i.getStatus() == OrderItemStatus.COOKING
                                                || i.getStatus() == OrderItemStatus.READY);
                if (hasUnfinished) {
                        throw new BusinessRuleException(
                                        "Session still has unfinished order items (PENDING/COOKING/READY)",
                                        "SESSION_HAS_UNFINISHED_ITEMS");
                }

                Map<Long, Integer> billedQtyMap = getBilledQtyMap(sessionId);
                Map<Long, Integer> remainingByItemId = new LinkedHashMap<>();
                Map<Long, OrderItem> orderItemById = new LinkedHashMap<>();
                for (OrderItem oi : allItems) {
                        if (oi.getStatus() == OrderItemStatus.COMPLETED) {
                                int returnedQty = oi.getReturnedQuantity() != null ? oi.getReturnedQuantity() : 0;
                                int effectiveQty = (oi.getQuantity() != null ? oi.getQuantity() : 0) - returnedQty;
                                int remaining = effectiveQty - billedQtyMap.getOrDefault(oi.getId(), 0);
                                if (remaining > 0) {
                                        remainingByItemId.put(oi.getId(), remaining);
                                        orderItemById.put(oi.getId(), oi);
                                }
                        }
                }

                if (remainingByItemId.isEmpty()) {
                        throw new BusinessRuleException("No billable items found in this session", "EMPTY_BILL");
                }

                Map<Long, Integer> qtyToBillByItemId = new LinkedHashMap<>();
                if (request.getItems() == null || request.getItems().isEmpty()) {
                        qtyToBillByItemId.putAll(remainingByItemId);
                } else {
                        for (CheckoutBillRequest.SplitBillItemDto splitItem : request.getItems()) {
                                if (qtyToBillByItemId.containsKey(splitItem.getOrderItemId())) {
                                        throw new BusinessRuleException(
                                                        "Duplicate orderItemId in split bill: "
                                                                        + splitItem.getOrderItemId(),
                                                        "DUPLICATE_SPLIT_ITEM");
                                }
                                Integer available = remainingByItemId.get(splitItem.getOrderItemId());
                                if (available == null || splitItem.getQuantity() > available) {
                                        throw new BusinessRuleException(
                                                        "Số lượng tách không hợp lệ cho món #"
                                                                        + splitItem.getOrderItemId(),
                                                        "INVALID_SPLIT_QUANTITY");
                                }
                                qtyToBillByItemId.put(splitItem.getOrderItemId(), splitItem.getQuantity());
                        }
                }

                // Calculate totals for items in this bill
                BigDecimal subtotal = BigDecimal.ZERO;
                for (Map.Entry<Long, Integer> entry : qtyToBillByItemId.entrySet()) {
                        OrderItem oi = orderItemById.get(entry.getKey());
                        BigDecimal itemSubtotal = oi.getUnitPrice().multiply(BigDecimal.valueOf(entry.getValue()));
                        subtotal = subtotal.add(itemSubtotal);
                }

                boolean menuPriceIncludesVat = restaurantSettingService.isMenuPriceIncludesVat();
                BigDecimal totalTax = BigDecimal.ZERO;

                if (!menuPriceIncludesVat) {
                        Map<BigDecimal, BigDecimal> taxGroup = new HashMap<>();
                        for (Map.Entry<Long, Integer> entry : qtyToBillByItemId.entrySet()) {
                                OrderItem oi = orderItemById.get(entry.getKey());
                                BigDecimal rate = oi.getTaxRate() != null ? oi.getTaxRate() : BigDecimal.ZERO;
                                BigDecimal lineAmt = oi.getUnitPrice().multiply(BigDecimal.valueOf(entry.getValue()));
                                taxGroup.merge(rate, lineAmt, BigDecimal::add);
                        }

                        for (Map.Entry<BigDecimal, BigDecimal> entry : taxGroup.entrySet()) {
                                BigDecimal rate = entry.getKey();
                                BigDecimal taxableAmt = entry.getValue();
                                BigDecimal taxAmt = taxableAmt.multiply(rate)
                                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                                totalTax = totalTax.add(taxAmt);
                        }
                }

                BigDecimal amountBeforeDiscount = subtotal.add(totalTax);

                // Process Promotion
                Promotion appliedPromo = null;
                BigDecimal discountAmount = BigDecimal.ZERO;

                if (request.getPromotionCode() != null && !request.getPromotionCode().trim().isEmpty()) {
                        String code = request.getPromotionCode().trim().toUpperCase();
                        appliedPromo = promotionRepository.findByCodeAndIsDeletedFalse(code)
                                        .orElseThrow(() -> new BusinessRuleException(
                                                        "Promotion code not found: " + code,
                                                        "INVALID_PROMOTION_CODE"));

                        if (!Boolean.TRUE.equals(appliedPromo.getIsActive())) {
                                throw new BusinessRuleException("Promotion code is inactive",
                                                "PROMOTION_INACTIVE");
                        }

                        LocalDate today = LocalDate.now();
                        if (appliedPromo.getStartDate() != null && today.isBefore(appliedPromo.getStartDate())) {
                                throw new BusinessRuleException("Promotion code has not started yet",
                                                "PROMOTION_NOT_STARTED");
                        }
                        if (appliedPromo.getEndDate() != null && today.isAfter(appliedPromo.getEndDate())) {
                                throw new BusinessRuleException("Promotion code has expired", "PROMOTION_EXPIRED");
                        }

                        if (appliedPromo.getMaxUses() != null) {
                                // Acquire pessimistic write lock to serialize concurrent checkouts using
                                // limited promotions
                                appliedPromo = promotionRepository.findByIdForUpdate(appliedPromo.getId())
                                                .orElseThrow(() -> new BusinessRuleException(
                                                                "Promotion code not found",
                                                                "INVALID_PROMOTION_CODE"));
                                long usedCount = promotionRepository.countUsedBills(appliedPromo.getId());
                                if (usedCount >= appliedPromo.getMaxUses()) {
                                        throw new BusinessRuleException("Promotion code has reached maximum uses",
                                                        "PROMOTION_MAX_USES_REACHED");
                                }
                        }

                        if (appliedPromo.getDiscountType() == DiscountType.PERCENT) {
                                discountAmount = amountBeforeDiscount.multiply(appliedPromo.getDiscountValue())
                                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                                if (discountAmount.compareTo(amountBeforeDiscount) > 0) {
                                        discountAmount = amountBeforeDiscount;
                                 }
                        } else if (appliedPromo.getDiscountType() == DiscountType.FIXED_AMOUNT) {
                                discountAmount = appliedPromo.getDiscountValue().min(amountBeforeDiscount);
                        }
                }

                BigDecimal totalAmount = amountBeforeDiscount.subtract(discountAmount);

                // Validate Payments
                if (request.getPayments() == null || request.getPayments().isEmpty()) {
                        throw new BusinessRuleException("Payment method is required",
                                        "PAYMENT_REQUIRED");
                }

                BigDecimal totalPaid = request.getPayments().stream()
                                .map(PaymentItemDto::getAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (totalPaid.compareTo(totalAmount) != 0) {
                        throw new BusinessRuleException(
                                        "Tổng số tiền thanh toán (" + totalPaid
                                                        + ") không khớp với số tiền cần thanh toán (" + totalAmount
                                                        + ")",
                                        "PAYMENT_AMOUNT_MISMATCH");
                }

                // Generate atomic unique bill_code: B-YYYYMMDD-XXXX
                String billCode = billCodeGenerator.nextBillCode();

                // Build Bill
                String combinedTableCode = resolveCombinedTableCode(session);
                Bill bill = Bill.builder()
                                .billCode(billCode)
                                .serviceSession(session)
                                .tableCode(combinedTableCode)
                                .amountBeforeDiscount(amountBeforeDiscount)
                                .promotion(appliedPromo)
                                .discountAmount(discountAmount)
                                .totalAmount(totalAmount)
                                .createdBy(createdByUser)
                                .build();

                // Build BillItems
                Set<BillItem> billItems = new LinkedHashSet<>();
                for (Map.Entry<Long, Integer> entry : qtyToBillByItemId.entrySet()) {
                        OrderItem oi = orderItemById.get(entry.getKey());
                        billItems.add(BillItem.builder()
                                        .bill(bill)
                                        .orderItem(oi)
                                        .itemName(oi.getMenuItem().getName())
                                        .quantity(entry.getValue())
                                        .unitPrice(oi.getUnitPrice())
                                        .taxRate(oi.getTaxRate() != null ? oi.getTaxRate() : BigDecimal.ZERO)
                                        .isVatInclusive(Boolean.TRUE.equals(oi.getIsVatInclusive()))
                                        .build());
                }
                bill.setItems(billItems);

                // Build Payments
                Set<Payment> paymentEntities = new LinkedHashSet<>();
                for (PaymentItemDto pDto : request.getPayments()) {
                        paymentEntities.add(Payment.builder()
                                        .bill(bill)
                                        .paymentMethod(pDto.getPaymentMethod())
                                        .amount(pDto.getAmount())
                                        .build());
                }
                bill.setPayments(paymentEntities);

                Bill savedBill = billRepository.save(bill);

                // Check whether all billable items in the session have now been billed
                boolean allItemsBilled = true;
                for (Map.Entry<Long, Integer> entry : remainingByItemId.entrySet()) {
                        int billedNow = qtyToBillByItemId.getOrDefault(entry.getKey(), 0);
                        if (entry.getValue() - billedNow > 0) {
                                allItemsBilled = false;
                                break;
                        }
                }

                if (allItemsBilled) {
                        session.setStatus(ServiceSessionStatus.CLOSED);
                        session.setClosedAt(LocalDateTime.now());
                        session.setClosedBy(createdByUser);
                        sessionRepository.save(session);

                        List<Order> orders = orderRepository.findByServiceSessionId(sessionId);
                        for (Order order : orders) {
                                if (order.getStatus() != OrderStatus.CANCELLED
                                                && order.getStatus() != OrderStatus.COMPLETED) {
                                        order.setStatus(OrderStatus.COMPLETED);
                                        orderRepository.save(order);
                                }
                        }

                        // Release all merged secondary tables back to EMPTY
                        List<RestaurantTable> mergedTables = tableRepository
                                        .findByMergedIntoSessionIdForUpdateOrderByIdAsc(session.getId());
                        if (!mergedTables.isEmpty()) {
                                for (RestaurantTable mergedTable : mergedTables) {
                                        mergedTable.setMergedIntoSession(null);
                                }
                                tableRepository.saveAll(mergedTables);
                        }

                        stompEventPublisher.publishAfterCommit(
                                        StompDestinations.tables(),
                                        SessionStatusChangedEvent.builder()
                                                        .sessionId(session.getId())
                                                        .tableId(session.getTable().getId())
                                                        .tableName(session.getTable().getTableCode())
                                                        .status(ServiceSessionStatus.CLOSED)
                                                        .occurredAt(session.getClosedAt())
                                                        .build());

                        for (RestaurantTable mergedTable : mergedTables) {
                                stompEventPublisher.publishAfterCommit(
                                                StompDestinations.tables(),
                                                SessionStatusChangedEvent.builder()
                                                                .sessionId(session.getId())
                                                                .tableId(mergedTable.getId())
                                                                .tableName(mergedTable.getTableCode())
                                                                .status(ServiceSessionStatus.CLOSED)
                                                                .occurredAt(session.getClosedAt())
                                                                .build());
                        }

                        stompEventPublisher.publishAfterCommit(
                                        StompDestinations.sessionOrders(session.getId()),
                                        SessionStatusChangedEvent.builder()
                                                        .sessionId(session.getId())
                                                        .tableId(session.getTable().getId())
                                                        .tableName(session.getTable().getTableCode())
                                                        .status(ServiceSessionStatus.CLOSED)
                                                        .occurredAt(session.getClosedAt())
                                                        .build());
                }

                log.info("Bill created successfully: id={}, code={}, totalAmount={}, session={}, sessionClosed={}",
                                savedBill.getId(), savedBill.getBillCode(), savedBill.getTotalAmount(),
                                sessionId, allItemsBilled);

                BillResponse response = mapToBillResponse(savedBill);
                response.setSessionClosed(allItemsBilled);

                stompEventPublisher.publishAfterCommit(
                                StompDestinations.bills(),
                                response);

                return response;
        }

        @Override
        @Transactional(readOnly = true)
        public BillResponse getBillById(Long id) {
                Bill bill = billRepository.findByIdWithDetails(id)
                                .orElseThrow(() -> new ResourceNotFoundException("BILL_NOT_FOUND", "Bill not found with id: " + id));
                return mapToBillResponse(bill);
        }

        @Override
        @Transactional(readOnly = true)
        public BillResponse getBillBySessionId(Long sessionId) {
                List<Bill> bills = billRepository.findAllByServiceSessionIdOrderByIdAsc(sessionId);
                if (bills.isEmpty()) {
                        throw new ResourceNotFoundException(
                                        "BILL_NOT_FOUND",
                                        "Bill not found for session id: " + sessionId);
                }
                return mapToBillResponse(bills.get(bills.size() - 1));
        }

        private Map<Long, Integer> getBilledQtyMap(Long sessionId) {
                List<Object[]> rows = billItemRepository.sumBilledQuantitiesBySessionId(sessionId);
                Map<Long, Integer> map = new HashMap<>(rows.size());
                for (Object[] row : rows) {
                        Long orderItemId = ((Number) row[0]).longValue();
                        int sumQty = ((Number) row[1]).intValue();
                        map.put(orderItemId, sumQty);
                }
                return map;
        }

        private String resolveCombinedTableCode(ServiceSession session) {
                String primary = session.getTable() != null ? session.getTable().getTableCode() : "";
                List<RestaurantTable> secondaries = tableRepository
                                .findByMergedIntoSessionIdOrderByTableCodeAsc(session.getId());
                if (secondaries.isEmpty()) {
                        return primary;
                }
                List<String> codes = new ArrayList<>(1 + secondaries.size());
                if (!primary.isEmpty()) {
                        codes.add(primary);
                }
                for (RestaurantTable sec : secondaries) {
                        codes.add(sec.getTableCode());
                }
                return String.join(", ", codes);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<BillResponse> getBills(Pageable pageable) {
                return getBills(null, null, null, pageable);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<BillResponse> getBills(String search, Pageable pageable) {
                return getBills(search, null, null, pageable);
        }

        @Override
        @Transactional(readOnly = true)
        public Page<BillResponse> getBills(String search, java.time.LocalDate fromDate, java.time.LocalDate toDate,
                        Pageable pageable) {
                if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                        throw new com.roms.exception.ValidationException(
                                        "INVALID_DATE_RANGE",
                                        "Ngày kết thúc không được trước ngày bắt đầu",
                                        null);
                }
                String normalizedSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
                java.time.LocalDateTime fromDateTime = fromDate != null
                                ? fromDate.atStartOfDay()
                                : java.time.LocalDateTime.of(1970, 1, 1, 0, 0);
                java.time.LocalDateTime toDateTime = toDate != null
                                ? toDate.plusDays(1).atStartOfDay()
                                : java.time.LocalDateTime.of(2999, 12, 31, 0, 0);

                Page<Bill> page = (normalizedSearch != null)
                                ? billRepository.findAllFiltered(normalizedSearch, fromDateTime, toDateTime, pageable)
                                : billRepository.findAllWithDateRange(fromDateTime, toDateTime, pageable);
                return page.map(this::mapToBillResponse);
        }

        private BillResponse mapToBillResponse(Bill bill) {
                List<BillItemResponse> itemResponses = bill.getItems() != null
                                ? bill.getItems().stream()
                                                .map(i -> {
                                                        BigDecimal subtotal = i.getUnitPrice() != null
                                                                        && i.getQuantity() != null
                                                                                        ? i.getUnitPrice().multiply(
                                                                                                        BigDecimal.valueOf(
                                                                                                                        i.getQuantity()))
                                                                                        : BigDecimal.ZERO;
                                                        return BillItemResponse.builder()
                                                                        .id(i.getId())
                                                                        .orderItemId(i.getOrderItem() != null
                                                                                        ? i.getOrderItem().getId()
                                                                                        : null)
                                                                        .itemName(i.getItemName())
                                                                        .quantity(i.getQuantity())
                                                                        .unitPrice(i.getUnitPrice())
                                                                        .taxRate(i.getTaxRate())
                                                                        .isVatInclusive(i.getIsVatInclusive())
                                                                        .subtotal(subtotal)
                                                                        .build();
                                                })
                                                .toList()
                                : Collections.emptyList();

                List<PaymentResponse> paymentResponses = bill.getPayments() != null
                                ? bill.getPayments().stream()
                                                .map(p -> PaymentResponse.builder()
                                                                .id(p.getId())
                                                                .paymentMethod(p.getPaymentMethod())
                                                                .amount(p.getAmount())
                                                                .build())
                                                .toList()
                                : Collections.emptyList();

                Long promotionId = bill.getPromotion() != null ? bill.getPromotion().getId() : null;
                String promotionCode = bill.getPromotion() != null ? bill.getPromotion().getCode() : null;
                String promotionName = bill.getPromotion() != null ? bill.getPromotion().getName() : null;

                Long createdById = bill.getCreatedBy() != null ? bill.getCreatedBy().getId() : null;
                String createdByName = bill.getCreatedBy() != null ? bill.getCreatedBy().getFullName() : null;

                Long sessionId = bill.getServiceSession() != null ? bill.getServiceSession().getId() : null;
                String sessionCode = bill.getServiceSession() != null ? bill.getServiceSession().getSessionCode() : null;
                LocalDateTime openedAt = bill.getServiceSession() != null ? bill.getServiceSession().getOpenedAt()
                                : null;
                LocalDateTime closedAt = bill.getServiceSession() != null ? bill.getServiceSession().getClosedAt()
                                : null;

                Map<BigDecimal, BigDecimal> nonInclusiveTaxGroup = itemResponses.stream()
                                .filter(i -> Boolean.FALSE.equals(i.getIsVatInclusive()) && i.getTaxRate() != null)
                                .collect(Collectors.groupingBy(
                                                BillItemResponse::getTaxRate,
                                                Collectors.reducing(BigDecimal.ZERO,
                                                                BillItemResponse::getSubtotal,
                                                                BigDecimal::add)));
                List<TaxBreakdownDto> taxBreakdowns = buildTaxBreakdowns(nonInclusiveTaxGroup);
                BigDecimal totalTax = taxBreakdowns.stream()
                                .map(TaxBreakdownDto::getTaxAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);

                return BillResponse.builder()
                                .id(bill.getId())
                                .billCode(bill.getBillCode())
                                .sessionId(sessionId)
                                .sessionCode(sessionCode)
                                .tableCode(bill.getTableCode())
                                .amountBeforeDiscount(bill.getAmountBeforeDiscount())
                                .promotionId(promotionId)
                                .promotionCode(promotionCode)
                                .promotionName(promotionName)
                                .discountAmount(bill.getDiscountAmount())
                                .taxBreakdowns(taxBreakdowns)
                                .totalTax(totalTax)
                                .totalAmount(bill.getTotalAmount())
                                .items(itemResponses)
                                .payments(paymentResponses)
                                .createdById(createdById)
                                .createdByName(createdByName)
                                .createdAt(bill.getCreatedAt())
                                .openedAt(openedAt)
                                .closedAt(closedAt)
                                .build();
        }

        private List<TaxBreakdownDto> buildTaxBreakdowns(Map<BigDecimal, BigDecimal> taxGroup) {
                if (taxGroup == null || taxGroup.isEmpty()) {
                        return Collections.emptyList();
                }
                List<BigDecimal> sortedRates = new ArrayList<>(taxGroup.keySet());
                Collections.sort(sortedRates);
                List<TaxBreakdownDto> result = new ArrayList<>();
                for (BigDecimal rate : sortedRates) {
                        BigDecimal taxableAmt = taxGroup.get(rate);
                        BigDecimal taxAmt = taxableAmt.multiply(rate)
                                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                        result.add(TaxBreakdownDto.builder()
                                        .rate(rate)
                                        .taxableAmount(taxableAmt)
                                        .taxAmount(taxAmt)
                                        .build());
                }
                return result;
        }
}
