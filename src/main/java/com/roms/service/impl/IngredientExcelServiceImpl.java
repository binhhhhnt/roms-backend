package com.roms.service.impl;

import com.roms.entity.Ingredient;
import com.roms.enums.IngredientType;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.IngredientRepository;
import com.roms.service.IngredientExcelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngredientExcelServiceImpl implements IngredientExcelService {

    private final IngredientRepository ingredientRepository;

    private static final String[] TEMPLATE_HEADERS = {
            "Tên nguyên liệu (*)",
            "Đơn vị tính (*)",
            "Mức tồn tối thiểu"
    };

    private static final String[] HEADERS = {
            "Tên nguyên liệu (*)",
            "Đơn vị tính (*)",
            "Loại",
            "Tồn kho ban đầu / hiện tại",
            "Định mức tồn tối thiểu"
    };

    @Override
    public byte[] generateTemplate() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Ingredient_Template");

            CellStyle headerStyle = createHeaderStyle(workbook);

            // Row 0: Headers
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(TEMPLATE_HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            // Row 1: Example 1
            Row ex1 = sheet.createRow(1);
            ex1.createCell(0).setCellValue("Thịt bò thăn");
            ex1.createCell(1).setCellValue("kg");
            ex1.createCell(2).setCellValue(5.0);

            // Row 2: Example 2
            Row ex2 = sheet.createRow(2);
            ex2.createCell(0).setCellValue("Hành lá");
            ex2.createCell(1).setCellValue("kg");
            ex2.createCell(2).setCellValue(1.0);

            autoFitColumns(sheet, TEMPLATE_HEADERS.length);

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate ingredient template Excel", e);
            throw new BusinessRuleException("EXCEL_GENERATE_ERROR", "Failed to generate ingredient Excel template: " + e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportIngredients() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Ingredients");

            CellStyle headerStyle = createHeaderStyle(workbook);

            // Row 0: Headers
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            List<Ingredient> ingredients = ingredientRepository.findAll();
            int rowIdx = 1;
            for (Ingredient ing : ingredients) {
                Row row = sheet.createRow(rowIdx++);
                String typeLabel = ing.getIngredientType() == IngredientType.PREPARATION
                        ? "Bán thành phẩm"
                        : "Nguyên liệu thô";
                row.createCell(0).setCellValue(ing.getName());
                row.createCell(1).setCellValue(ing.getUnit());
                row.createCell(2).setCellValue(typeLabel);
                row.createCell(3).setCellValue(ing.getCurrentStock() != null ? ing.getCurrentStock().doubleValue() : 0.0);
                row.createCell(4).setCellValue(ing.getMinimumStock() != null ? ing.getMinimumStock().doubleValue() : 0.0);
            }

            autoFitColumns(sheet, HEADERS.length);

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export ingredients to Excel", e);
            throw new BusinessRuleException("EXCEL_EXPORT_ERROR", "Failed to export ingredients Excel file: " + e.getMessage());
        }
    }

    private void autoFitColumns(Sheet sheet, int columnCount) {
        DataFormatter formatter = new DataFormatter();
        for (int col = 0; col < columnCount; col++) {
            int maxLen = 12;
            for (Row row : sheet) {
                Cell cell = row.getCell(col);
                if (cell != null) {
                    int len = formatter.formatCellValue(cell).length();
                    if (len > maxLen) {
                        maxLen = len;
                    }
                }
            }
            int widthChars = Math.min(maxLen + 5, 50);
            sheet.setColumnWidth(col, widthChars * 256);
        }
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }
}
