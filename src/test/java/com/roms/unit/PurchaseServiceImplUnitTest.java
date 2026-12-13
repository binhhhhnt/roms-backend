package com.roms.unit;

import com.roms.dto.request.CreatePurchaseRequest;
import com.roms.dto.request.PurchaseItemRequest;
import com.roms.dto.request.UpdatePurchaseItemRequest;
import com.roms.dto.response.PurchaseDetailResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.Purchase;
import com.roms.entity.PurchaseItem;
import com.roms.entity.User;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.PurchaseMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PurchaseItemRepository;
import com.roms.repository.PurchaseRepository;
import com.roms.repository.UserRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.StockMovementService;
import com.roms.service.impl.PurchaseServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceImplUnitTest {

    @Mock private PurchaseRepository purchaseRepository;
    @Mock private PurchaseItemRepository purchaseItemRepository;
    @Mock private IngredientRepository ingredientRepository;
    @Mock private UserRepository userRepository;
    @Mock private StockMovementService stockMovementService;

    private PurchaseServiceImpl purchaseService;

    @BeforeEach
    void setUp() {
        purchaseService = new PurchaseServiceImpl(
                purchaseRepository, purchaseItemRepository, ingredientRepository,
                userRepository, stockMovementService, new PurchaseMapper()
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Ingredient ing(Long id, String stock, boolean active) {
        Ingredient i = new Ingredient();
        i.setId(id);
        i.setName("Ing" + id);
        i.setUnit("kg");
        i.setCurrentStock(stock != null ? new BigDecimal(stock) : null);
        i.setIsActive(active);
        return i;
    }

    private PurchaseItemRequest itemReq(Long ingId, String qty, String price) {
        PurchaseItemRequest r = new PurchaseItemRequest();
        r.setIngredientId(ingId);
        r.setQuantity(new BigDecimal(qty));
        r.setUnitPrice(new BigDecimal(price));
        return r;
    }

    // ==================== UT-F040: createPurchase ====================

    @Test
    @DisplayName("UTCID01 (TC-F040-01) - Valid userId and 2 active items locks ASC and records movements")
    void createPurchase_ValidTwoItems_LocksAscAndComputesTotal() {
        User u = new User(); u.setId(1L); u.setUsername("buyer");
        Ingredient ing5 = ing(5L, "10.000", true);
        Ingredient ing2 = ing(2L, "5.000", true);

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing2));
        when(ingredientRepository.findByIdWithPessimisticLock(5L)).thenReturn(Optional.of(ing5));
        lenient().when(purchaseItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseItemRepository.save(any(PurchaseItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreatePurchaseRequest req = new CreatePurchaseRequest();
        req.setPurchaseDate(LocalDate.now());
        req.setItems(List.of(itemReq(5L, "2", "100"), itemReq(2L, "3", "50")));

        PurchaseDetailResponse res = purchaseService.createPurchase(req, 1L);

        InOrder inOrder = inOrder(ingredientRepository);
        inOrder.verify(ingredientRepository).findByIdWithPessimisticLock(2L);
        inOrder.verify(ingredientRepository).findByIdWithPessimisticLock(5L);
        assertThat(res.getTotalAmount()).isEqualByComparingTo("350");
        assertThat(ing2.getCurrentStock()).isEqualByComparingTo("8.000");
        assertThat(ing5.getCurrentStock()).isEqualByComparingTo("12.000");
        verify(stockMovementService, times(2)).recordPurchase(any(), any(), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F040-02) - Null userId skips userRepository and uses 'Hệ thống' note")
    void createPurchase_NullUserId_SystemPurchase() {
        Ingredient ing = ing(1L, "5.000", true);
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(101L);
            return p;
        });
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(ing));
        lenient().when(purchaseItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseItemRepository.save(any(PurchaseItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreatePurchaseRequest req = new CreatePurchaseRequest();
        req.setPurchaseDate(LocalDate.now());
        req.setItems(List.of(itemReq(1L, "1", "100")));

        PurchaseDetailResponse res = purchaseService.createPurchase(req, null);

        verify(userRepository, never()).findById(any());
        verify(stockMovementService).recordPurchase(any(), any(), any(), contains("Hệ thống"));
        assertThat(res.getTotalAmount()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("UTCID03 (TC-F040-03) - Inactive ingredient throws INGREDIENT_INACTIVE")
    void createPurchase_InactiveIngredient_Throws() {
        Ingredient inactive = ing(1L, "5.000", false);
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(inactive));

        CreatePurchaseRequest req = new CreatePurchaseRequest();
        req.setPurchaseDate(LocalDate.now());
        req.setItems(List.of(itemReq(1L, "1", "100")));

        assertThatThrownBy(() -> purchaseService.createPurchase(req, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INGREDIENT_INACTIVE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F040-04) - Null currentStock treated as 0 and empty items yields totalAmount=0")
    void createPurchase_NullCurrentStockAndEmptyItems_Handled() {
        Ingredient ingNull = ing(1L, null, true);
        when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> {
            Purchase p = inv.getArgument(0);
            p.setId(102L);
            return p;
        });
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(ingNull));
        lenient().when(purchaseItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(purchaseItemRepository.save(any(PurchaseItem.class))).thenAnswer(inv -> inv.getArgument(0));

        CreatePurchaseRequest req = new CreatePurchaseRequest();
        req.setPurchaseDate(LocalDate.now());
        req.setItems(List.of(itemReq(1L, "4", "10")));

        purchaseService.createPurchase(req, null);
        assertThat(ingNull.getCurrentStock()).isEqualByComparingTo("4");

        req.setItems(List.of());
        PurchaseDetailResponse emptyRes = purchaseService.createPurchase(req, null);
        assertThat(emptyRes.getTotalAmount()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("UTCID05 (TC-F040-05) - Missing userId or ingredientId throws ResourceNotFoundException")
    void createPurchase_MissingUserOrIngredient_ThrowsNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        CreatePurchaseRequest req = new CreatePurchaseRequest();
        req.setPurchaseDate(LocalDate.now());
        req.setItems(List.of());

        assertThatThrownBy(() -> purchaseService.createPurchase(req, 99L))
                .isInstanceOf(ResourceNotFoundException.class);

        lenient().when(purchaseRepository.save(any(Purchase.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ingredientRepository.findByIdWithPessimisticLock(88L)).thenReturn(Optional.empty());
        req.setItems(List.of(itemReq(88L, "1", "10")));

        assertThatThrownBy(() -> purchaseService.createPurchase(req, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ==================== UT-F041: correctPurchaseItem ====================

    private void mockAuth() {
        UserPrincipal p = new UserPrincipal(1L, "owner", "Password@123", "Owner", UserRole.OWNER, null, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    @DisplayName("UTCID01 (TC-F041-01) - Increase qty 10->15 and update unitPrice records movement")
    void correctPurchaseItem_IncreaseQty_UpdatesStockTotalAndLogs() {
        mockAuth();
        Purchase purchase = new Purchase(); purchase.setId(1L); purchase.setTotalAmount(new BigDecimal("1000"));
        Ingredient ing = ing(2L, "20", true);
        PurchaseItem pi = PurchaseItem.builder().id(10L).purchase(purchase).ingredient(ing).quantity(new BigDecimal("10")).unitPrice(new BigDecimal("100")).subtotal(new BigDecimal("1000")).build();

        when(purchaseRepository.findById(1L)).thenReturn(Optional.of(purchase));
        when(purchaseItemRepository.findByIdAndPurchaseId(10L, 1L)).thenReturn(Optional.of(pi));
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing));
        when(purchaseItemRepository.findByPurchaseIdOrderByIdAsc(1L)).thenReturn(List.of(pi));

        UpdatePurchaseItemRequest req = new UpdatePurchaseItemRequest();
        req.setQuantity(new BigDecimal("15"));
        req.setUnitPrice(new BigDecimal("120"));

        PurchaseDetailResponse res = purchaseService.correctPurchaseItem(1L, 10L, req);

        assertThat(ing.getCurrentStock()).isEqualByComparingTo("25");
        assertThat(res.getTotalAmount()).isEqualByComparingTo("1800");
        verify(stockMovementService).recordPurchase(any(), eq(new BigDecimal("5")), any(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F041-02) - Price-only change skips recordPurchase")
    void correctPurchaseItem_ZeroDeltaQty_SkipsRecordPurchase() {
        mockAuth();
        Purchase purchase = new Purchase(); purchase.setId(1L); purchase.setTotalAmount(new BigDecimal("1000"));
        Ingredient ing = ing(2L, "20", true);
        PurchaseItem pi = PurchaseItem.builder().id(10L).purchase(purchase).ingredient(ing).quantity(new BigDecimal("10")).unitPrice(new BigDecimal("100")).subtotal(new BigDecimal("1000")).build();

        when(purchaseRepository.findById(1L)).thenReturn(Optional.of(purchase));
        when(purchaseItemRepository.findByIdAndPurchaseId(10L, 1L)).thenReturn(Optional.of(pi));
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing));
        when(purchaseItemRepository.findByPurchaseIdOrderByIdAsc(1L)).thenReturn(List.of(pi));

        UpdatePurchaseItemRequest req = new UpdatePurchaseItemRequest();
        req.setQuantity(new BigDecimal("10"));
        req.setUnitPrice(new BigDecimal("150"));

        PurchaseDetailResponse res = purchaseService.correctPurchaseItem(1L, 10L, req);

        assertThat(res.getTotalAmount()).isEqualByComparingTo("1500");
        verify(stockMovementService, never()).recordPurchase(any(), any(), any(), any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F041-03) - Decreasing qty below currentStock throws INSUFFICIENT_STOCK")
    void correctPurchaseItem_NegativeResultingStock_Throws() {
        mockAuth();
        Purchase purchase = new Purchase(); purchase.setId(1L);
        Ingredient ing = ing(2L, "4", true);
        PurchaseItem pi = PurchaseItem.builder().id(10L).purchase(purchase).ingredient(ing).quantity(new BigDecimal("10")).unitPrice(new BigDecimal("100")).build();

        when(purchaseRepository.findById(1L)).thenReturn(Optional.of(purchase));
        when(purchaseItemRepository.findByIdAndPurchaseId(10L, 1L)).thenReturn(Optional.of(pi));
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing));

        UpdatePurchaseItemRequest req = new UpdatePurchaseItemRequest();
        req.setQuantity(new BigDecimal("5"));
        req.setUnitPrice(new BigDecimal("100"));

        assertThatThrownBy(() -> purchaseService.correctPurchaseItem(1L, 10L, req))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INSUFFICIENT_STOCK");
    }

    @Test
    @DisplayName("UTCID04 (TC-F041-04) - Exact reduction to zero allowed and logs -5 movement")
    void correctPurchaseItem_ExactReductionToZero_Allowed() {
        mockAuth();
        Purchase purchase = new Purchase(); purchase.setId(1L); purchase.setTotalAmount(new BigDecimal("1000"));
        Ingredient ing = ing(2L, "5", true);
        PurchaseItem pi = PurchaseItem.builder().id(10L).purchase(purchase).ingredient(ing).quantity(new BigDecimal("10")).unitPrice(new BigDecimal("100")).subtotal(new BigDecimal("1000")).build();

        when(purchaseRepository.findById(1L)).thenReturn(Optional.of(purchase));
        when(purchaseItemRepository.findByIdAndPurchaseId(10L, 1L)).thenReturn(Optional.of(pi));
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing));
        when(purchaseItemRepository.findByPurchaseIdOrderByIdAsc(1L)).thenReturn(List.of(pi));

        UpdatePurchaseItemRequest req = new UpdatePurchaseItemRequest();
        req.setQuantity(new BigDecimal("5"));
        req.setUnitPrice(new BigDecimal("100"));

        purchaseService.correctPurchaseItem(1L, 10L, req);

        assertThat(ing.getCurrentStock()).isEqualByComparingTo("0");
        verify(stockMovementService).recordPurchase(any(), eq(new BigDecimal("-5")), any(), any());
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID06 (TC-F040-06) - CreatePurchaseRequest null purchaseDate and empty items fail")
    void createPurchase_MissingRequiredDtoFields_Fail() {
        CreatePurchaseRequest pur = CreatePurchaseRequest.builder().purchaseDate(null).items(List.of()).build();
        assertThat(dtoValidator().validate(pur)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("purchaseDate", "items");
    }

    @Test
    @DisplayName("UTCID07 (TC-F040-07) - PurchaseItemRequest quantity 0.000 fails and 0.001 passes")
    void createPurchase_QuantityMinBoundary() {
        var v = dtoValidator();
        CreatePurchaseRequest pur = CreatePurchaseRequest.builder()
                .purchaseDate(LocalDate.now())
                .items(List.of(PurchaseItemRequest.builder().ingredientId(1L).quantity(new BigDecimal("0.000")).unitPrice(BigDecimal.ZERO).build()))
                .build();
        assertThat(v.validate(pur)).hasSize(1);
        pur.getItems().get(0).setQuantity(new BigDecimal("0.001"));
        assertThat(v.validate(pur)).isEmpty();
    }

    @Test
    @DisplayName("UTCID08 (TC-F040-08) - CreatePurchaseRequest note max+1 (256) and negative unitPrice fail")
    void createPurchase_NoteMaxPlus1AndNegativePrice_Fail() {
        CreatePurchaseRequest pur = CreatePurchaseRequest.builder()
                .purchaseDate(LocalDate.now()).note("n".repeat(256))
                .items(List.of(PurchaseItemRequest.builder().ingredientId(1L).quantity(BigDecimal.ONE).unitPrice(new BigDecimal("-1")).build()))
                .build();
        assertThat(dtoValidator().validate(pur)).hasSize(2);
    }
}
