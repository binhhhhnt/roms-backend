package com.roms.service.impl;

import com.roms.dto.request.CreatePurchaseRequest;
import com.roms.dto.request.PurchaseItemRequest;
import com.roms.entity.Ingredient;
import com.roms.entity.Purchase;
import com.roms.enums.IngredientType;
import com.roms.exception.BusinessRuleException;
import com.roms.mapper.PurchaseMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PurchaseItemRepository;
import com.roms.repository.PurchaseRepository;
import com.roms.repository.UserRepository;
import com.roms.service.StockMovementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseServicePreparationGuardTest {

    @Mock
    private PurchaseRepository purchaseRepository;
    @Mock
    private PurchaseItemRepository purchaseItemRepository;
    @Mock
    private IngredientRepository ingredientRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StockMovementService stockMovementService;
    @Mock
    private PurchaseMapper purchaseMapper;

    @InjectMocks
    private PurchaseServiceImpl purchaseService;

    @Test
    void createPurchase_forPreparation_throwsBusinessRuleException() {
        Ingredient prep = Ingredient.builder()
                .id(10L)
                .name("Cơm trắng")
                .unit("suất")
                .ingredientType(IngredientType.PREPARATION)
                .isActive(true)
                .build();

        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });
        when(ingredientRepository.findByIdWithPessimisticLock(10L)).thenReturn(Optional.of(prep));

        CreatePurchaseRequest request = CreatePurchaseRequest.builder()
                .purchaseDate(LocalDate.now())
                .items(List.of(PurchaseItemRequest.builder()
                        .ingredientId(10L)
                        .quantity(new BigDecimal("10.000"))
                        .unitPrice(new BigDecimal("5000"))
                        .build()))
                .build();

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> purchaseService.createPurchase(request, null));
        assertEquals("PREPARATION_CANNOT_BE_PURCHASED", ex.getCode());
    }
}
