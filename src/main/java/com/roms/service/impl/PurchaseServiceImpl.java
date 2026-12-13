package com.roms.service.impl;

import com.roms.dto.request.CancelPurchaseRequest;
import com.roms.dto.request.CreatePurchaseRequest;
import com.roms.dto.request.PurchaseItemRequest;
import com.roms.dto.request.UpdatePurchaseItemRequest;
import com.roms.dto.response.PurchaseDetailResponse;
import com.roms.dto.response.PurchaseResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.Purchase;
import com.roms.entity.PurchaseItem;
import com.roms.entity.User;
import com.roms.enums.IngredientType;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.PurchaseMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PurchaseItemRepository;
import com.roms.repository.PurchaseRepository;
import com.roms.repository.UserRepository;
import com.roms.service.PurchaseService;
import com.roms.service.StockMovementService;
import com.roms.security.SecurityUtils;
import com.roms.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseServiceImpl implements PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final IngredientRepository ingredientRepository;
    private final UserRepository userRepository;
    private final StockMovementService stockMovementService;
    private final PurchaseMapper purchaseMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<PurchaseResponse> getPurchases(LocalDate fromDate, LocalDate toDate, Pageable pageable) {
        Page<Purchase> page;
        if (fromDate != null && toDate != null) {
            page = purchaseRepository.findByPurchaseDateBetween(fromDate, toDate, pageable);
        } else if (fromDate != null) {
            page = purchaseRepository.findByPurchaseDateGreaterThanEqual(fromDate, pageable);
        } else if (toDate != null) {
            page = purchaseRepository.findByPurchaseDateLessThanEqual(toDate, pageable);
        } else {
            page = purchaseRepository.findAllByOrderByPurchaseDateDesc(pageable);
        }
        return page.map(purchaseMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseDetailResponse getPurchaseById(Long id) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PURCHASE_NOT_FOUND", "Purchase not found with id: " + id));
        List<PurchaseItem> items = purchaseItemRepository.findByPurchaseIdOrderByIdAsc(id);
        return purchaseMapper.toDetailResponse(purchase, items);
    }

    @Override
    @Transactional
    public PurchaseDetailResponse createPurchase(CreatePurchaseRequest request, Long userId) {
        User user = null;
        if (userId != null) {
            user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found with id: " + userId));
        }

        UserRole currentRole = user != null
                ? user.getRole()
                : SecurityUtils.getCurrentUserRole().orElse(null);
        if (currentRole == UserRole.INVENTORY_STAFF) {
            LocalDate today = LocalDate.now();
            if (request.getPurchaseDate() == null || !request.getPurchaseDate().equals(today)) {
                throw new BusinessRuleException(
                        "PURCHASE_STAFF_DATE_MUST_BE_TODAY",
                        "Inventory staff can only create purchases for today");
            }
        }

        Purchase purchase = Purchase.builder()
                .purchaseDate(request.getPurchaseDate())
                .note(request.getNote())
                .totalAmount(BigDecimal.ZERO)
                .createdBy(user)
                .build();
        Purchase savedPurchase = purchaseRepository.save(purchase);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<PurchaseItem> savedItems = new ArrayList<>();
        String creatorInfo = (user != null)
                ? StockMovementService.formatActor(user.getUsername(), user.getFullName())
                : "Hệ thống";
        String purchaseMovementNote = StockMovementService.buildNote(
                "Phiếu nhập #" + savedPurchase.getId(),
                creatorInfo);

        List<PurchaseItemRequest> sortedItemRequests = request.getItems() != null
                ? request.getItems().stream()
                        .sorted(Comparator.comparing(PurchaseItemRequest::getIngredientId))
                        .toList()
                : Collections.emptyList();

        for (PurchaseItemRequest itemReq : sortedItemRequests) {
            Ingredient ingredient = ingredientRepository.findByIdWithPessimisticLock(itemReq.getIngredientId())
                    .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND", "Ingredient not found with id: " + itemReq.getIngredientId()));

            if (!Boolean.TRUE.equals(ingredient.getIsActive())) {
                throw new BusinessRuleException("INGREDIENT_INACTIVE",
                        "Nguyên liệu đã ngưng sử dụng, không thể nhập kho: " + ingredient.getName());
            }

            if (ingredient.getIngredientType() == IngredientType.PREPARATION) {
                throw new BusinessRuleException("PREPARATION_CANNOT_BE_PURCHASED",
                        "Bán thành phẩm không thể nhập mua trực tiếp, vui lòng dùng phiếu chế biến: " + ingredient.getName());
            }

            BigDecimal subtotal = itemReq.getSubtotal();
            totalAmount = totalAmount.add(subtotal);

            // Increase stock
            BigDecimal currentStock = ingredient.getCurrentStock() != null
                    ? ingredient.getCurrentStock()
                    : BigDecimal.ZERO;
            ingredient.setCurrentStock(currentStock.add(itemReq.getQuantity()));
            ingredientRepository.save(ingredient);

            PurchaseItem purchaseItem = PurchaseItem.builder()
                    .purchase(savedPurchase)
                    .ingredient(ingredient)
                    .quantity(itemReq.getQuantity())
                    .subtotal(subtotal)
                    .build();
            PurchaseItem savedItem = purchaseItemRepository.save(purchaseItem);
            savedItems.add(savedItem);

            // Record append-only stock movement
            stockMovementService.recordPurchase(
                    ingredient,
                    itemReq.getQuantity(),
                    savedItem,
                    purchaseMovementNote
            );
        }

        savedPurchase.setTotalAmount(totalAmount);
        purchaseRepository.save(savedPurchase);

        log.info("Created purchase id={} with {} items, totalAmount={}",
                savedPurchase.getId(), savedItems.size(), totalAmount);
        return purchaseMapper.toDetailResponse(savedPurchase, savedItems);
    }

    @Override
    @Transactional
    public PurchaseDetailResponse correctPurchaseItem(Long purchaseId, Long itemId, UpdatePurchaseItemRequest request) {
        Purchase purchase = purchaseRepository.findByIdWithPessimisticLock(purchaseId)
                .orElseThrow(() -> new ResourceNotFoundException("PURCHASE_NOT_FOUND", "Purchase not found with id: " + purchaseId));

        if (purchase.getCancelledAt() != null) {
            throw new BusinessRuleException("PURCHASE_ALREADY_CANCELLED",
                    "Phiếu nhập đã bị hủy, không thể điều chỉnh.");
        }

        PurchaseItem item = purchaseItemRepository.findByIdAndPurchaseId(itemId, purchaseId)
                .orElseThrow(() -> new ResourceNotFoundException("PURCHASE_ITEM_NOT_FOUND", "Purchase item not found with id: " + itemId + " in purchase: " + purchaseId));

        Ingredient ingredient = ingredientRepository.findByIdWithPessimisticLock(item.getIngredient().getId())
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND", "Ingredient not found with id: " + item.getIngredient().getId()));

        BigDecimal oldQuantity = item.getQuantity();
        BigDecimal oldSubtotal = item.getSubtotal();
        BigDecimal newQuantity = request.getQuantity();
        BigDecimal newSubtotal = request.getSubtotal();
        BigDecimal deltaQuantity = newQuantity.subtract(oldQuantity);

        // Adjust stock balance
        BigDecimal currentStock = ingredient.getCurrentStock() != null
                ? ingredient.getCurrentStock()
                : BigDecimal.ZERO;
        BigDecimal newStock = currentStock.add(deltaQuantity);

        if (newStock.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("INSUFFICIENT_STOCK",
                    "Cannot decrease purchase quantity. Current stock (" + currentStock + ") is insufficient to deduct " + deltaQuantity.abs());
        }

        ingredient.setCurrentStock(newStock);
        ingredientRepository.save(ingredient);

        // Update purchase item
        BigDecimal deltaSubtotal = newSubtotal.subtract(oldSubtotal);

        item.setQuantity(newQuantity);
        item.setSubtotal(newSubtotal);
        String trimmedReason = request.getReason() != null ? request.getReason().trim() : "";
        if (!trimmedReason.isEmpty()) {
            item.setAdjustmentReason(trimmedReason);
        }
        purchaseItemRepository.save(item);

        // Update purchase total amount
        purchase.setTotalAmount(purchase.getTotalAmount().add(deltaSubtotal));
        purchaseRepository.save(purchase);

        // Record compensating movement if quantity changed
        if (deltaQuantity.compareTo(BigDecimal.ZERO) != 0) {
            UserPrincipal currentUser = SecurityUtils.getCurrentUserPrincipal().orElse(null);
            String actorInfo = (currentUser != null)
                    ? StockMovementService.formatActor(currentUser.getUsername(), currentUser.getFullName())
                    : "Hệ thống";
            String reasonText = (request.getReason() != null && !request.getReason().trim().isEmpty())
                    ? " (" + request.getReason().trim() + ")"
                    : "";
            String note = StockMovementService.buildNote(
                    "Điều chỉnh Phiếu nhập #" + purchaseId + reasonText,
                    actorInfo);

            stockMovementService.recordPurchase(ingredient, deltaQuantity, item, note);
        }

        List<PurchaseItem> items = purchaseItemRepository.findByPurchaseIdOrderByIdAsc(purchaseId);
        log.info("Corrected purchase item id={} in purchase id={}, deltaQty={}, deltaSubtotal={}",
                itemId, purchaseId, deltaQuantity, deltaSubtotal);
        return purchaseMapper.toDetailResponse(purchase, items);
    }

    @Override
    @Transactional
    public PurchaseDetailResponse cancelPurchase(Long id, CancelPurchaseRequest request, Long userId) {
        Purchase purchase = purchaseRepository.findByIdWithPessimisticLock(id)
                .orElseThrow(() -> new ResourceNotFoundException("PURCHASE_NOT_FOUND", "Purchase not found with id: " + id));

        if (purchase.getCancelledAt() != null) {
            throw new BusinessRuleException("PURCHASE_ALREADY_CANCELLED",
                    "Phiếu nhập này đã bị hủy trước đó.");
        }

        User actor = null;
        if (userId != null) {
            actor = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found with id: " + userId));
        }

        String trimmedReason = request.getCancelReason().trim();
        String actorInfo = (actor != null)
                ? StockMovementService.formatActor(actor.getUsername(), actor.getFullName())
                : "Hệ thống";
        String movementNote = StockMovementService.buildNote(
                "Hủy Phiếu nhập #" + id,
                actorInfo);

        List<PurchaseItem> items = purchaseItemRepository.findByPurchaseIdOrderByIdAsc(id);
        List<PurchaseItem> sortedItems = items.stream()
                .sorted(Comparator.comparing(item -> item.getIngredient().getId()))
                .toList();

        for (PurchaseItem item : sortedItems) {
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            Ingredient ingredient = ingredientRepository.findByIdWithPessimisticLock(item.getIngredient().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                            "Ingredient not found with id: " + item.getIngredient().getId()));

            BigDecimal currentStock = ingredient.getCurrentStock() != null
                    ? ingredient.getCurrentStock()
                    : BigDecimal.ZERO;
            BigDecimal newStock = currentStock.subtract(item.getQuantity());

            if (newStock.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessRuleException("INSUFFICIENT_STOCK",
                        "Không thể hủy phiếu nhập vì tồn kho hiện tại của " + ingredient.getName()
                                + " (" + currentStock + ") không đủ để hoàn lại " + item.getQuantity() + ".");
            }

            ingredient.setCurrentStock(newStock);
            ingredientRepository.save(ingredient);

            stockMovementService.recordPurchase(ingredient, item.getQuantity().negate(), item, movementNote);
        }

        purchase.setCancelledAt(LocalDateTime.now());
        purchase.setCancelledBy(actor);
        purchase.setCancelReason(trimmedReason);
        purchaseRepository.save(purchase);

        log.info("Cancelled purchase id={} by userId={}, reason={}", id, userId, trimmedReason);
        return purchaseMapper.toDetailResponse(purchase, items);
    }
}
