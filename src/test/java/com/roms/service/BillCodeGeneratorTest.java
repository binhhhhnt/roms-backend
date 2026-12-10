package com.roms.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillCodeGeneratorTest {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private BillCodeGenerator billCodeGenerator;

    @Test
    @DisplayName("nextBillCode - cấp phát mã đầu ngày B-YYYYMMDD-0001 qua UPSERT daily_sequences")
    void nextBillCode_FirstOfDay_FormatsFourDigits() {
        String today = LocalDate.now().format(DATE_FORMAT);
        String expectedKey = "BILL-" + today;

        when(jdbcTemplate.queryForObject(
                contains("INSERT INTO daily_sequences"),
                eq(Long.class),
                eq(expectedKey)
        )).thenReturn(1L);

        String code = billCodeGenerator.nextBillCode();

        assertThat(code).isEqualTo("B-" + today + "-0001");
        verify(jdbcTemplate).queryForObject(
                contains("ON CONFLICT (seq_key) DO UPDATE SET last_value = daily_sequences.last_value + 1"),
                eq(Long.class),
                eq(expectedKey)
        );
    }

    @Test
    @DisplayName("nextBillCode - giữ đủ các chữ số khi vượt quá 9999 hóa đơn trong ngày")
    void nextBillCode_OverFourDigits_DoesNotTruncate() {
        String today = LocalDate.now().format(DATE_FORMAT);
        String expectedKey = "BILL-" + today;

        when(jdbcTemplate.queryForObject(
                contains("INSERT INTO daily_sequences"),
                eq(Long.class),
                eq(expectedKey)
        )).thenReturn(12345L);

        String code = billCodeGenerator.nextBillCode();

        assertThat(code).isEqualTo("B-" + today + "-12345");
    }
}
