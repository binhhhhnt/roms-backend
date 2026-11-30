package com.roms.service;

import com.roms.entity.Ingredient;
import com.roms.repository.IngredientRepository;
import com.roms.service.impl.IngredientExcelServiceImpl;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngredientExcelServiceImplTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @InjectMocks
    private IngredientExcelServiceImpl ingredientExcelService;

    private Ingredient testIngredient;

    @BeforeEach
    void setUp() {
        testIngredient = Ingredient.builder()
                .id(1L)
                .name("Thịt bò thăn")
                .unit("kg")
                .currentStock(BigDecimal.valueOf(10.0))
                .minimumStock(BigDecimal.valueOf(3.0))
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("generateTemplate returns valid XLSX byte array with template headers")
    void generateTemplateSuccessfully() throws IOException {
        byte[] bytes = ingredientExcelService.generateTemplate();
        assertThat(bytes).isNotNull().isNotEmpty();

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Ingredient_Template");
            assertThat(sheet).isNotNull();
            Row headerRow = sheet.getRow(0);
            assertThat(headerRow.getCell(0).getStringCellValue()).contains("Tên nguyên liệu");
            assertThat(headerRow.getCell(1).getStringCellValue()).contains("Đơn vị tính");
            assertThat(headerRow.getCell(2).getStringCellValue()).contains("Mức tồn tối thiểu");
        }
    }

    @Test
    @DisplayName("exportIngredients returns valid XLSX with all ingredients")
    void exportIngredientsSuccessfully() throws IOException {
        when(ingredientRepository.findAll()).thenReturn(List.of(testIngredient));

        byte[] bytes = ingredientExcelService.exportIngredients();
        assertThat(bytes).isNotNull().isNotEmpty();

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheet("Ingredients");
            assertThat(sheet).isNotNull();
            Row dataRow = sheet.getRow(1);
            assertThat(dataRow.getCell(0).getStringCellValue()).isEqualTo("Thịt bò thăn");
            assertThat(dataRow.getCell(1).getStringCellValue()).isEqualTo("kg");
            assertThat(dataRow.getCell(2).getNumericCellValue()).isEqualTo(10.0);
            assertThat(dataRow.getCell(3).getNumericCellValue()).isEqualTo(3.0);
        }
    }
}
