package com.roms.unit;

import com.roms.entity.Ingredient;
import com.roms.repository.IngredientRepository;
import com.roms.service.impl.IngredientExcelServiceImpl;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngredientExcelServiceImplUnitTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @InjectMocks
    private IngredientExcelServiceImpl ingredientExcelService;

    @Test
    @DisplayName("UTCID01 (TC-F028-01) - generateTemplate creates non-empty Ingredient_Template workbook")
    void generateTemplate_ReturnsValidWorkbook() throws Exception {
        byte[] bytes = ingredientExcelService.generateTemplate();
        assertThat(bytes).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getSheet("Ingredient_Template")).isNotNull();
            assertThat(wb.getSheet("Ingredient_Template").getRow(0).getCell(0).getStringCellValue())
                    .contains("Tên nguyên liệu");
        }
    }

    @Test
    @DisplayName("UTCID02 (TC-F028-02) - exportIngredients writes all repository ingredients to Excel")
    void exportIngredients_ReturnsWorkbookWithRows() throws Exception {
        Ingredient i1 = new Ingredient();
        i1.setName("Thịt bò");
        i1.setUnit("kg");
        i1.setCurrentStock(new BigDecimal("10.0"));
        i1.setMinimumStock(new BigDecimal("2.0"));
        when(ingredientRepository.findAll()).thenReturn(List.of(i1));

        byte[] bytes = ingredientExcelService.exportIngredients();
        assertThat(bytes).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getSheet("Ingredients").getRow(1).getCell(0).getStringCellValue()).isEqualTo("Thịt bò");
        }
    }

    @Test
    @DisplayName("UTCID03 (TC-F028-03) - exportIngredients handles empty repository list")
    void exportIngredients_EmptyList_ReturnsHeaderOnlyWorkbook() throws Exception {
        when(ingredientRepository.findAll()).thenReturn(List.of());

        byte[] bytes = ingredientExcelService.exportIngredients();
        assertThat(bytes).isNotEmpty();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getSheet("Ingredients").getLastRowNum()).isEqualTo(0);
        }
    }
}
