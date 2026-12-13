package com.roms.unit;

import com.roms.dto.request.UpdateAreaStatusRequest;
import com.roms.dto.response.AreaResponse;
import com.roms.entity.Area;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.AreaRepository;
import com.roms.repository.RestaurantTableRepository;
import com.roms.service.impl.AreaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AreaServiceImplUnitTest {

    @Mock private AreaRepository areaRepository;
    @Mock private RestaurantTableRepository tableRepository;
    private AreaServiceImpl areaService;

    @BeforeEach
    void setUp() {
        areaService = new AreaServiceImpl(areaRepository, tableRepository);
    }

    @Test
    @DisplayName("UTCID01 (TC-F014-01) - Deactivate area with 0 active tables succeeds")
    void updateAreaStatus_DeactivateNoActiveTables_Succeeds() {
        Area area = new Area(); area.setId(1L); area.setName("Floor 1"); area.setIsActive(true);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.countByAreaIdAndIsActiveTrue(1L)).thenReturn(0L);
        when(areaRepository.save(any(Area.class))).thenAnswer(inv -> inv.getArgument(0));

        AreaResponse res = areaService.updateAreaStatus(1L, UpdateAreaStatusRequest.builder().isActive(false).build());
        assertThat(res.getIsActive()).isFalse();
    }

    @Test
    @DisplayName("UTCID02 (TC-F014-02) - Activate area succeeds regardless of active tables")
    void updateAreaStatus_Activate_Succeeds() {
        Area area = new Area(); area.setId(1L); area.setIsActive(false);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.countByAreaIdAndIsActiveTrue(1L)).thenReturn(3L);
        when(areaRepository.save(any(Area.class))).thenAnswer(inv -> inv.getArgument(0));

        AreaResponse res = areaService.updateAreaStatus(1L, UpdateAreaStatusRequest.builder().isActive(true).build());
        assertThat(res.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("UTCID03 (TC-F014-03) - Missing area throws ResourceNotFoundException")
    void updateAreaStatus_NotFound_Throws() {
        when(areaRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> areaService.updateAreaStatus(99L, UpdateAreaStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F014-04) - Boundary: Deactivate area with 1 active table throws AREA_HAS_ACTIVE_TABLES")
    void updateAreaStatus_DeactivateWith1ActiveTable_Throws() {
        Area area = new Area(); area.setId(1L); area.setIsActive(true);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.countByAreaIdAndIsActiveTrue(1L)).thenReturn(1L);

        assertThatThrownBy(() -> areaService.updateAreaStatus(1L, UpdateAreaStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("AREA_HAS_ACTIVE_TABLES");
    }

    @Test
    @DisplayName("UTCID05 (TC-F014-05) - Null isActive sets null on area (NEED CONFIRMATION)")
    void updateAreaStatus_NullIsActive_SetsNull() {
        Area area = new Area(); area.setId(1L); area.setIsActive(true);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.countByAreaIdAndIsActiveTrue(1L)).thenReturn(0L);
        when(areaRepository.save(any(Area.class))).thenAnswer(inv -> inv.getArgument(0));

        AreaResponse res = areaService.updateAreaStatus(1L, UpdateAreaStatusRequest.builder().isActive(null).build());
        assertThat(res.getIsActive()).isNull();
    }
}
