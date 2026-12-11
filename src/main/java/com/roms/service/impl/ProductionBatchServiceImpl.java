package com.roms.service.impl;

import com.roms.dto.request.CompleteProductionBatchRequest;
import com.roms.dto.request.CreateProductionBatchRequest;
import com.roms.dto.request.UpdateProductionBatchRequest;
import com.roms.dto.response.ProductionBatchResponse;
import com.roms.entity.Ingredient;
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

    private static final Set<String> MEASURABLE_UNITS = Set.of(
            "kg", "g", "gr", "gram", "l", "lít", "lit", "ml"
    );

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

        BigDecimal baseExpectedYield = preparation.getExpectedYield();
        if (baseExpectedYield == null || baseExpectedYield.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("INVALID_EXPECTED_YIELD",
                    "Bán thành phẩm '" + preparation.getName() + "' chưa có sản lượng định mức hợp lệ");
        }

        BigDecimal targetYield = normalizeAndValidateTargetYield(preparation, request.getTargetYield());

        // 1. Read scalar (inputIngredientId, quantityRequired) without loading Ingredient entities into L1 cache
        List<Object[]> recipeRows = preparationRecipeItemRepository.findInputQuantitiesByPreparationId(preparation.getId());
        if (recipeRows.isEmpty()) {
            throw new BusinessRuleException("NO_PREPARATION_RECIPE",
                    "Bán thành phẩm '" + preparation.getName() + "' chưa được thiết lập công thức chế biến");
        }

        Map<Long, BigDecimal> qtyByInputId = new LinkedHashMap<>();
        for (Object[] row : recipeRows) {
            Long inputId = (Long) row[0];
            BigDecimal recipeQty = (BigDecimal) row[1];
            qtyByInputId.put(inputId, computeInputQuantity(recipeQty, targetYield, baseExpectedYield));
        }

        // 2. Lock input ingredients in ascending ID order to prevent deadlocks and read fresh DB stock
        List<Long> sortedInputIds = qtyByInputId.keySet().stream().sorted().toList();
        Map<Long, Ingredient> lockedInputs = lockIngredientsInOrder(sortedInputIds);

        // 3. Validate active status and sufficient stock immediately on creation
        validateSufficientInputs(qtyByInputId, lockedInputs);

        User creator = resolveCurrentUserOrNull();
        String batchCode = "PB-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);

        ProductionBatch batch = ProductionBatch.builder()
                .batchCode(batchCode)
                .preparation(preparation)
                .status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(targetYield)
                .note(request.getNote() != null ? request.getNote().trim() : null)
                .createdBy(creator)
                .build();

        List<ProductionBatchInput> batchInputs = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            batchInputs.add(ProductionBatchInput.builder()
                    .batch(batch)
                    .ingredient(lockedInputs.get(entry.getKey()))
                    .actualQuantity(entry.getValue())
                    .build());
        }
        batch.setInputs(batchInputs);

        ProductionBatch saved = productionBatchRepository.save(batch);

        // 4. Deduct input stock immediately & record PRODUCTION_CONSUMPTION movements
        String actorInfo = formatActor(creator);
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            Ingredient inputIng = lockedInputs.get(entry.getKey());
            BigDecimal consumed = entry.getValue();
            BigDecimal newBalance = inputIng.getCurrentStock().subtract(consumed);
            inputIng.setCurrentStock(newBalance);
            ingredientRepository.save(inputIng);

            String note = StockMovementService.buildNote(
                    "Xuất chế biến " + saved.getBatchCode() + " (" + preparation.getName() + ")",
                    actorInfo);
            stockMovementService.recordProductionConsumption(inputIng, consumed.negate(), saved, note);
        }

        // 5. Auto-pause any menu items whose consumed ingredient dropped below 1 portion
        if (menuAvailabilityService != null) {
            menuAvailabilityService.autoPauseMenuItemsWithInsufficientStock(sortedInputIds);
        }

        log.info("Created production batch id={}, code={}, prepId={}, targetYield={}",
                saved.getId(), saved.getBatchCode(), preparation.getId(), targetYield);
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

        if (request.getNote() != null) {
            batch.setNote(request.getNote().trim());
        }

        ProductionBatch saved = productionBatchRepository.save(batch);
        List<ProductionBatchInput> inputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        return toResponse(saved, inputs);
    }

    @Override
    @Transactional
    public ProductionBatchResponse completeBatch(Long id, CompleteProductionBatchRequest request) {
        // 1. Lock ProductionBatch row first to prevent double-confirm / cancel-vs-complete race condition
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

        BigDecimal batchYield = batch.getExpectedYield();
        if (batchYield == null || batchYield.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("INVALID_EXPECTED_YIELD",
                    "Sản lượng phiếu chế biến phải > 0");
        }

        // 2. Lock only the output preparation (inputs were already deducted at creation)
        Long prepId = batch.getPreparation().getId();
        Ingredient preparation = ingredientRepository.findByIdForUpdate(prepId)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + prepId));

        User completer = resolveCurrentUserOrNull();
        String actorInfo = formatActor(completer);

        BigDecimal prepOldStock = preparation.getCurrentStock() != null ? preparation.getCurrentStock() : BigDecimal.ZERO;
        BigDecimal prepNewStock = prepOldStock.add(batchYield);
        preparation.setCurrentStock(prepNewStock);
        ingredientRepository.save(preparation);

        String outputNote = StockMovementService.buildNote(
                "Thành phẩm phiếu " + batch.getBatchCode() + " (" + preparation.getName() + ")",
                actorInfo);
        stockMovementService.recordProductionOutput(preparation, batchYield, batch, outputNote);

        if (request != null && request.getNote() != null) {
            batch.setNote(request.getNote().trim());
        }
        batch.setStatus(ProductionBatchStatus.COMPLETED);
        batch.setCompletedBy(completer);
        batch.setCompletedAt(LocalDateTime.now());
        ProductionBatch saved = productionBatchRepository.save(batch);

        List<ProductionBatchInput> batchInputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);

        log.info("Completed production batch id={}, code={}, yield={}", saved.getId(), saved.getBatchCode(), batchYield);
        return toResponse(saved, batchInputs);
    }

    @Override
    @Transactional
    public ProductionBatchResponse cancelBatch(Long id) {
        // 1. Lock ProductionBatch row first to prevent double-cancel / cancel-vs-complete race condition
        ProductionBatch batch = productionBatchRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("PRODUCTION_BATCH_NOT_FOUND",
                        "Production batch not found with id: " + id));

        if (batch.getStatus() != ProductionBatchStatus.IN_PROGRESS) {
            throw new BusinessRuleException("BATCH_NOT_CANCELLABLE",
                    "Chỉ có thể hủy phiếu chế biến đang ở trạng thái IN_PROGRESS");
        }

        // 2. Read scalar (ingredientId, actualQuantity) without loading Ingredient entities into L1 cache
        List<Object[]> inputRows = productionBatchInputRepository.findIngredientQuantitiesByBatchId(id);
        Map<Long, BigDecimal> qtyByInputId = new LinkedHashMap<>();
        for (Object[] row : inputRows) {
            qtyByInputId.put((Long) row[0], (BigDecimal) row[1]);
        }

        if (!qtyByInputId.isEmpty()) {
            List<Long> sortedIds = qtyByInputId.keySet().stream().sorted().toList();
            Map<Long, Ingredient> lockedInputs = lockIngredientsInOrder(sortedIds);

            User canceller = resolveCurrentUserOrNull();
            String actorInfo = formatActor(canceller);
            String prepName = batch.getPreparation().getName();

            for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
                Ingredient inputIng = lockedInputs.get(entry.getKey());
                BigDecimal toRestore = entry.getValue();
                BigDecimal current = inputIng.getCurrentStock() != null ? inputIng.getCurrentStock() : BigDecimal.ZERO;
                inputIng.setCurrentStock(current.add(toRestore));
                ingredientRepository.save(inputIng);

                String refundNote = StockMovementService.buildNote(
                        "Hoàn kho - Hủy phiếu chế biến " + batch.getBatchCode() + " (" + prepName + ")",
                        actorInfo);
                stockMovementService.recordProductionConsumption(inputIng, toRestore, batch, refundNote);
            }
        }

        batch.setStatus(ProductionBatchStatus.CANCELLED);
        ProductionBatch saved = productionBatchRepository.save(batch);
        List<ProductionBatchInput> inputs = productionBatchInputRepository.findByBatchIdWithIngredient(id);
        log.info("Cancelled production batch id={}, code={} and refunded {} inputs",
                saved.getId(), saved.getBatchCode(), qtyByInputId.size());
        return toResponse(saved, inputs);
    }

    private Map<Long, Ingredient> lockIngredientsInOrder(List<Long> sortedIds) {
        List<Ingredient> lockedList = ingredientRepository.findAllByIdInForUpdate(sortedIds);
        Map<Long, Ingredient> lockedMap = lockedList.stream()
                .collect(Collectors.toMap(Ingredient::getId, Function.identity()));
        if (lockedMap.size() != sortedIds.size()) {
            Long missingId = sortedIds.stream().filter(ingId -> !lockedMap.containsKey(ingId)).findFirst().orElse(null);
            throw new ResourceNotFoundException("INGREDIENT_NOT_FOUND", "Ingredient not found with id: " + missingId);
        }
        return lockedMap;
    }

    private void validateSufficientInputs(Map<Long, BigDecimal> qtyByInputId, Map<Long, Ingredient> lockedInputs) {
        List<Map<String, Object>> insufficientList = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> entry : qtyByInputId.entrySet()) {
            Ingredient inputIng = lockedInputs.get(entry.getKey());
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
                    "Không đủ nguyên liệu trong kho để tạo phiếu chế biến",
                    Map.of("insufficientIngredients", insufficientList)
            );
        }
    }

    private BigDecimal normalizeAndValidateTargetYield(Ingredient preparation, BigDecimal targetYield) {
        if (targetYield == null || targetYield.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("INVALID_TARGET_YIELD",
                    "Số lượng bán thành phẩm muốn chế biến phải > 0");
        }
        String normalizedUnit = preparation.getUnit() != null
                ? preparation.getUnit().trim().toLowerCase(Locale.ROOT)
                : "";
        boolean isMeasurable = MEASURABLE_UNITS.contains(normalizedUnit);
        if (!isMeasurable) {
            BigDecimal stripped = targetYield.stripTrailingZeros();
            if (stripped.scale() > 0 || targetYield.compareTo(BigDecimal.ONE) < 0) {
                throw new BusinessRuleException("INTEGER_YIELD_REQUIRED",
                        "Đơn vị '" + preparation.getUnit() + "' của '" + preparation.getName()
                                + "' bắt buộc nhập số nguyên (>= 1)");
            }
            return targetYield.setScale(0, RoundingMode.UNNECESSARY);
        }
        return targetYield.setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal computeInputQuantity(BigDecimal recipeQty, BigDecimal targetYield, BigDecimal baseExpectedYield) {
        // Multiply first, divide last to avoid premature intermediate rounding
        BigDecimal computed = recipeQty.multiply(targetYield)
                .divide(baseExpectedYield, 3, RoundingMode.HALF_UP);
        if (computed.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessRuleException("INPUT_QUANTITY_TOO_SMALL",
                    "Số lượng thành phẩm quá nhỏ khiến lượng nguyên liệu tính được bị làm tròn về 0");
        }
        return computed;
    }

    private String formatActor(User user) {
        return user != null
                ? StockMovementService.formatActor(user.getUsername(), user.getFullName())
                : "Hệ thống";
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
