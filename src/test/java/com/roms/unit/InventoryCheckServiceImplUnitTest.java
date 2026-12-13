package com.roms.unit;

import com.roms.dto.request.CreateInventoryCheckRequest;
import com.roms.dto.request.InventoryCheckItemRequest;
import com.roms.dto.response.InventoryCheckResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.InventoryCheck;
import com.roms.entity.User;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.InventoryCheckMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.InventoryCheckItemRepository;
import com.roms.repository.InventoryCheckRepository;
import com.roms.repository.UserRepository;
import com.roms.service.MenuAvailabilityService;
import com.roms.service.StockMovementService;
import com.roms.service.impl.InventoryCheckServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryCheckServiceImplUnitTest {

    @Mock private InventoryCheckRepository inventoryCheckRepository;
    @Mock private InventoryCheckItemRepository inventoryCheckItemRepository;
    @Mock private IngredientRepository ingredientRepository;
    @Mock private UserRepository userRepository;
    @Mock private StockMovementService stockMovementService;
    @Mock private MenuAvailabilityService menuAvailabilityService;

    private InventoryCheckServiceImpl inventoryCheckService;

    @BeforeEach
    void setUp() {
        inventoryCheckService = new InventoryCheckServiceImpl(
                inventoryCheckRepository, inventoryCheckItemRepository, ingredientRepository,
                userRepository, stockMovementService, new InventoryCheckMapper(), menuAvailabilityService
        );
    }

    private Ingredient ing(Long id, String stock) {
        Ingredient i = new Ingredient();
        i.setId(id);
        i.setName("Ing" + id);
        i.setUnit("kg");
        i.setCurrentStock(stock != null ? new BigDecimal(stock) : null);
        return i;
    }

    private InventoryCheckItemRequest itemReq(Long id, String actual) {
        InventoryCheckItemRequest r = new InventoryCheckItemRequest();
        r.setIngredientId(id);
        r.setActualQuantity(new BigDecimal(actual));
        return r;
    }

    @Test
    @DisplayName("UTCID01 (TC-F042-01) - 1 shortage and 1 surplus logs 2 movements and autoPauses only shortage")
    void createInventoryCheck_ShortageAndSurplus_LogsBothAndAutoPausesShortage() {
        User u = new User(); u.setId(1L); u.setUsername("checker");
        Ingredient ing1 = ing(1L, "10");
        Ingredient ing2 = ing(2L, "10");

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(inventoryCheckRepository.save(any(InventoryCheck.class))).thenAnswer(inv -> {
            InventoryCheck c = inv.getArgument(0);
            c.setId(50L);
            return c;
        });
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(ing1));
        when(ingredientRepository.findByIdWithPessimisticLock(2L)).thenReturn(Optional.of(ing2));
        lenient().when(inventoryCheckItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateInventoryCheckRequest req = new CreateInventoryCheckRequest();
        req.setCheckedAt(LocalDateTime.now());
        req.setItems(List.of(itemReq(2L, "13"), itemReq(1L, "8")));

        InventoryCheckResponse res = inventoryCheckService.createInventoryCheck(req, 1L);

        assertThat(res.getId()).isEqualTo(50L);
        assertThat(ing1.getCurrentStock()).isEqualByComparingTo("8");
        assertThat(ing2.getCurrentStock()).isEqualByComparingTo("13");
        verify(stockMovementService, times(2)).recordInventoryAdjustment(any(), any(), any(), any());
        verify(menuAvailabilityService).autoPauseMenuItemsWithInsufficientStock(List.of(1L));
    }

    @Test
    @DisplayName("UTCID02 (TC-F042-02) - Zero diff skips ingredient save, movement, and autoPause")
    void createInventoryCheck_ZeroDiff_SkipsAdjustments() {
        Ingredient ing1 = ing(1L, "10");
        when(inventoryCheckRepository.save(any(InventoryCheck.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(ing1));
        lenient().when(inventoryCheckItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateInventoryCheckRequest req = new CreateInventoryCheckRequest();
        req.setItems(List.of(itemReq(1L, "10")));

        inventoryCheckService.createInventoryCheck(req, null);

        verify(ingredientRepository, never()).save(any());
        verify(stockMovementService, never()).recordInventoryAdjustment(any(), any(), any(), any());
        verify(menuAvailabilityService, never()).autoPauseMenuItemsWithInsufficientStock(any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F042-03) - Missing userId or ingredientId throws ResourceNotFoundException")
    void createInventoryCheck_MissingUserOrIngredient_Throws() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        CreateInventoryCheckRequest req = new CreateInventoryCheckRequest();
        req.setItems(List.of());
        assertThatThrownBy(() -> inventoryCheckService.createInventoryCheck(req, 99L))
                .isInstanceOf(ResourceNotFoundException.class);

        lenient().when(inventoryCheckRepository.save(any(InventoryCheck.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ingredientRepository.findByIdWithPessimisticLock(88L)).thenReturn(Optional.empty());
        req.setItems(List.of(itemReq(88L, "5")));
        assertThatThrownBy(() -> inventoryCheckService.createInventoryCheck(req, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F042-04) - Null userId, checkedAt, and currentStock apply defaults")
    void createInventoryCheck_NullDefaults_Handled() {
        Ingredient ing1 = ing(1L, null);
        when(inventoryCheckRepository.save(any(InventoryCheck.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ingredientRepository.findByIdWithPessimisticLock(1L)).thenReturn(Optional.of(ing1));
        lenient().when(inventoryCheckItemRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateInventoryCheckRequest req = new CreateInventoryCheckRequest();
        req.setItems(List.of(itemReq(1L, "4")));

        InventoryCheckResponse res = inventoryCheckService.createInventoryCheck(req, null);

        assertThat(res.getCheckedAt()).isNotNull();
        assertThat(ing1.getCurrentStock()).isEqualByComparingTo("4");
        verify(stockMovementService).recordInventoryAdjustment(any(), eq(new BigDecimal("4")), any(), contains("Hệ thống"));
    }
}
