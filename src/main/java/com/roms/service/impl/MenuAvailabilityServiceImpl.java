package com.roms.service.impl;

import com.roms.dto.request.UpdateMenuStatusRequest;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.dto.response.MenuItemStatusResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.MenuItem;
import com.roms.entity.OrderItem;
import com.roms.entity.RecipeItem;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.security.SecurityUtils;
import com.roms.service.MenuAvailabilityService;
import com.roms.websocket.StompDestinations;
import com.roms.websocket.StompEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MenuAvailabilityServiceImpl implements MenuAvailabilityService {

    private final MenuItemRepository menuItemRepository;
    private final RecipeItemRepository recipeItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final com.roms.service.MenuContextCacheService menuContextCacheService;
    private final StompEventPublisher stompEventPublisher;

    public MenuAvailabilityServiceImpl(MenuItemRepository menuItemRepository,
                                       RecipeItemRepository recipeItemRepository,
                                       com.roms.service.MenuContextCacheService menuContextCacheService,
                                       StompEventPublisher stompEventPublisher) {
        this(menuItemRepository, recipeItemRepository, null, menuContextCacheService, stompEventPublisher);
    }

    @Autowired
    public MenuAvailabilityServiceImpl(MenuItemRepository menuItemRepository,
                                       RecipeItemRepository recipeItemRepository,
                                       OrderItemRepository orderItemRepository,
                                       com.roms.service.MenuContextCacheService menuContextCacheService,
                                       StompEventPublisher stompEventPublisher) {
        this.menuItemRepository = menuItemRepository;
        this.recipeItemRepository = recipeItemRepository;
        this.orderItemRepository = orderItemRepository;
        this.menuContextCacheService = menuContextCacheService;
        this.stompEventPublisher = stompEventPublisher;
    }

    @Override
    @Transactional
    public MenuItemStatusResponse updateMenuStatus(Long id, UpdateMenuStatusRequest request) {
        UserRole currentRole = SecurityUtils.getCurrentUserRole()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));

        if (currentRole != UserRole.OWNER && currentRole != UserRole.KITCHEN_STAFF) {
            throw new ForbiddenException("Only OWNER or KITCHEN_STAFF can update menu item status");
        }

        if (request.getStatus() == MenuItemStatus.DISCONTINUED && currentRole != UserRole.OWNER) {
            throw new ForbiddenException("Only OWNER can mark a menu item as DISCONTINUED");
        }

        MenuItem menuItem = menuItemRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_ITEM_NOT_FOUND", "Menu item not found with id: " + id));

        if (currentRole == UserRole.KITCHEN_STAFF && menuItem.getStatus() == MenuItemStatus.DISCONTINUED) {
            throw new ForbiddenException("Only OWNER can change a DISCONTINUED menu item");
        }

        if (request.getStatus() == MenuItemStatus.AVAILABLE) {
            List<RecipeItem> recipes = recipeItemRepository.findByMenuItemIdWithIngredient(id);
            if (recipes.isEmpty()) {
                throw new BusinessRuleException("NO_RECIPE", "Cannot resume menu item without a BOM recipe");
            }
            List<Map<String, Object>> inactiveIngredients = new ArrayList<>();
            List<Map<String, Object>> insufficientIngredients = new ArrayList<>();
            String firstInactiveName = null;
            String firstInsufficientName = null;
            BigDecimal firstInsufficientStock = BigDecimal.ZERO;

            for (RecipeItem recipe : recipes) {
                Ingredient ingredient = recipe.getIngredient();
                String ingName = ingredient != null ? ingredient.getName() : "unknown";
                boolean isActive = ingredient != null && Boolean.TRUE.equals(ingredient.getIsActive());
                if (!isActive) {
                    if (firstInactiveName == null) {
                        firstInactiveName = ingName;
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    if (ingredient != null && ingredient.getId() != null) {
                        item.put("id", ingredient.getId());
                    }
                    item.put("name", ingName);
                    inactiveIngredients.add(item);
                    continue;
                }
                BigDecimal stock = ingredient.getCurrentStock() != null
                        ? ingredient.getCurrentStock() : BigDecimal.ZERO;
                if (stock.compareTo(recipe.getQuantityRequired()) < 0) {
                    if (firstInsufficientName == null) {
                        firstInsufficientName = ingName;
                        firstInsufficientStock = stock;
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    if (ingredient.getId() != null) {
                        item.put("id", ingredient.getId());
                    }
                    item.put("name", ingName);
                    item.put("available", stock);
                    item.put("required", recipe.getQuantityRequired());
                    insufficientIngredients.add(item);
                }
            }

            if (!inactiveIngredients.isEmpty()) {
                throw new BusinessRuleException(
                        "INGREDIENT_INACTIVE",
                        "Ingredient [" + firstInactiveName + "] is deactivated",
                        Map.of("inactiveIngredients", inactiveIngredients));
            }
            if (!insufficientIngredients.isEmpty()) {
                throw new BusinessRuleException(
                        "INSUFFICIENT_STOCK",
                        "Insufficient stock for ingredient [" + firstInsufficientName + "] (available: " + firstInsufficientStock + ")",
                        Map.of("insufficientIngredients", insufficientIngredients));
            }
        }

        menuItem.setStatus(request.getStatus());
        MenuItem saved = menuItemRepository.save(menuItem);

        // Invalidate Gemini menu context cache in Redis strictly after commit
        menuContextCacheService.invalidateMenuContext();

        int inFlightQuantity = 0;
        List<String> affectedTables = Collections.emptyList();
        if (saved.getStatus() == MenuItemStatus.TEMPORARILY_UNAVAILABLE && orderItemRepository != null) {
            List<OrderItem> inFlightItems = orderItemRepository.findInFlightByMenuItemIdWithTable(saved.getId());
            if (inFlightItems != null && !inFlightItems.isEmpty()) {
                Map<String, Integer> qtyByTable = new LinkedHashMap<>();
                for (OrderItem oi : inFlightItems) {
                    int qty = (oi.getQuantity() != null && oi.getQuantity() > 0) ? oi.getQuantity() : 1;
                    inFlightQuantity += qty;
                    String tableLabel = (oi.getOrder() != null
                            && oi.getOrder().getServiceSession() != null
                            && oi.getOrder().getServiceSession().getTable() != null
                            && oi.getOrder().getServiceSession().getTable().getTableCode() != null)
                            ? "Bàn " + oi.getOrder().getServiceSession().getTable().getTableCode()
                            : (oi.getOrder() != null ? "Đơn #" + oi.getOrder().getId() : "Bàn");
                    qtyByTable.merge(tableLabel, qty, Integer::sum);
                }
                affectedTables = qtyByTable.entrySet().stream()
                        .map(e -> e.getKey() + " (" + e.getValue() + "x)")
                        .toList();
            }
        }

        Map<String, Object> menuEventPayload = new HashMap<>();
        menuEventPayload.put("type", "MENU_STATUS_CHANGED");
        menuEventPayload.put("menuItemId", saved.getId());
        menuEventPayload.put("menuItemName", saved.getName());
        menuEventPayload.put("status", saved.getStatus().name());
        menuEventPayload.put("updatedByRole", currentRole.name());
        menuEventPayload.put("occurredAt", LocalDateTime.now().toString());
        menuEventPayload.put("inFlightQuantity", inFlightQuantity);
        menuEventPayload.put("affectedTables", affectedTables);
        stompEventPublisher.publishAfterCommit(StompDestinations.TOPIC_MENU, menuEventPayload);

        return MenuItemStatusResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .status(saved.getStatus())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public MenuItemSellabilityResponse checkSellability(Long id, Integer quantity) {
        int reqQty = (quantity == null || quantity < 1) ? 1 : quantity;

        MenuItem menuItem = menuItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_ITEM_NOT_FOUND", "Menu item not found with id: " + id));

        List<RecipeItem> recipes = recipeItemRepository.findByMenuItemIdWithIngredient(id);
        return computeSellability(menuItem, recipes, reqQty);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, MenuItemSellabilityResponse> checkSellabilityBatch(Collection<MenuItem> items, int quantity) {
        int reqQty = quantity < 1 ? 1 : quantity;
        return checkSellabilityBatchInternal(items, id -> reqQty);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, MenuItemSellabilityResponse> checkSellabilityBatch(
            Collection<MenuItem> items, Map<Long, Integer> quantitiesByMenuItemId) {
        return checkSellabilityBatchInternal(items, id -> {
            Integer q = quantitiesByMenuItemId != null ? quantitiesByMenuItemId.get(id) : null;
            return (q == null || q < 1) ? 1 : q;
        });
    }

    private Map<Long, MenuItemSellabilityResponse> checkSellabilityBatchInternal(
            Collection<MenuItem> items, ToIntFunction<Long> qtyResolver) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> menuItemIds = items.stream()
                .map(MenuItem::getId)
                .distinct()
                .toList();

        Map<Long, List<RecipeItem>> recipesByMenuId = recipeItemRepository
                .findByMenuItemIdInWithIngredient(menuItemIds)
                .stream()
                .collect(Collectors.groupingBy(r -> r.getMenuItem().getId()));

        Map<Long, MenuItemSellabilityResponse> result = new LinkedHashMap<>();
        for (MenuItem item : items) {
            int reqQty = qtyResolver.applyAsInt(item.getId());
            List<RecipeItem> recipes = recipesByMenuId.getOrDefault(item.getId(), Collections.emptyList());
            result.put(item.getId(), computeSellability(item, recipes, reqQty));
        }
        return result;
    }

    private MenuItemSellabilityResponse computeSellability(MenuItem menuItem, List<RecipeItem> recipes, int reqQty) {
        if (recipes == null || recipes.isEmpty()) {
            return MenuItemSellabilityResponse.builder()
                    .menuItemId(menuItem.getId())
                    .menuItemName(menuItem.getName())
                    .status(menuItem.getStatus())
                    .sellable(false)
                    .reason("Món chưa được thiết lập định lượng nguyên liệu (BOM)")
                    .requestedQuantity(reqQty)
                    .maxPossibleQuantity(0)
                    .insufficientIngredients(Collections.emptyList())
                    .build();
        }

        List<MenuItemSellabilityResponse.InsufficientIngredientDto> insufficientList = new ArrayList<>();
        int minMaxPossible = Integer.MAX_VALUE;
        BigDecimal reqQtyBd = BigDecimal.valueOf(reqQty);

        for (RecipeItem recipe : recipes) {
            Ingredient ingredient = recipe.getIngredient();
            BigDecimal qtyRequired = recipe.getQuantityRequired();
            BigDecimal totalRequired = qtyRequired.multiply(reqQtyBd);
            BigDecimal stock = (ingredient != null && ingredient.getCurrentStock() != null)
                    ? ingredient.getCurrentStock()
                    : BigDecimal.ZERO;
            boolean isActive = ingredient != null && Boolean.TRUE.equals(ingredient.getIsActive());

            if (!isActive || stock.compareTo(totalRequired) < 0) {
                insufficientList.add(MenuItemSellabilityResponse.InsufficientIngredientDto.builder()
                        .ingredientId(ingredient != null ? ingredient.getId() : null)
                        .ingredientName(ingredient != null ? ingredient.getName() : "Unknown ingredient")
                        .unit(ingredient != null ? ingredient.getUnit() : "")
                        .requiredQuantity(totalRequired)
                        .currentStock(stock)
                        .build());
            }

            if (!isActive) {
                minMaxPossible = 0;
            } else if (qtyRequired.compareTo(BigDecimal.ZERO) > 0) {
                int possibleForThis = stock.divideToIntegralValue(qtyRequired).intValue();
                if (possibleForThis < 0) {
                    possibleForThis = 0;
                }
                minMaxPossible = Math.min(minMaxPossible, possibleForThis);
            }
        }

        Integer maxPossible = (minMaxPossible == Integer.MAX_VALUE) ? 0 : Math.max(0, minMaxPossible);

        if (menuItem.getStatus() != MenuItemStatus.AVAILABLE) {
            return MenuItemSellabilityResponse.builder()
                    .menuItemId(menuItem.getId())
                    .menuItemName(menuItem.getName())
                    .status(menuItem.getStatus())
                    .sellable(false)
                    .reason("Menu item is currently " + menuItem.getStatus().name())
                    .requestedQuantity(reqQty)
                    .maxPossibleQuantity(maxPossible)
                    .insufficientIngredients(insufficientList)
                    .build();
        }

        boolean sellable = insufficientList.isEmpty();
        String reason = sellable ? null : "Insufficient ingredient stock: " +
                insufficientList.stream()
                        .map(MenuItemSellabilityResponse.InsufficientIngredientDto::getIngredientName)
                        .collect(Collectors.joining(", "));

        return MenuItemSellabilityResponse.builder()
                .menuItemId(menuItem.getId())
                .menuItemName(menuItem.getName())
                .status(menuItem.getStatus())
                .sellable(sellable)
                .reason(reason)
                .requestedQuantity(reqQty)
                .maxPossibleQuantity(maxPossible)
                .insufficientIngredients(insufficientList)
                .build();
    }

    @Override
    @Transactional
    public void autoPauseMenuItemsWithInsufficientStock(java.util.Collection<Long> ingredientIds) {
        if (ingredientIds == null || ingredientIds.isEmpty()) {
            return;
        }

        List<Long> affectedMenuIds = recipeItemRepository.findMenuItemIdsByIngredientIdInAndMenuItemStatus(
                ingredientIds, MenuItemStatus.AVAILABLE);

        if (affectedMenuIds.isEmpty()) {
            return;
        }

        List<MenuItem> affectedItems = menuItemRepository.findAllById(affectedMenuIds);
        Map<Long, MenuItemSellabilityResponse> sellabilityMap = checkSellabilityBatch(affectedItems, 1);

        List<MenuItem> toPause = new ArrayList<>();
        for (MenuItem item : affectedItems) {
            if (item.getStatus() != MenuItemStatus.AVAILABLE) {
                continue;
            }
            MenuItemSellabilityResponse sellability = sellabilityMap.get(item.getId());
            if (sellability == null || !sellability.isSellable()
                    || (sellability.getMaxPossibleQuantity() != null && sellability.getMaxPossibleQuantity() <= 0)) {
                item.setStatus(MenuItemStatus.TEMPORARILY_UNAVAILABLE);
                toPause.add(item);
                log.info("Auto-paused menu item id={} ({}) due to insufficient ingredient stock", item.getId(), item.getName());
            }
        }

        if (!toPause.isEmpty()) {
            menuItemRepository.saveAll(toPause);
            if (menuContextCacheService != null) {
                menuContextCacheService.invalidateMenuContext();
            }
            List<Map<String, Object>> pausedItems = toPause.stream()
                    .map(item -> Map.<String, Object>of(
                            "menuItemId", item.getId(),
                            "menuItemName", item.getName()
                    ))
                    .toList();
            stompEventPublisher.publishAfterCommit(StompDestinations.TOPIC_MENU, Map.of(
                    "type", "MENU_AUTO_PAUSED",
                    "pausedItems", pausedItems,
                    "occurredAt", LocalDateTime.now().toString()
            ));
        }
    }
}
