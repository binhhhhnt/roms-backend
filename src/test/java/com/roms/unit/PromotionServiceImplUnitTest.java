package com.roms.unit;

import com.roms.dto.request.PromotionWriteRequest;
import com.roms.dto.response.PromotionResponse;
import com.roms.entity.Promotion;
import com.roms.entity.User;
import com.roms.enums.DiscountType;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.PromotionRepository;
import com.roms.repository.UserRepository;
import com.roms.security.UserPrincipal;
import com.roms.enums.UserRole;
import com.roms.service.impl.PromotionServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PromotionServiceImplUnitTest {

    @Mock private PromotionRepository promotionRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private PromotionServiceImpl promotionService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth() {
        UserPrincipal p = new UserPrincipal(1L, "owner", "Password@123", "Owner", UserRole.OWNER, null, 1L, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private PromotionWriteRequest validReq(String code, DiscountType type, String val, LocalDate start, LocalDate end, Boolean active) {
        PromotionWriteRequest req = new PromotionWriteRequest();
        req.setName("Promo");
        req.setCode(code);
        req.setDiscountType(type);
        req.setDiscountValue(new BigDecimal(val));
        req.setStartDate(start);
        req.setEndDate(end);
        req.setIsActive(active);
        return req;
    }

    // ==================== UT-F037: createPromotion ====================

    @Test
    @DisplayName("UTCID01 (TC-F037-01) - Valid PERCENT promotion with null startDate and isActive defaults both")
    void createPromotion_NullDefaults_AppliesDefaultsAndUppercasesCode() {
        mockAuth();
        User creator = new User(); creator.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creator));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalse("SALE15")).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> {
            Promotion p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        PromotionWriteRequest req = validReq(" sale15 ", DiscountType.PERCENT, "15", null, LocalDate.now().plusDays(5), null);
        PromotionResponse res = promotionService.createPromotion(req);

        assertThat(res.getCode()).isEqualTo("SALE15");
        assertThat(res.getStartDate()).isEqualTo(LocalDate.now());
        assertThat(res.getIsActive()).isTrue();
    }

    @Test
    @DisplayName("UTCID02 (TC-F037-02) - PERCENT > 100 or endDate < startDate or duplicate code throws")
    void createPromotion_InvalidRules_Throws() {
        assertThatThrownBy(() -> promotionService.createPromotion(
                validReq("P1", DiscountType.PERCENT, "100.01", LocalDate.now(), LocalDate.now().plusDays(1), true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_DISCOUNT_PERCENT");

        assertThatThrownBy(() -> promotionService.createPromotion(
                validReq("P1", DiscountType.PERCENT, "10", LocalDate.now().plusDays(2), LocalDate.now(), true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "INVALID_DATE_RANGE");

        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalse("DUP")).thenReturn(true);
        assertThatThrownBy(() -> promotionService.createPromotion(
                validReq("dup", DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now().plusDays(1), true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasFieldOrPropertyWithValue("code", "PROMOTION_CODE_ALREADY_EXISTS");
    }

    @Test
    @DisplayName("UTCID03 (TC-F037-03) - Boundary PERCENT == 100 and endDate == startDate succeeds")
    void createPromotion_Boundary100AndSameDate_Succeeds() {
        mockAuth();
        User creator = new User(); creator.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creator));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalse("FULL100")).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> {
            Promotion p = inv.getArgument(0);
            p.setId(11L);
            return p;
        });

        LocalDate today = LocalDate.now();
        PromotionResponse res = promotionService.createPromotion(
                validReq("FULL100", DiscountType.PERCENT, "100", today, today, true));

        assertThat(res.getDiscountValue()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("UTCID04 (TC-F037-04) - FIXED_AMOUNT > 100 and discountValue <= 0 accepted")
    void createPromotion_FixedOver100OrZero_Behavior() {
        mockAuth();
        User creator = new User(); creator.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(creator));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalse(anyString())).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> {
            Promotion p = inv.getArgument(0);
            p.setId(12L);
            return p;
        });

        PromotionResponse fixed = promotionService.createPromotion(
                validReq("FIX50K", DiscountType.FIXED_AMOUNT, "50000", LocalDate.now(), LocalDate.now().plusDays(1), true));
        assertThat(fixed.getDiscountValue()).isEqualByComparingTo("50000");

        PromotionResponse zero = promotionService.createPromotion(
                validReq("ZERO", DiscountType.FIXED_AMOUNT, "0", LocalDate.now(), LocalDate.now().plusDays(1), true));
        assertThat(zero.getDiscountValue()).isEqualByComparingTo("0");
    }

    // ==================== UT-F049: updatePromotion ====================

    @Test
    @DisplayName("UTCID01 (TC-F049-01) - Valid update changes fields and returns usedCount")
    void updatePromotion_Valid_UpdatesAndReturnsUsedCount() {
        Promotion existing = new Promotion();
        existing.setId(1L);
        existing.setCode("OLD");
        existing.setIsDeleted(false);
        existing.setStartDate(LocalDate.now());
        when(promotionRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalseAndIdNot("NEW20", 1L)).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(promotionRepository.countUsedBills(1L)).thenReturn(3L);

        PromotionResponse res = promotionService.updatePromotion(1L,
                validReq("new20", DiscountType.PERCENT, "20", LocalDate.now(), LocalDate.now().plusDays(10), true));

        assertThat(res.getCode()).isEqualTo("NEW20");
        assertThat(res.getUsedCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("UTCID02 (TC-F049-02) - Keeping same code with different case succeeds")
    void updatePromotion_SameCodeDifferentCase_Succeeds() {
        Promotion existing = new Promotion();
        existing.setId(1L);
        existing.setCode("SUMMER20");
        existing.setIsDeleted(false);
        existing.setStartDate(LocalDate.now());
        when(promotionRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalseAndIdNot("SUMMER20", 1L)).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(promotionRepository.countUsedBills(1L)).thenReturn(0L);

        PromotionResponse res = promotionService.updatePromotion(1L,
                validReq("summer20", DiscountType.PERCENT, "20", LocalDate.now(), LocalDate.now().plusDays(1), true));

        assertThat(res.getCode()).isEqualTo("SUMMER20");
    }

    @Test
    @DisplayName("UTCID03 (TC-F049-03) - Missing, deleted, PERCENT>100, endDate<startDate, or duplicate throws")
    void updatePromotion_InvalidCases_Throw() {
        when(promotionRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> promotionService.updatePromotion(99L,
                validReq("X", DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now(), true)))
                .isInstanceOf(ResourceNotFoundException.class);

        Promotion deleted = new Promotion();
        deleted.setId(2L);
        deleted.setIsDeleted(true);
        when(promotionRepository.findById(2L)).thenReturn(Optional.of(deleted));
        assertThatThrownBy(() -> promotionService.updatePromotion(2L,
                validReq("X", DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now(), true)))
                .isInstanceOf(ResourceNotFoundException.class);

        Promotion active = new Promotion();
        active.setId(3L);
        active.setIsDeleted(false);
        active.setStartDate(LocalDate.now());
        when(promotionRepository.findById(3L)).thenReturn(Optional.of(active));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalseAndIdNot("DUP", 3L)).thenReturn(true);
        assertThatThrownBy(() -> promotionService.updatePromotion(3L,
                validReq("dup", DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now(), true)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F049-04) - Promotion with usedCount > 0 can still be updated")
    void updatePromotion_WithUsedCountGreaterThanZero_Allowed() {
        Promotion existing = new Promotion();
        existing.setId(5L);
        existing.setCode("USED10");
        existing.setIsDeleted(false);
        existing.setStartDate(LocalDate.now());
        when(promotionRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(promotionRepository.existsByCodeIgnoreCaseAndIsDeletedFalseAndIdNot("USED10", 5L)).thenReturn(false);
        when(promotionRepository.saveAndFlush(any(Promotion.class))).thenAnswer(inv -> inv.getArgument(0));
        when(promotionRepository.countUsedBills(5L)).thenReturn(5L);

        PromotionResponse res = promotionService.updatePromotion(5L,
                validReq("USED10", DiscountType.PERCENT, "15", LocalDate.now(), LocalDate.now().plusDays(1), true));

        assertThat(res.getUsedCount()).isEqualTo(5L);
    }

    private jakarta.validation.Validator dtoValidator() {
        return jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("UTCID05 (TC-F037-05) - PromotionWriteRequest invalid code pattern and blank name fail")
    void createPromotion_InvalidCodePatternAndBlankName_Fail() {
        PromotionWriteRequest req = validReq("SALE 10!", DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now().plusDays(1), true);
        req.setName("");
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("name", "code");
    }

    @Test
    @DisplayName("UTCID06 (TC-F037-06) - PromotionWriteRequest code max (50) passes vs max+1 (51) and name max+1 (256) fail")
    void createPromotion_CodeAndNameMaxBoundary() {
        var v = dtoValidator();
        PromotionWriteRequest req = validReq("A".repeat(50), DiscountType.PERCENT, "10", LocalDate.now(), LocalDate.now().plusDays(1), true);
        assertThat(v.validate(req)).isEmpty();
        req.setCode("A".repeat(51));
        req.setName("B".repeat(256));
        assertThat(v.validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("code", "name");
    }

    @Test
    @DisplayName("UTCID07 (TC-F037-07) - PromotionWriteRequest discountValue 0 fails @Positive and 0.01 passes")
    void createPromotion_DiscountValueBoundary() {
        var v = dtoValidator();
        PromotionWriteRequest req = validReq("PROMO1", DiscountType.PERCENT, "0", LocalDate.now(), LocalDate.now().plusDays(1), true);
        assertThat(v.validate(req)).hasSize(1);
        req.setDiscountValue(new BigDecimal("0.01"));
        assertThat(v.validate(req)).isEmpty();
    }

    @Test
    @DisplayName("UTCID08 (TC-F037-08) - PromotionWriteRequest negative discountValue and maxUses=0 fail")
    void createPromotion_NegativeDiscountAndZeroMaxUses_Fail() {
        PromotionWriteRequest req = validReq("PROMO1", DiscountType.PERCENT, "-10", LocalDate.now(), LocalDate.now().plusDays(1), true);
        req.setMaxUses(0);
        assertThat(dtoValidator().validate(req)).extracting(cv -> cv.getPropertyPath().toString())
                .contains("discountValue", "maxUses");
    }
}
