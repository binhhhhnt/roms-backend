package com.roms.service.impl;

import com.roms.dto.request.BatchInputRequest;
import com.roms.dto.request.CompleteProductionBatchRequest;
import com.roms.dto.request.CreateProductionBatchRequest;
import com.roms.dto.request.UpdateProductionBatchRequest;
import com.roms.dto.response.ProductionBatchResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.PreparationRecipeItem;
import com.roms.entity.ProductionBatch;
import com.roms.entity.ProductionBatchInput;
import com.roms.entity.User;
import com.roms.enums.IngredientType;
import com.roms.enums.ProductionBatchStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PreparationRecipeItemRepository;
import com.roms.repository.ProductionBatchInputRepository;
import com.roms.repository.ProductionBatchRepository;
import com.roms.repository.UserRepository;
import com.roms.security.SecurityUtils;
import com.roms.service.MenuAvailabilityService;
import com.roms.service.ProductionBatchService;
import com.roms.service.StockMovementService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ProductionBatchServiceImpl implements ProductionBatchService {

    private final ProductionBatchRepository productionBatchRepository;
    private final ProductionBatchInputRepository productionBatchInputRepository;
    private final PreparationRecipeItemRepository preparationRecipeItemRepository;
    private final IngredientRepository ingredientRepository;
    private final UserRepository userRepository;
    private final StockMovementService stockMovementService;
    private final MenuAvailabilityService menuAvailabilityService;

    @Autowired
    public ProductionBatchServiceImpl(
            ProductionBatchRepository productionBatchRepository,
            ProductionBatchInputRepository productionBatchInputRepository,
            PreparationRecipeItemRepository preparationRecipeItemRepository,
            IngredientRepository ingredientRepository,
            UserRepository userRepository,
            StockMovementService stockMovementService,
            @Autowired(required = false) MenuAvailabilityService menuAvailabilityService) {
        this.productionBatchRepository = productionBatchRepository;
        this.productionBatchInputRepository = productionBatchInputRepository;
        this.preparationRecipeItemRepository = preparationRecipeItemRepository;
        this.ingredientRepository = ingredientRepository;
        this.userRepository = userRepository;
        this.stockMovementService = stockMovementService;
        this.menuAvailabilityService = menuAvailabilityService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductionBatchResponse> getBatches(ProductionBatchStatus status, Long preparationId, Pageable pageable) {
        Page<ProductionBatch> page = productionBatchRepository.searchBatches(status, preparationId, pageable);
        if (page.isEmpty()) {
            return page.map(b -> toResponse(b, Collections.emptyList()));
        }

        List<Long> batchIds = page.getContent().stream().map(ProductionBatch::getId).toList();
        Map<Long, List<ProductionBatchInput>> inputsByBatchId = productionBatchInputRepository
                .findByBatchIdInWithIngredient(batchIds)
                .stream()
                .collect(Collectors.groupingBy(i -> i.getBatch().getId()));

        return page.map(b -> toResponse(b, inputsByBatchId.getOrDefault(b.getId(), Collections.emptyList())));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductionBatchResponse getBatchById(Long id) {
        ProductionBatch batch = productionBatchRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCTION_BATCH_NOT_FOUND",
                        "Production batch not found with id: " + id));
        List<ProductionBatchInput> inputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        return toResponse(batch, inputs);
    }

    @Override
    @Transactional
    public ProductionBatchResponse createBatch(CreateProductionBatchRequest request) {
        Ingredient preparation = ingredientRepository.findById(request.getPreparationId())
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + request.getPreparationId()));

        if (preparation.getIngredientType() != IngredientType.PREPARATION) {
            throw new BusinessRuleException("NOT_A_PREPARATION",
                    "Nguyên liệu '" + preparation.getName() + "' không phải bán thành phẩm (PREPARATION)");
        }
        if (!Boolean.TRUE.equals(preparation.getIsActive())) {
            throw new BusinessRuleException("INACTIVE_PREPARATION",
                    "Bán thành phẩm đã ngưng sử dụng: " + preparation.getName());
        }

        List<PreparationRecipeItem> recipeItems = preparationRecipeItemRepository
                .findByPreparationIdWithInputIngredient(preparation.getId());
        if (recipeItems.isEmpty()) {
            throw new BusinessRuleException("NO_PREPARATION_RECIPE",
                    "Bán thành phẩm '" + preparation.getName() + "' chưa được thiết lập công thức chế biến");
        }

        BigDecimal scale = request.getScaleFactor() != null ? request.getScaleFactor() : BigDecimal.ONE;
        BigDecimal expectedYield = request.getExpectedYield();
        if (expectedYield == null) {
            BigDecimal baseYield = preparation.getExpectedYield() != null ? preparation.getExpectedYield() : BigDecimal.ONE;
            expectedYield = baseYield.multiply(scale).setScale(3, RoundingMode.HALF_UP);
        }

        Map<Long, PreparationRecipeItem> recipeByInputId = recipeItems.stream()
                .collect(Collectors.toMap(r -> r.getInputIngredient().getId(), Function.identity()));

        Map<Long, BigDecimal> qtyByInputId;
        if (request.getInputs() != null && !request.getInputs().isEmpty()) {
            qtyByInputId = validateAndMapBatchInputs(request.getInputs(), recipeByInputId.keySet());
        } else {
            qtyByInputId = new LinkedHashMap<>();
            for (PreparationRecipeItem item : recipeItems) {
                BigDecimal scaledQty = item.getQuantityRequired().multiply(scale).setScale(3, RoundingMode.HALF_UP);
                if (scaledQty.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BusinessRuleException("INVALID_BATCH_INPUT_QUANTITY",
                            "Định lượng nguyên liệu phải > 0");
                }
                qtyByInputId.put(item.getInputIngredient().getId(), scaledQty);
            }
        }

        User creator = resolveCurrentUserOrNull();
        String batchCode = "PB-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);

        ProductionBatch batch = ProductionBatch.builder()
                .batchCode(batchCode)
                .preparation(preparation)
                .status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(expectedYield)
                .note(request.getNote() != null ? request.getNote().trim() : null)
                .createdBy(creator)
                .build();

        List<ProductionBatchInput> batchInputs = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            Ingredient inputIng = recipeByInputId.get(entry.getKey()).getInputIngredient();
            batchInputs.add(ProductionBatchInput.builder()
                    .batch(batch)
                    .ingredient(inputIng)
                    .actualQuantity(entry.getValue())
                    .build());
        }
        batch.setInputs(batchInputs);

        ProductionBatch saved = productionBatchRepository.save(batch);
        log.info("Created production batch id={}, code={}, prepId={}", saved.getId(), saved.getBatchCode(), preparation.getId());
        return toResponse(saved, saved.getInputs());
    }

    @Override
    @Transactional
    public ProductionBatchResponse updateBatch(Long id, UpdateProductionBatchRequest request) {
        ProductionBatch batch = productionBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCTION_BATCH_NOT_FOUND",
                        "Production batch not found with id: " + id));

        if (batch.getStatus() != ProductionBatchStatus.IN_PROGRESS) {
            throw new BusinessRuleException("BATCH_NOT_MODIFIABLE",
                    "Chỉ có thể chỉnh sửa phiếu chế biến đang ở trạng thái IN_PROGRESS");
        }

        if (request.getActualYield() != null) {
            batch.setActualYield(request.getActualYield());
        }
        if (request.getNote() != null) {
            batch.setNote(request.getNote().trim());
        }

        List<ProductionBatchInput> existingInputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        if (request.getInputs() != null) {
            Set<Long> allowedIds = existingInputs.stream()
                    .map(i -> i.getIngredient().getId())
                    .collect(Collectors.toSet());
            Map<Long, BigDecimal> newQtyByIngId = validateAndMapBatchInputs(request.getInputs(), allowedIds);
            for (ProductionBatchInput input : existingInputs) {
                input.setActualQuantity(newQtyByIngId.get(input.getIngredient().getId()));
            }
            productionBatchInputRepository.saveAll(existingInputs);
        }

        ProductionBatch saved = productionBatchRepository.save(batch);
        return toResponse(saved, existingInputs);
    }

    @Override
    @Transactional
    public ProductionBatchResponse completeBatch(Long id, CompleteProductionBatchRequest request) {
        // 1. Lock ProductionBatch row first to prevent double-confirm / race condition
        ProductionBatch batch = productionBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCTION_BATCH_NOT_FOUND",
                        "Production batch not found with id: " + id));

        if (batch.getStatus() == ProductionBatchStatus.COMPLETED) {
            throw new BusinessRuleException("BATCH_ALREADY_COMPLETED",
                    "Phiếu chế biến này đã được xác nhận hoàn thành trước đó");
        }
        if (batch.getStatus() == ProductionBatchStatus.CANCELLED) {
            throw new BusinessRuleException("BATCH_CANCELLED",
                    "Không thể hoàn thành phiếu chế biến đã bị hủy");
        }

        BigDecimal actualYield = (request != null && request.getActualYield() != null)
                ? request.getActualYield()
                : batch.getActualYield();
        if (actualYield == null || actualYield.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("ACTUAL_YIELD_REQUIRED",
                    "Phải nhập sản lượng thực tế (> 0) khi hoàn thành phiếu chế biến");
        }

        // 2. Read input ingredient IDs & quantities without loading Ingredient entities into L1 cache
        List<Object[]> inputRows = productionBatchInputRepository.findIngredientQuantitiesByBatchId(id);
        if (inputRows.isEmpty()) {
            throw new BusinessRuleException("EMPTY_BATCH_INPUTS",
                    "Phiếu chế biến không có nguyên liệu đầu vào");
        }

        Map<Long, BigDecimal> qtyByInputId = new LinkedHashMap<>();
        for (Object[] row : inputRows) {
            qtyByInputId.put((Long) row[0], (BigDecimal) row[1]);
        }

        if (request != null && request.getInputs() != null) {
            qtyByInputId = validateAndMapBatchInputs(request.getInputs(), qtyByInputId.keySet());
        }

        // 3. Lock all involved ingredients (inputs + output preparation) in ascending ID order to prevent deadlocks
        Long prepId = batch.getPreparation().getId();
        Set<Long> allIngredientIds = new TreeSet<>(qtyByInputId.keySet());
        allIngredientIds.add(prepId);
        List<Long> sortedIds = new ArrayList<>(allIngredientIds);

        List<Ingredient> lockedList = ingredientRepository.findAllByIdInForUpdate(sortedIds);
        Map<Long, Ingredient> lockedMap = lockedList.stream()
                .collect(Collectors.toMap(Ingredient::getId, Function.identity()));
        if (lockedMap.size() != sortedIds.size()) {
            Long missingId = sortedIds.stream().filter(ingId -> !lockedMap.containsKey(ingId)).findFirst().orElse(null);
            throw new ResourceNotFoundException("INGREDIENT_NOT_FOUND", "Ingredient not found with id: " + missingId);
        }

        // 4. Validate active status and sufficient stock for all input ingredients
        List<Map<String, Object>> insufficientList = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            Ingredient inputIng = lockedMap.get(entry.getKey());
            BigDecimal required = entry.getValue();
            if (!Boolean.TRUE.equals(inputIng.getIsActive())) {
                throw new BusinessRuleException("INACTIVE_INGREDIENT",
                        "Nguyên liệu đầu vào đã ngưng sử dụng: " + inputIng.getName());
            }
            BigDecimal stock = inputIng.getCurrentStock() != null ? inputIng.getCurrentStock() : BigDecimal.ZERO;
            if (stock.compareTo(required) < 0) {
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("ingredientId", inputIng.getId());
                detail.put("name", inputIng.getName());
                detail.put("unit", inputIng.getUnit());
                detail.put("currentStock", stock);
                detail.put("requiredStock", required);
                insufficientList.add(detail);
            }
        }

        if (!insufficientList.isEmpty()) {
            throw new BusinessRuleException(
                    "INSUFFICIENT_STOCK",
                    "Không đủ nguyên liệu trong kho để hoàn thành phiếu chế biến",
                    Map.of("insufficientIngredients", insufficientList)
            );
        }

        User completer = resolveCurrentUserOrNull();
        String actorInfo = completer != null
                ? StockMovementService.formatActor(completer.getUsername(), completer.getFullName())
                : "Hệ thống";
        Ingredient preparation = lockedMap.get(prepId);

        // 5. Deduct inputs and record PRODUCTION_CONSUMPTION
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            Ingredient inputIng = lockedMap.get(entry.getKey());
            BigDecimal consumed = entry.getValue();
            BigDecimal newBalance = inputIng.getCurrentStock().subtract(consumed);
            inputIng.setCurrentStock(newBalance);
            ingredientRepository.save(inputIng);

            String note = StockMovementService.buildNote(
                    "Xuất chế biến " + batch.getBatchCode() + " (" + preparation.getName() + ")",
                    actorInfo);
            stockMovementService.recordProductionConsumption(inputIng, consumed.negate(), batch, note);
        }

        // 6. Add actualYield to preparation and record PRODUCTION_OUTPUT
        BigDecimal prepOldStock = preparation.getCurrentStock() != null ? preparation.getCurrentStock() : BigDecimal.ZERO;
        BigDecimal prepNewStock = prepOldStock.add(actualYield);
        preparation.setCurrentStock(prepNewStock);
        ingredientRepository.save(preparation);

        String outputNote = StockMovementService.buildNote(
                "Thành phẩm phiếu " + batch.getBatchCode() + " (" + preparation.getName() + ")",
                actorInfo);
        stockMovementService.recordProductionOutput(preparation, actualYield, batch, outputNote);

        // 7. Persist updated batch inputs (if changed) & mark batch COMPLETED
        List<ProductionBatchInput> batchInputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        if (request != null && request.getInputs() != null) {
            for (ProductionBatchInput input : batchInputs) {
                input.setActualQuantity(qtyByInputId.get(input.getIngredient().getId()));
            }
            productionBatchInputRepository.saveAll(batchInputs);
        }

        if (request != null && request.getNote() != null) {
            batch.setNote(request.getNote().trim());
        }
        batch.setActualYield(actualYield);
        batch.setStatus(ProductionBatchStatus.COMPLETED);
        batch.setCompletedBy(completer);
        batch.setCompletedAt(LocalDateTime.now());
        ProductionBatch saved = productionBatchRepository.save(batch);

        // 8. Auto-pause any menu items whose consumed raw/input ingredient dropped below 1 portion
        if (menuAvailabilityService != null) {
            menuAvailabilityService.autoPauseMenuItemsWithInsufficientStock(qtyByInputId.keySet());
        }

        log.info("Completed production batch id={}, code={}, actualYield={}", saved.getId(), saved.getBatchCode(), actualYield);
        return toResponse(saved, batchInputs);
    }

    @Override
    @Transactional
    public ProductionBatchResponse cancelBatch(Long id) {
        ProductionBatch batch = productionBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCTION_BATCH_NOT_FOUND",
                        "Production batch not found with id: " + id));

        if (batch.getStatus() != ProductionBatchStatus.IN_PROGRESS) {
            throw new BusinessRuleException("BATCH_NOT_CANCELLABLE",
                    "Chỉ có thể hủy phiếu chế biến đang ở trạng thái IN_PROGRESS");
        }

        batch.setStatus(ProductionBatchStatus.CANCELLED);
        ProductionBatch saved = productionBatchRepository.save(batch);
        List<ProductionBatchInput> inputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        log.info("Cancelled production batch id={}, code={}", saved.getId(), saved.getBatchCode());
        return toResponse(saved, inputs);
    }

    private Map<Long, BigDecimal> validateAndMapBatchInputs(List<BatchInputRequest> requests, Set<Long> allowedIngredientIds) {
        if (requests.isEmpty()) {
            throw new BusinessRuleException("EMPTY_BATCH_INPUTS",
                    "Danh sách nguyên liệu đầu vào không được để trống");
        }
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (BatchInputRequest req : requests) {
            Long ingId = req.getIngredientId();
            if (!allowedIngredientIds.contains(ingId)) {
                throw new BusinessRuleException("INGREDIENT_NOT_IN_RECIPE",
                        "Không được tự ý thêm nguyên liệu ngoài công thức (#" + ingId + ")");
            }
            if (result.put(ingId, req.getActualQuantity()) != null) {
                throw new BusinessRuleException("DUPLICATE_BATCH_INPUT",
                        "Nguyên liệu bị trùng lặp trong phiếu chế biến: #" + ingId);
            }
        }
        if (result.size() != allowedIngredientIds.size()) {
            throw new BusinessRuleException("MISSING_RECIPE_INPUTS",
                    "Phiếu chế biến phải bao gồm đầy đủ tất cả nguyên liệu trong công thức");
        }
        return result;
    }

    private User resolveCurrentUserOrNull() {
        return SecurityUtils.getCurrentUserId()
                .flatMap(userRepository::findById)
                .orElse(null);
    }

    private ProductionBatchResponse toResponse(ProductionBatch batch, List<ProductionBatchInput> inputs) {
        List<ProductionBatchResponse.BatchInputDto> inputDtos = inputs.stream()
                .map(input -> {
                    Ingredient ing = input.getIngredient();
                    return ProductionBatchResponse.BatchInputDto.builder()
                            .id(input.getId())
                            .ingredientId(ing != null ? ing.getId() : null)
                            .ingredientName(ing != null ? ing.getName() : null)
                            .unit(ing != null ? ing.getUnit() : null)
                            .actualQuantity(input.getActualQuantity())
                            .build();
                })
                .toList();

        Ingredient prep = batch.getPreparation();
        User creator = batch.getCreatedBy();
        User completer = batch.getCompletedBy();

        return ProductionBatchResponse.builder()
                .id(batch.getId())
                .batchCode(batch.getBatchCode())
                .preparationId(prep != null ? prep.getId() : null)
                .preparationName(prep != null ? prep.getName() : null)
                .preparationUnit(prep != null ? prep.getUnit() : null)
                .status(batch.getStatus())
                .expectedYield(batch.getExpectedYield())
                .actualYield(batch.getActualYield())
                .note(batch.getNote())
                .createdById(creator != null ? creator.getId() : null)
                .createdByName(creator != null ? creator.getFullName() : null)
                .completedById(completer != null ? completer.getId() : null)
                .completedByName(completer != null ? completer.getFullName() : null)
                .createdAt(batch.getCreatedAt())
                .completedAt(batch.getCompletedAt())
                .updatedAt(batch.getUpdatedAt())
                .inputs(inputDtos)
                .build();
    }
}
