package com.roms.unit;

import com.roms.dto.response.TableResponse;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.enums.ServiceSessionStatus;
import com.roms.enums.StockStatus;
import com.roms.mapper.IngredientMapper;
import com.roms.mapper.TableMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MapperStatusHelpersUnitTest {

    private final IngredientMapper ingredientMapper = new IngredientMapper();
    private final TableMapper tableMapper = new TableMapper();

    @Test
    @DisplayName("UTCID01 (TC-F054-01) - computeStockStatus classifies NORMAL, LOW, OUT_OF_STOCK")
    void computeStockStatus_ClassifiesLevels() {
        assertThat(ingredientMapper.computeStockStatus(new BigDecimal("10"), new BigDecimal("5"))).isEqualTo(StockStatus.NORMAL);
        assertThat(ingredientMapper.computeStockStatus(new BigDecimal("3"), new BigDecimal("5"))).isEqualTo(StockStatus.LOW);
        assertThat(ingredientMapper.computeStockStatus(BigDecimal.ZERO, new BigDecimal("5"))).isEqualTo(StockStatus.OUT_OF_STOCK);
    }

    @Test
    @DisplayName("UTCID02 (TC-F054-02) - computeStockStatus boundary currentStock == minimumStock returns LOW")
    void computeStockStatus_BoundaryEqual_ReturnsLow() {
        assertThat(ingredientMapper.computeStockStatus(new BigDecimal("5.00"), new BigDecimal("5"))).isEqualTo(StockStatus.LOW);
    }

    @Test
    @DisplayName("UTCID03 (TC-F054-03) - toResponseWithStatus derives EMPTY, OCCUPIED, OUT_OF_SERVICE")
    void toResponseWithStatus_DerivesRealtimeStatus() {
        RestaurantTable active = new RestaurantTable();
        active.setId(1L);
        active.setTableCode("T01");
        active.setIsActive(true);

        TableResponse emptyRes = tableMapper.toResponseWithStatus(active, null);
        assertThat(emptyRes.getRealtimeStatus()).isEqualTo("EMPTY");

        ServiceSession session = new ServiceSession();
        session.setId(10L);
        session.setSessionCode("SES-10");
        session.setStatus(ServiceSessionStatus.ACTIVE);
        TableResponse occRes = tableMapper.toResponseWithStatus(active, session);
        assertThat(occRes.getRealtimeStatus()).isEqualTo("OCCUPIED");
        assertThat(occRes.getActiveSessionId()).isEqualTo(10L);

        RestaurantTable inactive = new RestaurantTable();
        inactive.setId(2L);
        inactive.setTableCode("T02");
        inactive.setIsActive(false);
        TableResponse oosRes = tableMapper.toResponseWithStatus(inactive, null);
        assertThat(oosRes.getRealtimeStatus()).isEqualTo("OUT_OF_SERVICE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F054-04) - isActive=false with ACTIVE session prioritizes OUT_OF_SERVICE")
    void toResponseWithStatus_InactiveWithActiveSession_PrioritizesOutOfService() {
        RestaurantTable inactive = new RestaurantTable();
        inactive.setId(2L);
        inactive.setTableCode("T02");
        inactive.setIsActive(false);

        ServiceSession session = new ServiceSession();
        session.setId(10L);
        session.setStatus(ServiceSessionStatus.ACTIVE);

        TableResponse res = tableMapper.toResponseWithStatus(inactive, session);
        assertThat(res.getRealtimeStatus()).isEqualTo("OUT_OF_SERVICE");
    }
}
