package com.roms.service.impl;

import com.roms.dto.request.MenuItemWriteRequest;
import com.roms.dto.response.MenuItemResponse;
import com.roms.dto.response.MenuItemReadResponse;
import com.roms.dto.response.MenuItemImageResponse;
import com.roms.dto.response.MenuItemSellabilityResponse;
import com.roms.common.PageResponse;
import com.roms.entity.KitchenStation;
import com.roms.entity.MenuItem;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.UserRole;
import com.roms.exception.UnauthorizedException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.ValidationException;
import com.roms.mapper.MenuItemMapper;
import com.roms.mapper.CategoryMapper;
import com.roms.mapper.MenuItemImageMapper;
import com.roms.repository.CategoryRepository;
import com.roms.repository.KitchenStationRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.MenuItemImageRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.repository.TaxCategoryRepository;
import com.roms.service.MenuItemService;
import com.roms.service.MenuAvailabilityService;
import com.roms.security.SecurityUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import java.math.BigDecimal;
import java.util.List;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MenuItemServiceImpl implements MenuItemService {
    private final MenuItemRepository repository;
    private final CategoryRepository categories;
    private final MenuItemMapper mapper;
    private final MenuContextInvalidator invalidator;
    private final MenuItemImageRepository images;
    private final MenuItemImageMapper imageMapper;
    private final CategoryMapper categoryMapper;
    private final MenuAvailabilityService availability;
    private final TaxCategoryRepository taxCategories;
    private final RecipeItemRepository recipeItemRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private KitchenStationRepository stationRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MenuItemReadResponse> getMenuItems(Long categoryId, MenuItemStatus status, int quantity,
            Pageable pageable) {
        return getMenuItems(categoryId, status, quantity, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MenuItemReadResponse> getMenuItems(Long categoryId, MenuItemStatus status, int quantity,
            boolean forOrder, Pageable pageable) {
        return getMenuItems(categoryId, status, null, quantity, forOrder, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MenuItemReadResponse> getMenuItems(Long categoryId, MenuItemStatus status, String search,
            int quantity, boolean forOrder, Pageable pageable) {
        UserRole role = currentRole();
        requireQuantity(quantity);
        if (categoryId != null && categoryId <= 0)
            throw new ValidationException("Category id must be positive");
        Set<MenuItemStatus> statuses = forOrder
                ? EnumSet.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE)
                : visibleStatuses(role);
        if (status != null) {
            if (!statuses.contains(status))
                throw new ForbiddenException("Role cannot view the requested menu status");
            statuses = EnumSet.of(status);
        }
        String normalizedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        boolean requireBom = forOrder || requiresBom(role);
        var page = repository.findCatalog(categoryId, statuses, normalizedSearch,
                role == UserRole.TABLE_ACCOUNT || forOrder, requireBom, normalizePageable(pageable));
        if (page.isEmpty())
            return PageResponse.from(page, item -> readResponse(item, List.of(), quantity, null));
        KitchenStation defaultStation = stationRepository != null
                ? stationRepository.findByIsDefaultTrue().orElse(null)
                : null;
        List<Long> ids = page.getContent().stream().map(MenuItem::getId).toList();
        Map<Long, List<MenuItemImageResponse>> groupedImages = images.findCatalogImages(ids).stream()
                .collect(Collectors.groupingBy(image -> image.getMenuItem().getId(),
                        Collectors.mapping(imageMapper::toResponse, Collectors.toList())));
        Map<Long, MenuItemSellabilityResponse> sellabilityMap = availability.checkSellabilityBatch(page.getContent(), quantity);
        return PageResponse.from(page,
                item -> readResponse(item, groupedImages.getOrDefault(item.getId(), List.of()),
                        sellabilityMap.get(item.getId()), defaultStation));
    }

    @Override
    @Transactional(readOnly = true)
    public MenuItemReadResponse getMenuItem(Long id, int quantity) {
        UserRole role = currentRole();
        requireQuantity(quantity);
        if (id == null || id <= 0)
            throw new ValidationException("Menu item id must be positive");
        MenuItem item = repository.findCatalogById(id)
                .filter(value -> visibleStatuses(role).contains(value.getStatus()))
                .filter(value -> role != UserRole.TABLE_ACCOUNT
                        || Boolean.TRUE.equals(value.getCategory().getIsActive()))
                .filter(value -> !requiresBom(role)
                        || recipeItemRepository.existsByMenuItemId(value.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("MENU_ITEM_NOT_FOUND", "Menu item not found"));
        List<MenuItemImageResponse> imageResponses = images.findCatalogImages(List.of(id)).stream()
                .map(imageMapper::toResponse).toList();
        KitchenStation defaultStation = stationRepository != null
                ? stationRepository.findByIsDefaultTrue().orElse(null)
                : null;
        return readResponse(item, imageResponses, quantity, defaultStation);
    }

    private MenuItemReadResponse readResponse(MenuItem item, List<MenuItemImageResponse> imageResponses,
            int quantity, KitchenStation defaultStation) {
        return readResponse(item, imageResponses, availability.checkSellability(item.getId(), quantity), defaultStation);
    }

    private MenuItemReadResponse readResponse(MenuItem item, List<MenuItemImageResponse> imageResponses,
            MenuItemSellabilityResponse sellability, KitchenStation defaultStation) {
        return mapper.toReadResponse(item, categoryMapper.toResponse(item.getCategory()), imageResponses,
                sellability, defaultStation);
    }

    private boolean requiresBom(UserRole role) {
        return role == UserRole.TABLE_ACCOUNT
                || role == UserRole.SERVICE_STAFF
                || role == UserRole.CASHIER_STAFF
                || role == UserRole.KITCHEN_STAFF;
    }

    private UserRole currentRole() {
        return SecurityUtils.getCurrentUserRole()
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));
    }

    private Set<MenuItemStatus> visibleStatuses(UserRole role) {
        return switch (role) {
            case OWNER, INVENTORY_STAFF -> EnumSet.allOf(MenuItemStatus.class);
            case KITCHEN_STAFF, SERVICE_STAFF, CASHIER_STAFF, TABLE_ACCOUNT ->
                EnumSet.of(MenuItemStatus.AVAILABLE, MenuItemStatus.TEMPORARILY_UNAVAILABLE);
        };
    }

    private void requireQuantity(int quantity) {
        if (quantity < 1)
            throw new ValidationException("Quantity must be positive");
    }

    private Pageable normalizePageable(Pageable pageable) {
        Set<String> allowed = Set.of("id", "name", "price", "status", "isFeatured");
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!allowed.contains(order.getProperty()))
                throw new ValidationException("Unsupported menu sort field: " + order.getProperty());
        }
        if (sort.isUnsorted())
            sort = Sort.by("id");
        if (sort.getOrderFor("id") == null)
            sort = sort.and(Sort.by("id"));
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), sort);
    }

    @Override
    @Transactional
    public MenuItemResponse createMenuItem(MenuItemWriteRequest request) {
        CatalogAccess.requireOwner();
        MenuItem item = new MenuItem();
        item.setStatus(MenuItemStatus.DISCONTINUED);
        return write(request, item);
    }

    @Override
    @Transactional
    public MenuItemResponse updateMenuItem(Long id, MenuItemWriteRequest request) {
        CatalogAccess.requireOwner();
        if (id == null || id <= 0)
            throw new ValidationException("Menu item id must be positive");
        MenuItem item = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("MENU_ITEM_NOT_FOUND", "Menu item not found"));
        return write(request, item);
    }

    private MenuItemResponse write(MenuItemWriteRequest request, MenuItem item) {
        item.setCategory(categories.findByIdAndIsDeletedFalse(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found")));

        if (taxCategories != null) {
            if (request.getTaxCategoryId() != null) {
                item.setTaxCategory(taxCategories.findById(request.getTaxCategoryId())
                        .orElseThrow(() -> new ResourceNotFoundException("Tax category not found")));
            } else if (item.getTaxCategory() == null) {
                taxCategories.findByRate(BigDecimal.valueOf(8.00))
                        .ifPresent(item::setTaxCategory);
            }
        }

        if (request.getStationId() != null) {
            if (stationRepository == null) {
                throw new ResourceNotFoundException("STATION_NOT_FOUND", "Active kitchen station not found");
            }
            item.setStation(stationRepository.findByIdAndIsActiveTrue(request.getStationId())
                    .orElseThrow(() -> new ResourceNotFoundException("STATION_NOT_FOUND",
                            "Active kitchen station not found with id: " + request.getStationId())));
        } else {
            item.setStation(null);
        }

        mapper.updateEntity(request, item);
        MenuItem saved = repository.save(item);
        invalidator.afterCommit();
        return mapper.toResponse(saved);
    }
}
