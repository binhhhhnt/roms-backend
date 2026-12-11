package com.roms.service.impl;

import com.roms.dto.request.CompleteProductionBatchRequest;
import com.roms.dto.request.CreateProductionBatchRequest;
import com.roms.dto.request.UpdateProductionBatchRequest;
import com.roms.dto.response.ProductionBatchResponse;
import com.roms.entity.Ingredient;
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
    void createBatch_riceCountUnit_deductsInputImmediately() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .currentStock(BigDecimal.ZERO)
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("20.000"))
                .isActive(true)
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(preparationRecipeItemRepository.findInputQuantitiesByPreparationId(10L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("5.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(rice));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> {
            ProductionBatch b = inv.getArgument(0);
            b.setId(50L);
            return b;
        });

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .targetYield(new BigDecimal("18"))
                .build();

        ProductionBatchResponse response = service.createBatch(request);

        assertEquals(ProductionBatchStatus.IN_PROGRESS, response.getStatus());
        assertEquals(new BigDecimal("18"), response.getExpectedYield());
        assertEquals(0, new BigDecimal("17.000").compareTo(rice.getCurrentStock()));
        assertEquals(0, BigDecimal.ZERO.compareTo(prep.getCurrentStock()));
        verify(stockMovementService).recordProductionConsumption(eq(rice), eq(new BigDecimal("-3.000")), any(), any());
        verify(menuAvailabilityService).autoPauseMenuItemsWithInsufficientStock(List.of(1L));
    }

    @Test
    void createBatch_pateMeasurableUnit_reverseCalculatesWithoutPrematureRounding() {
        Ingredient pate = Ingredient.builder()
                .id(11L).name("Pate").unit("kg")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("3.000"))
                .isActive(true)
                .build();
        Ingredient liver = Ingredient.builder().id(1L).name("Gan heo").unit("kg").currentStock(new BigDecimal("10.000")).ingredientType(IngredientType.RAW).isActive(true).build();
        Ingredient pork = Ingredient.builder().id(2L).name("Thịt heo").unit("kg").currentStock(new BigDecimal("10.000")).ingredientType(IngredientType.RAW).isActive(true).build();
        Ingredient butter = Ingredient.builder().id(3L).name("Bơ").unit("kg").currentStock(new BigDecimal("10.000")).ingredientType(IngredientType.RAW).isActive(true).build();
        Ingredient milk = Ingredient.builder().id(4L).name("Sữa tươi").unit("lít").currentStock(new BigDecimal("10.000")).ingredientType(IngredientType.RAW).isActive(true).build();

        when(ingredientRepository.findById(11L)).thenReturn(Optional.of(pate));
        when(preparationRecipeItemRepository.findInputQuantitiesByPreparationId(11L))
                .thenReturn(List.<Object[]>of(
                        new Object[]{1L, new BigDecimal("2.000")},
                        new Object[]{2L, new BigDecimal("1.000")},
                        new Object[]{3L, new BigDecimal("0.300")},
                        new Object[]{4L, new BigDecimal("0.500")}
                ));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L, 2L, 3L, 4L)))
                .thenReturn(List.of(liver, pork, butter, milk));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> {
            ProductionBatch b = inv.getArgument(0);
            b.setId(51L);
            return b;
        });

        var request = CreateProductionBatchRequest.builder()
                .preparationId(11L)
                .targetYield(new BigDecimal("5"))
                .build();

        ProductionBatchResponse response = service.createBatch(request);

        assertEquals(new BigDecimal("5.000"), response.getExpectedYield());
        assertEquals(4, response.getInputs().size());
        assertEquals(new BigDecimal("3.333"), response.getInputs().get(0).getActualQuantity());
        assertEquals(new BigDecimal("1.667"), response.getInputs().get(1).getActualQuantity());
        assertEquals(new BigDecimal("0.500"), response.getInputs().get(2).getActualQuantity());
        assertEquals(new BigDecimal("0.833"), response.getInputs().get(3).getActualQuantity());
        assertEquals(0, new BigDecimal("6.667").compareTo(liver.getCurrentStock()));
    }

    @Test
    void createBatch_insufficientInputStock_throwsImmediatelyWithoutSavingBatch() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("2.000"))
                .isActive(true)
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(preparationRecipeItemRepository.findInputQuantitiesByPreparationId(10L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("5.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(rice));

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .targetYield(new BigDecimal("18"))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.createBatch(request));
        assertEquals("INSUFFICIENT_STOCK", ex.getCode());
        assertEquals(0, new BigDecimal("2.000").compareTo(rice.getCurrentStock()));
        verify(productionBatchRepository, never()).save(any());
        verifyNoInteractions(stockMovementService);
    }

    @Test
    void createBatch_decimalForCountUnit_throwsIntegerYieldRequired() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();
        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .targetYield(new BigDecimal("18.5"))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.createBatch(request));
        assertEquals("INTEGER_YIELD_REQUIRED", ex.getCode());
    }

    @Test
    void createBatch_tinyTargetCausingZeroInput_throwsInputQuantityTooSmall() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .expectedYield(new BigDecimal("30.000"))
                .isActive(true)
                .build();

        when(ingredientRepository.findById(10L)).thenReturn(Optional.of(prep));
        when(preparationRecipeItemRepository.findInputQuantitiesByPreparationId(10L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("0.005")}));

        var request = CreateProductionBatchRequest.builder()
                .preparationId(10L)
                .targetYield(BigDecimal.ONE)
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.createBatch(request));
        assertEquals("INPUT_QUANTITY_TOO_SMALL", ex.getCode());
    }

    @Test
    void completeBatch_addsPreparationOutputOnly() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(new BigDecimal("2.000"))
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("17.000"))
                .isActive(true)
                .build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261212-0001")
                .preparation(prep)
                .status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("18"))
                .build();
        ProductionBatchInput input = ProductionBatchInput.builder()
                .id(200L).batch(batch).ingredient(rice).actualQuantity(new BigDecimal("3.000")).build();

        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));
        when(ingredientRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(prep));
        when(productionBatchInputRepository.findByBatchIdWithIngredient(50L)).thenReturn(List.of(input));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductionBatchResponse response = service.completeBatch(50L, CompleteProductionBatchRequest.builder().build());

        assertEquals(ProductionBatchStatus.COMPLETED, response.getStatus());
        assertEquals(0, new BigDecimal("20.000").compareTo(prep.getCurrentStock()));
        assertEquals(0, new BigDecimal("17.000").compareTo(rice.getCurrentStock()));
        verify(stockMovementService).recordProductionOutput(eq(prep), eq(new BigDecimal("18")), eq(batch), any());
        verify(stockMovementService, never()).recordProductionConsumption(any(), any(), any(), any());
    }

    @Test
    void cancelBatch_refundsDeductedInputsAndMarksCancelled() {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(BigDecimal.ZERO)
                .isActive(true)
                .build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("17.000"))
                .isActive(true)
                .build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261212-0001")
                .preparation(prep)
                .status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("18"))
                .build();
        ProductionBatchInput input = ProductionBatchInput.builder()
                .id(200L).batch(batch).ingredient(rice).actualQuantity(new BigDecimal("3.000")).build();

        when(productionBatchRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(batch));
        when(productionBatchInputRepository.findIngredientQuantitiesByBatchId(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("3.000")}));
        when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(rice));
        when(productionBatchInputRepository.findByBatchIdWithIngredient(50L)).thenReturn(List.of(input));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductionBatchResponse response = service.cancelBatch(50L);

        assertEquals(ProductionBatchStatus.CANCELLED, response.getStatus());
        assertEquals(0, new BigDecimal("20.000").compareTo(rice.getCurrentStock()));
        verify(stockMovementService).recordProductionConsumption(
                eq(rice), eq(new BigDecimal("3.000")), eq(batch), contains("Hoàn kho"));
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
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(BigDecimal.ZERO).isActive(true).build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261212-CONC")
                .preparation(prep).status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("18")).build();

        ReentrantLock dbRowLock = new ReentrantLock();
        when(productionBatchRepository.findByIdForUpdate(50L)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(batch);
        });
        when(ingredientRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(prep));
        when(productionBatchInputRepository.findByBatchIdWithIngredient(50L)).thenReturn(List.of());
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
                    service.completeBatch(50L, CompleteProductionBatchRequest.builder().build());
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
        assertEquals(0, new BigDecimal("18").compareTo(prep.getCurrentStock()));
    }

    @Test
    void completeAndCancel_concurrentRace_onlyOneTransitionSucceeds() throws Exception {
        Ingredient prep = Ingredient.builder()
                .id(10L).name("Cơm chín").unit("bát")
                .ingredientType(IngredientType.PREPARATION)
                .currentStock(BigDecimal.ZERO).isActive(true).build();
        Ingredient rice = Ingredient.builder()
                .id(1L).name("Gạo ST25").unit("kg")
                .ingredientType(IngredientType.RAW)
                .currentStock(new BigDecimal("17.000")).isActive(true).build();
        ProductionBatch batch = ProductionBatch.builder()
                .id(50L).batchCode("PB-20261212-RACE")
                .preparation(prep).status(ProductionBatchStatus.IN_PROGRESS)
                .expectedYield(new BigDecimal("18")).build();
        ProductionBatchInput input = ProductionBatchInput.builder()
                .id(200L).batch(batch).ingredient(rice).actualQuantity(new BigDecimal("3.000")).build();

        ReentrantLock dbRowLock = new ReentrantLock();
        when(productionBatchRepository.findByIdForUpdate(50L)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(batch);
        });
        lenient().when(ingredientRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(prep));
        lenient().when(productionBatchInputRepository.findIngredientQuantitiesByBatchId(50L))
                .thenReturn(List.<Object[]>of(new Object[]{1L, new BigDecimal("3.000")}));
        lenient().when(ingredientRepository.findAllByIdInForUpdate(List.of(1L))).thenReturn(List.of(rice));
        lenient().when(productionBatchInputRepository.findByBatchIdWithIngredient(50L)).thenReturn(List.of(input));
        when(productionBatchRepository.save(any(ProductionBatch.class))).thenAnswer(inv -> inv.getArgument(0));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger blockedCount = new AtomicInteger();

        Future<?> f1 = pool.submit(() -> {
            startGate.await();
            try {
                service.completeBatch(50L, CompleteProductionBatchRequest.builder().build());
                successCount.incrementAndGet();
            } catch (BusinessRuleException e) {
                if ("BATCH_CANCELLED".equals(e.getCode())) {
                    blockedCount.incrementAndGet();
                }
            } finally {
                if (dbRowLock.isHeldByCurrentThread()) {
                    dbRowLock.unlock();
                }
            }
            return null;
        });

        Future<?> f2 = pool.submit(() -> {
            startGate.await();
            try {
                service.cancelBatch(50L);
                successCount.incrementAndGet();
            } catch (BusinessRuleException e) {
                if ("BATCH_NOT_CANCELLABLE".equals(e.getCode())) {
                    blockedCount.incrementAndGet();
                }
            } finally {
                if (dbRowLock.isHeldByCurrentThread()) {
                    dbRowLock.unlock();
                }
            }
            return null;
        });

        startGate.countDown();
        f1.get(5, TimeUnit.SECONDS);
        f2.get(5, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, successCount.get());
        assertEquals(1, blockedCount.get());
        // Either COMPLETED (prep=18, rice=17) or CANCELLED (prep=0, rice=20), never both!
        if (batch.getStatus() == ProductionBatchStatus.COMPLETED) {
            assertEquals(0, new BigDecimal("18").compareTo(prep.getCurrentStock()));
            assertEquals(0, new BigDecimal("17.000").compareTo(rice.getCurrentStock()));
        } else {
            assertEquals(ProductionBatchStatus.CANCELLED, batch.getStatus());
            assertEquals(0, BigDecimal.ZERO.compareTo(prep.getCurrentStock()));
            assertEquals(0, new BigDecimal("20.000").compareTo(rice.getCurrentStock()));
        }
    }
}
