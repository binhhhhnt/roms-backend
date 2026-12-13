package com.roms.unit;

import com.roms.dto.request.CreateTableRequest;
import com.roms.dto.request.UpdateTableStatusRequest;
import com.roms.dto.response.TableResponse;
import com.roms.entity.Area;
import com.roms.entity.RestaurantTable;
import com.roms.enums.ServiceSessionStatus;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.TableMapper;
import com.roms.repository.AreaRepository;
import com.roms.repository.RestaurantTableRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.service.impl.TableServiceImpl;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TableServiceImplUnitTest {

    @Mock private RestaurantTableRepository tableRepository;
    @Mock private AreaRepository areaRepository;
    @Mock private ServiceSessionRepository sessionRepository;

    private TableServiceImpl tableService;

    @BeforeEach
    void setUp() {
        tableService = new TableServiceImpl(tableRepository, areaRepository, sessionRepository, new TableMapper());
    }

    @Test
    @DisplayName("UTCID01 (TC-F015-01) - Create table in active area trims tableCode and sets active")
    void createTable_Valid_TrimsAndSaves() {
        Area area = new Area(); area.setId(1L); area.setIsActive(true);
        CreateTableRequest req = CreateTableRequest.builder().tableCode(" T-01 ").capacity(4).areaId(1L).build();
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.existsByTableCode("T-01")).thenReturn(false);
        when(tableRepository.save(any(RestaurantTable.class))).thenAnswer(inv -> inv.getArgument(0));

        TableResponse res = tableService.createTable(req);

        assertThat(res.getTableCode()).isEqualTo("T-01");
        assertThat(res.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("UTCID02 (TC-F015-02) - Create table with missing area throws ResourceNotFoundException")
    void createTable_MissingArea_Throws() {
        when(areaRepository.findByIdForUpdate(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> tableService.createTable(
                CreateTableRequest.builder().tableCode("T-01").capacity(4).areaId(9L).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F015-03) - Create table in inactive area throws AREA_INACTIVE")
    void createTable_InactiveArea_Throws() {
        Area area = new Area(); area.setId(1L); area.setIsActive(false);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        assertThatThrownBy(() -> tableService.createTable(
                CreateTableRequest.builder().tableCode("T-01").capacity(4).areaId(1L).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("AREA_INACTIVE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F015-04) - Create table with duplicate code throws DUPLICATE_TABLE_CODE")
    void createTable_DuplicateCode_Throws() {
        Area area = new Area(); area.setId(1L); area.setIsActive(true);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.existsByTableCode("T-01")).thenReturn(true);

        assertThatThrownBy(() -> tableService.createTable(
                CreateTableRequest.builder().tableCode("T-01").capacity(4).areaId(1L).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("DUPLICATE_TABLE_CODE");
    }

    @Test
    @DisplayName("UTCID05 (TC-F015-05) - Case-differing tableCode passes existsByTableCode (NEED CONFIRMATION)")
    void createTable_LowerCaseCode_Allowed() {
        Area area = new Area(); area.setId(1L); area.setIsActive(true);
        when(areaRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(area));
        when(tableRepository.existsByTableCode("t-01")).thenReturn(false);
        when(tableRepository.save(any(RestaurantTable.class))).thenAnswer(inv -> inv.getArgument(0));

        TableResponse res = tableService.createTable(
                CreateTableRequest.builder().tableCode("t-01").capacity(4).areaId(1L).build());

        assertThat(res.getTableCode()).isEqualTo("t-01");
    }

    @Test
    @DisplayName("UTCID01 (TC-F016-01) - Deactivate table with no active session succeeds")
    void updateTableStatus_DeactivateFree_Succeeds() {
        RestaurantTable table = new RestaurantTable(); table.setId(1L); table.setIsActive(true);
        when(tableRepository.findById(1L)).thenReturn(Optional.of(table));
        when(sessionRepository.existsByTableIdAndStatus(1L, ServiceSessionStatus.ACTIVE)).thenReturn(false);
        when(tableRepository.save(any(RestaurantTable.class))).thenAnswer(inv -> inv.getArgument(0));

        TableResponse res = tableService.updateTableStatus(1L, UpdateTableStatusRequest.builder().isActive(false).build());

        assertThat(res.getIsActive()).isFalse();
    }

    @Test
    @DisplayName("UTCID02 (TC-F016-02) - Activate table skips active-session check")
    void updateTableStatus_Activate_SkipsSessionCheck() {
        RestaurantTable table = new RestaurantTable(); table.setId(1L); table.setIsActive(false);
        when(tableRepository.findById(1L)).thenReturn(Optional.of(table));
        when(tableRepository.save(any(RestaurantTable.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sessionRepository.findByTableIdAndStatus(1L, ServiceSessionStatus.ACTIVE)).thenReturn(Optional.empty());

        TableResponse res = tableService.updateTableStatus(1L, UpdateTableStatusRequest.builder().isActive(true).build());

        assertThat(res.getIsActive()).isTrue();
        verify(sessionRepository, never()).existsByTableIdAndStatus(any(), any());
    }

    @Test
    @DisplayName("UTCID03 (TC-F016-03) - Missing table throws ResourceNotFoundException")
    void updateTableStatus_NotFound_Throws() {
        when(tableRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> tableService.updateTableStatus(99L, UpdateTableStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F016-04) - Deactivate table with ACTIVE session throws TABLE_HAS_ACTIVE_SESSION")
    void updateTableStatus_ActiveSession_Throws() {
        RestaurantTable table = new RestaurantTable(); table.setId(1L);
        when(tableRepository.findById(1L)).thenReturn(Optional.of(table));
        when(sessionRepository.existsByTableIdAndStatus(1L, ServiceSessionStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> tableService.updateTableStatus(1L, UpdateTableStatusRequest.builder().isActive(false).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_HAS_ACTIVE_SESSION");
    }

    @Test
    @DisplayName("UTCID05 (TC-F016-05) - Null isActive sets null on table (NEED CONFIRMATION)")
    void updateTableStatus_NullIsActive_SetsNull() {
        RestaurantTable table = new RestaurantTable(); table.setId(1L); table.setIsActive(true);
        when(tableRepository.findById(1L)).thenReturn(Optional.of(table));
        when(tableRepository.save(any(RestaurantTable.class))).thenAnswer(inv -> inv.getArgument(0));

        TableResponse res = tableService.updateTableStatus(1L, UpdateTableStatusRequest.builder().isActive(null).build());

        assertThat(res.getIsActive()).isNull();
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID06 (TC-F015-06) - CreateTableRequest missing required fields fail @NotBlank/@NotNull")
    void createTable_MissingRequiredDtoFields_Violations() {
        CreateTableRequest req = CreateTableRequest.builder().tableCode("   ").capacity(null).areaId(null).build();
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("tableCode", "capacity", "areaId");
    }

    @Test
    @DisplayName("UTCID07 (TC-F015-07) - CreateTableRequest tableCode max (20) passes and max+1 (21) fails")
    void createTable_TableCodeMaxBoundary() {
        var v = dtoValidator();
        CreateTableRequest req = CreateTableRequest.builder().tableCode("T".repeat(20)).capacity(2).areaId(1L).build();
        assertThat(v.validate(req)).isEmpty();
        req.setTableCode("T".repeat(21));
        assertThat(v.validate(req)).hasSize(1);
    }

    @Test
    @DisplayName("UTCID08 (TC-F015-08) - CreateTableRequest capacity min-1 (0) fails and min (1) passes")
    void createTable_CapacityMinBoundary() {
        var v = dtoValidator();
        CreateTableRequest req = CreateTableRequest.builder().tableCode("T01").capacity(0).areaId(1L).build();
        assertThat(v.validate(req)).hasSize(1);
        req.setCapacity(1);
        assertThat(v.validate(req)).isEmpty();
    }

    @Test
    @DisplayName("UTCID09 (TC-F015-09) - CreateTableRequest negative capacity fails @Min(1)")
    void createTable_NegativeCapacity_Fails() {
        CreateTableRequest req = CreateTableRequest.builder().tableCode("T01").capacity(-5).areaId(1L).build();
        assertThat(dtoValidator().validate(req)).hasSize(1);
    }
}
