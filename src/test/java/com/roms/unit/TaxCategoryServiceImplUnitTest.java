package com.roms.unit;

import com.roms.entity.TaxCategory;
import com.roms.exception.BusinessRuleException;
import com.roms.mapper.TaxCategoryMapper;
import com.roms.repository.TaxCategoryRepository;
import com.roms.service.impl.TaxCategoryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaxCategoryServiceImplUnitTest {

    @Mock private TaxCategoryRepository taxCategoryRepository;
    @Mock private TaxCategoryMapper taxCategoryMapper;

    @InjectMocks
    private TaxCategoryServiceImpl taxCategoryService;

    @Test
    @DisplayName("UTCID01 (TC-F038-01) - Existing normalized rate returns without saveAndFlush")
    void findOrCreateByRate_ExistingRate_ReturnsExisting() {
        TaxCategory existing = TaxCategory.builder().id(1L).rate(new BigDecimal("8.00")).build();
        when(taxCategoryRepository.findByRate(new BigDecimal("8.00"))).thenReturn(Optional.of(existing));

        TaxCategory res = taxCategoryService.findOrCreateByRate(new BigDecimal("8"));

        assertThat(res).isSameAs(existing);
        verify(taxCategoryRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F038-02) - Absent rate normalizes HALF_UP(2) and calls saveAndFlush")
    void findOrCreateByRate_AbsentRate_CreatesNew() {
        BigDecimal normalized = new BigDecimal("8.56");
        when(taxCategoryRepository.findByRate(normalized)).thenReturn(Optional.empty());
        when(taxCategoryRepository.saveAndFlush(any(TaxCategory.class))).thenAnswer(inv -> {
            TaxCategory tc = inv.getArgument(0);
            tc.setId(2L);
            return tc;
        });

        TaxCategory res = taxCategoryService.findOrCreateByRate(new BigDecimal("8.555"));

        assertThat(res.getRate()).isEqualByComparingTo("8.56");
        verify(taxCategoryRepository).saveAndFlush(any(TaxCategory.class));
    }

    @Test
    @DisplayName("UTCID03 (TC-F038-03) - Null or negative rate throws BusinessRuleException")
    void findOrCreateByRate_NullOrNegative_Throws() {
        assertThatThrownBy(() -> taxCategoryService.findOrCreateByRate(null))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_TAX_RATE");

        assertThatThrownBy(() -> taxCategoryService.findOrCreateByRate(new BigDecimal("-0.01")))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_TAX_RATE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F038-04) - Boundary rate 0 and > 100 accepted")
    void findOrCreateByRate_ZeroAndOver100_Accepted() {
        when(taxCategoryRepository.findByRate(any())).thenReturn(Optional.empty());
        when(taxCategoryRepository.saveAndFlush(any(TaxCategory.class))).thenAnswer(inv -> inv.getArgument(0));

        TaxCategory zero = taxCategoryService.findOrCreateByRate(BigDecimal.ZERO);
        TaxCategory high = taxCategoryService.findOrCreateByRate(new BigDecimal("150"));

        assertThat(zero.getRate()).isEqualByComparingTo("0.00");
        assertThat(high.getRate()).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("UTCID05 (TC-F038-05) - DataIntegrityViolationException on concurrent insert triggers re-fetch")
    void findOrCreateByRate_ConcurrentInsert_Refetches() {
        BigDecimal normalized = new BigDecimal("10.00");
        TaxCategory winner = TaxCategory.builder().id(5L).rate(normalized).build();
        when(taxCategoryRepository.findByRate(normalized))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(taxCategoryRepository.saveAndFlush(any(TaxCategory.class)))
                .thenThrow(new DataIntegrityViolationException("dup"));

        TaxCategory res = taxCategoryService.findOrCreateByRate(new BigDecimal("10"));

        assertThat(res).isSameAs(winner);
    }
}
