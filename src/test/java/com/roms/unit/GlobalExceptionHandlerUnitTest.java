package com.roms.unit;

import com.roms.common.ApiResponse;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerUnitTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("UTCID01 (TC-F053-01) - MethodArgumentNotValidException maps field errors to 400")
    void handleMethodArgumentNotValid_MapsFieldErrors() {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "req");
        result.addError(new FieldError("req", "name", "required"));
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(result);

        ResponseEntity<ApiResponse<Void>> res = handler.handleMethodArgumentNotValid(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(res.getBody().getError().getCode()).isEqualTo("VALIDATION_ERROR");
        @SuppressWarnings("unchecked")
        Map<String, String> details = (Map<String, String>) res.getBody().getError().getDetails();
        assertThat(details).containsEntry("name", "required");
    }

    @Test
    @DisplayName("UTCID02 (TC-F053-02) - BusinessRuleException maps to 409 CONFLICT preserving details")
    void handleBusinessRuleException_MapsTo409() {
        Map<String, Object> details = Map.of("ingredientId", 1L);
        BusinessRuleException ex = new BusinessRuleException("INSUFFICIENT_STOCK", "Not enough stock", details);

        ResponseEntity<ApiResponse<Void>> res = handler.handleBusinessRuleException(ex);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(res.getBody().getError().getCode()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(res.getBody().getMessage()).isEqualTo("Not enough stock");
        assertThat(res.getBody().getError().getDetails()).isEqualTo(details);
    }

    @Test
    @DisplayName("UTCID03 (TC-F053-03) - Generic Exception maps to 500 masking internal message")
    void handleGenericException_MasksInternalMessage() {
        ResponseEntity<ApiResponse<Void>> res = handler.handleGenericException(new RuntimeException("DB password leak"));

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(res.getBody().getMessage()).doesNotContain("DB password leak");
    }

    @Test
    @DisplayName("UTCID04 (TC-F053-04) - Duplicate FieldErrors on same field keep later error")
    void handleMethodArgumentNotValid_DuplicateField_KeepsLater() {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "req");
        result.addError(new FieldError("req", "email", "first"));
        result.addError(new FieldError("req", "email", "second"));
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(result);

        ResponseEntity<ApiResponse<Void>> res = handler.handleMethodArgumentNotValid(ex);

        @SuppressWarnings("unchecked")
        Map<String, String> details = (Map<String, String>) res.getBody().getError().getDetails();
        assertThat(details).containsEntry("email", "second");
    }
}
