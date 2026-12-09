package com.roms.service.impl;

import com.roms.dto.request.KitchenStationRequest;
import com.roms.dto.response.KitchenStationResponse;
import com.roms.dto.response.StationMenuCategoryNode;
import com.roms.entity.Category;
import com.roms.entity.KitchenStation;
import com.roms.entity.MenuItem;
import com.roms.enums.OrderItemStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.KitchenStationRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.repository.OrderItemRepository;
import com.roms.service.KitchenStationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class KitchenStationServiceImpl implements KitchenStationService {

    private static final List<OrderItemStatus> ACTIVE_ITEM_STATUSES = List.of(
            OrderItemStatus.PENDING,
            OrderItemStatus.COOKING,
            OrderItemStatus.READY
    );

    private final KitchenStationRepository stationRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final MenuContextInvalidator menuContextInvalidator;

    @Override
    @Transactional(readOnly = true)
    public List<KitchenStationResponse> getActiveStations() {
        return stationRepository.findByIsActiveTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<KitchenStationResponse> getAllStationsForOwner() {
        return stationRepository.findAllByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public KitchenStationResponse createStation(KitchenStationRequest request) {
        String name = request.getName().trim();
        String code = request.getCode().trim().toUpperCase();
        String printerName = normalizeNullable(request.getPrinterName());

        if (stationRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessRuleException("Station name already exists: " + name, "DUPLICATE_STATION_NAME");
        }
        if (stationRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessRuleException("Station code already exists: " + code, "DUPLICATE_STATION_CODE");
        }

        KitchenStation station = KitchenStation.builder()
                .name(name)
                .code(code)
                .printerName(printerName)
                .isDefault(false)
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        try {
            KitchenStation saved = stationRepository.saveAndFlush(station);
            log.info("Created kitchen station id={}, code={}, name={}", saved.getId(), saved.getCode(), saved.getName());
            return toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("Station name or code already exists", "DUPLICATE_STATION");
        }
    }

    @Override
    @Transactional
    public KitchenStationResponse updateStation(Long id, KitchenStationRequest request) {
        KitchenStation station = stationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("STATION_NOT_FOUND", "Kitchen station not found with id: " + id));

        if (request.getVersion() != null && !request.getVersion().equals(station.getVersion())) {
            throw new BusinessRuleException(
                    "Station was modified by another user. Please refresh and try again.",
                    "OPTIMISTIC_LOCK_CONFLICT"
            );
        }

        String name = request.getName().trim();
        String code = request.getCode().trim().toUpperCase();
        String printerName = normalizeNullable(request.getPrinterName());

        if (stationRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessRuleException("Station name already exists: " + name, "DUPLICATE_STATION_NAME");
        }
        if (stationRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new BusinessRuleException("Station code already exists: " + code, "DUPLICATE_STATION_CODE");
        }

        boolean wasActive = Boolean.TRUE.equals(station.getIsActive());
        boolean nextActive = request.getIsActive() != null ? request.getIsActive() : wasActive;

        if (Boolean.TRUE.equals(station.getIsDefault()) && !nextActive) {
            throw new BusinessRuleException("Default kitchen station cannot be deactivated", "DEFAULT_STATION_PROTECTED");
        }
        if (wasActive && !nextActive) {
            ensureNoActiveOrderItems(station);
        }

        station.setName(name);
        station.setCode(code);
        station.setPrinterName(printerName);
        station.setIsActive(nextActive);

        try {
            KitchenStation saved = stationRepository.saveAndFlush(station);
            if (wasActive && !nextActive) {
                reassignMenusToDefault(id);
            }
            log.info("Updated kitchen station id={}, code={}, active={}", saved.getId(), saved.getCode(), saved.getIsActive());
            return toResponse(saved);
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new BusinessRuleException(
                    "Station was modified by another user. Please refresh and try again.",
                    "OPTIMISTIC_LOCK_CONFLICT"
            );
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("Station name or code already exists", "DUPLICATE_STATION");
        }
    }

    @Override
    @Transactional
    public void deleteStation(Long id) {
        KitchenStation station = stationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("STATION_NOT_FOUND", "Kitchen station not found with id: " + id));

        if (Boolean.TRUE.equals(station.getIsDefault())) {
            throw new BusinessRuleException("Default kitchen station cannot be deleted", "DEFAULT_STATION_PROTECTED");
        }

        if (Boolean.TRUE.equals(station.getIsActive())) {
            ensureNoActiveOrderItems(station);
            station.setIsActive(false);
            stationRepository.saveAndFlush(station);
        }

        reassignMenusToDefault(id);
        log.info("Deactivated kitchen station id={}, code={}", station.getId(), station.getCode());
    }

    @Override
    @Transactional(readOnly = true)
    public List<StationMenuCategoryNode> getMenuAssignmentTree() {
        KitchenStation defaultStation = stationRepository.findByIsDefaultTrue().orElse(null);
        List<MenuItem> items = menuItemRepository.findAllForStationAssignment();

        Map<Long, Category> categoryMap = new LinkedHashMap<>();
        Map<Long, List<StationMenuCategoryNode.StationMenuItemNode>> itemsByCategory = new LinkedHashMap<>();

        for (MenuItem item : items) {
            Category cat = item.getCategory();
            if (cat == null) continue;
            categoryMap.putIfAbsent(cat.getId(), cat);

            KitchenStation effectiveStation = (item.getStation() != null && Boolean.TRUE.equals(item.getStation().getIsActive()))
                    ? item.getStation()
                    : defaultStation;

            itemsByCategory.computeIfAbsent(cat.getId(), k -> new ArrayList<>())
                    .add(StationMenuCategoryNode.StationMenuItemNode.builder()
                            .id(item.getId())
                            .name(item.getName())
                            .effectiveStationId(effectiveStation != null ? effectiveStation.getId() : null)
                            .effectiveStationName(effectiveStation != null ? effectiveStation.getName() : null)
                            .build());
        }

        List<StationMenuCategoryNode> result = new ArrayList<>();
        for (Map.Entry<Long, Category> entry : categoryMap.entrySet()) {
            Category cat = entry.getValue();
            result.add(StationMenuCategoryNode.builder()
                    .id(cat.getId())
                    .name(cat.getName())
                    .items(itemsByCategory.getOrDefault(cat.getId(), List.of()))
                    .build());
        }
        return result;
    }

    @Override
    @Transactional
    public void assignMenuItems(Long stationId, List<Long> menuItemIds) {
        KitchenStation station = stationRepository.findByIdForUpdate(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("STATION_NOT_FOUND", "Kitchen station not found with id: " + stationId));

        if (!Boolean.TRUE.equals(station.getIsActive())) {
            throw new BusinessRuleException("Cannot assign menu items to an inactive station", "STATION_INACTIVE");
        }

        List<Long> cleanIds = menuItemIds == null ? List.of() : menuItemIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();

        if (Boolean.TRUE.equals(station.getIsDefault())) {
            if (!cleanIds.isEmpty()) {
                stationRepository.clearStationFromMenuItemsIn(cleanIds);
            }
        } else {
            if (cleanIds.isEmpty()) {
                stationRepository.clearStationFromMenuItems(stationId);
            } else {
                stationRepository.clearStationFromMenuItemsExcept(stationId, cleanIds);
                stationRepository.assignStationToMenuItems(stationId, cleanIds);
            }
        }

        menuContextInvalidator.afterCommit();
        log.info("Assigned {} menu items to kitchen station id={}, code={}", cleanIds.size(), station.getId(), station.getCode());
    }

    private void ensureNoActiveOrderItems(KitchenStation station) {
        if (orderItemRepository.existsByStationIdAndStatusIn(station.getId(), ACTIVE_ITEM_STATUSES)) {
            throw new BusinessRuleException(
                    "Trạm '" + station.getName() + "' đang có món chưa hoàn thành (chờ làm, đang nấu hoặc chờ trả). Vui lòng xử lý xong trước khi ngừng hoạt động.",
                    "STATION_HAS_ACTIVE_ORDERS"
            );
        }
    }

    private void reassignMenusToDefault(Long stationId) {
        int clearedMenuItems = stationRepository.clearStationFromMenuItems(stationId);
        log.info("Cleared station {} from {} menu items (falling back to default)",
                stationId, clearedMenuItems);
    }

    private String normalizeNullable(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private KitchenStationResponse toResponse(KitchenStation station) {
        return KitchenStationResponse.builder()
                .id(station.getId())
                .name(station.getName())
                .code(station.getCode())
                .printerName(station.getPrinterName())
                .isDefault(station.getIsDefault())
                .isActive(station.getIsActive())
                .version(station.getVersion())
                .createdAt(station.getCreatedAt())
                .updatedAt(station.getUpdatedAt())
                .build();
    }
}
