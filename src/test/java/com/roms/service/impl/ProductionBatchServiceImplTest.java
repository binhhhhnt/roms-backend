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
import com.roms.enums.IngredientType;
import com.roms.enums.ProductionBatchStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PreparationRecipeItemRepository;
import com.roms.repository.ProductionBatchInputRepository;
import com.roms.repository.ProductionBatchRepository;
import com.roms.repository.UserRepository;
import com.roms.service.MenuAvailabilityService;
import com.roms.service.StockMovementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductionBatchServiceImplTest {

    @Mock
    private ProductionBatchRepository productionBatchRepository;
    @Mock
    private ProductionBatchInputRepository productionBatchInputRepository;
    @Mock
    private PreparationRecipeItemRepository preparationRecipeItemRepository;
    @Mock
    private IngredientRepository ingredientRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StockMovementService stockMovementService;
    @Mock
    private MenuAvailabilityService menuAvailabilityService;

    private ProductionBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductionBatchServiceImpl(
                productionBatchRepository,
                productionBatchInputRepository,
                preparationRecipeItemRepository,
                ingredientRepository,
                userRepository,
                stockMovementService,
                menuAvailabilityService
        );
    }

    @Test
    void createBatch_withScaleFactor_autoPopulatesScaledInputs() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .isActive(true)
                .build();
        PreparationRecipeItem recipeItem = PreparationRecipeItem.builder()
                .id(100L).preparation(prep).inputIngredient(rice)
                .quantityRequired(new BigDecimal("5.000"))
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(preparationRecipeItemRepository.findByPreparationIdWithInputIngredient(10L))
                .thenReturn(List.of(recipeItem));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> {
            ProductionBatch b = inv.getArgument(0);
            b.setId(50L);
            return b;
        });

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .scaleFactor(new BigDecimal("2.000"))
                .build();

        ProductionBatchResponse response = service.createBatch(request);

        assertEquals(ProductionBatchStatus.IN_PROGRESS, response.getStatus());
        assertEquals(new BigDecimal("60.000"), response.getExpectedYield());
        assertEquals(1, response.getInputs().size());
        assertEquals(new BigDecimal("10.000"), response.getInputs().get(0).getActualQuantity());
    }

    @Test
    void createBatch_withExtraIngredientOutsideRecipe_throwsException() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .isActive(true)
                .build();
        PreparationRecipeItem recipeItem = PreparationRecipeItem.builder()
                .id(100L).preparation(prep).inputIngredient(rice)
                .quantityRequired(new BigDecimal("5.000"))
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(preparationRecipeItemRepository.findByPreparationIdWithInputIngredient(10L))
                .thenReturn(List.of(recipeItem));

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .inputs(List.of(
                        BatchInputRequest.builder().ingredientId(1L).actualQuantity(new BigDecimal("5.000")).build(),
                        BatchInputRequest.builder().ingredientId(99L).actualQuantity(new BigDecimal("1.000")).build()
                ))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.createBatch(request));
        assertEquals("INGREDIENT_NOT_IN_RECIPE", ex.getCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void completeBatch_happyPath_locksSortedIdsAndUpdatesStocks() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(new BigDecimal("2.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("20.000"))
                .isActive(true)
                .build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261211-0001")
                .preparation(prep)
                .status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("30.000"))
                .build();
        ProductionBatchInput input = ProductionBatchInput.builder()
                .id(200L).batch(batch).ingredient(rice).actualQuantity(new BigDecimal("5.000")).build();

        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));
        when(productionBatchInputRepository.findIngredientQuantitiesByBatchId(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("5.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L, 10L)))
                .thenReturn(List.of(rice, prep));
        when(productionBatchInputRepository.findByBatchIdWithIngredient(50L))
                .thenReturn(List.of(input));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        var request = CompleteProductionBatchRequest.builder()
                .actualYield(new BigDecimal("28.000"))
                .build();

        ProductionBatchResponse response = service.completeBatch(50L, request);

        assertEquals(ProductionBatchStatus.COMPLETED, response.getStatus());
        assertEquals(new BigDecimal("28.000"), response.getActualYield());
        assertEquals(new BigDecimal("15.000"), rice.getCurrentStock());
        assertEquals(new BigDecimal("30.000"), prep.getCurrentStock());

        ArgumentCaptor<List<Long>> lockOrderCaptor = ArgumentCaptor.forClass(List.class);
        verify(ingredientRepository).findAllByIdInForUpdate(lockOrderCaptor.capture());
        assertEquals(List.of(1L, 10L), lockOrderCaptor.getValue());

        verify(stockMovementService).recordProductionConsumption(eq(rice), eq(new BigDecimal("-5.000")), eq(batch), any());
        verify(stockMovementService).recordProductionOutput(eq(prep), eq(new BigDecimal("28.000")), eq(batch), any());
        verify(menuAvailabilityService).autoPauseMenuItemsWithInsufficientStock(any());
    }

    @Test
    void completeBatch_insufficientInputStock_throwsAndDoesNotMutate() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(BigDecimal.ZERO).isActive(true).build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("2.000")).isActive(true).build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261211-0001")
                .preparation(prep).status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("30.000")).build();

        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));
        when(productionBatchInputRepository.findIngredientQuantitiesByBatchId(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("5.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L, 10L)))
                .thenReturn(List.of(rice, prep));

        var request = CompleteProductionBatchRequest.builder()
                .actualYield(new BigDecimal("28.000"))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.completeBatch(50L, request));
        assertEquals("INSUFFICIENT_STOCK", ex.getCode());
        assertEquals(new BigDecimal("2.000"), rice.getCurrentStock());
        assertEquals(ProductionBatchStatus.IN_PROGRESS, batch.getStatus());
        verifyNoInteractions(stockMovementService);
    }

    @Test
    void completeBatch_alreadyCompleted_throwsBatchAlreadyCompleted() {
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).status(ProductionBatchStatus.COMPLETED).build();
        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.completeBatch(50L, CompleteProductionBatchRequest.builder().actualYield(BigDecimal.TEN).build()));
        assertEquals("BATCH_ALREADY_COMPLETED", ex.getCode());
        verifyNoInteractions(stockMovementService);
    }

    @Test
    void updateAndCancel_completedBatch_areRejected() {
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).status(ProductionBatchStatus.COMPLETED).build();
        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));

        BusinessRuleException updateEx = assertThrows(BusinessRuleException.class,
                () -> service.updateBatch(50L, UpdateProductionBatchRequest.builder().note("test").build()));
        assertEquals("BATCH_NOT_MODIFIABLE", updateEx.getCode());

        BusinessRuleException cancelEx = assertThrows(BusinessRuleException.class,
                () -> service.cancelBatch(50L));
        assertEquals("BATCH_NOT_CANCELLABLE", cancelEx.getCode());
    }

    @Test
    void completeBatch_concurrentDoubleConfirm_onlyOneSucceeds() throws Exception {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm trắng").unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(BigDecimal.ZERO).isActive(true).build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("20.000")).isActive(true).build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261211-CONC")
                .preparation(prep).status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("30.000")).build();
        ProductionBatchInput input = ProductionBatchInput.builder()
                .id(200L).batch(batch).ingredient(rice).actualQuantity(new BigDecimal("5.000")).build();

        ReentrantLock dbRowLock = new ReentrantLock();
        when(productionBatchRepository.findByIdForUpdate(50L)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(batch);
        });
        when(productionBatchInputRepository.findIngredientQuantitiesByBatchId(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("5.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L, 10L)))
                .thenReturn(List.of(rice, prep));
        when(productionBatchInputRepository.findByBatchIdWithIngredient(50L))
                .thenReturn(List.of(input));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger alreadyCompletedCount = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    service.completeBatch(50L, CompleteProductionBatchRequest.builder()
                            .actualYield(new BigDecimal("28.000")).build());
                    successCount.incrementAndGet();
                } catch (BusinessRuleException e) {
                    if ("BATCH_ALREADY_COMPLETED".equals(e.getCode())) {
                        alreadyCompletedCount.incrementAndGet();
                    }
                } finally {
                    if (dbRowLock.isHeldByCurrentThread()) {
                        dbRowLock.unlock();
                    }
                }
                return null;
            }));
        }

        startGate.countDown();
        for (Future<?> f : futures) {
            f.get(5, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(1, successCount.get());
        assertEquals(1, alreadyCompletedCount.get());
        assertEquals(new BigDecimal("15.000"), rice.getCurrentStock());
        assertEquals(new BigDecimal("28.000"), prep.getCurrentStock());
    }
}
