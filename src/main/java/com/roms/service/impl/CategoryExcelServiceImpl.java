package com.roms.service.impl;

import com.roms.dto.response.ExcelImportResultResponse;
import com.roms.entity.Category;
import com.roms.exception.BusinessRuleException;
import com.roms.repository.CategoryRepository;
import com.roms.service.CategoryExcelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryExcelServiceImpl implements CategoryExcelService {

    private final CategoryRepository categoryRepository;

    private static final String STATUS_ACTIVE_VI = "Đang phục vụ";
    private static final String STATUS_PAUSED_VI = "Tạm ngưng phục vụ";

    private static final String[] HEADERS = {
            "Tên danh mục (*)",
            "Mô tả",
            "Thứ tự hiển thị (*)",
            "Trạng thái phục vụ"
    };

    @Override
    public byte[] generateTemplate() {
        CatalogAccess.requireOwner();
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Category_Template");
            CellStyle headerStyle = createHeaderStyle(workbook);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            Row ex1 = sheet.createRow(1);
            ex1.createCell(0).setCellValue("Khai vị");
            ex1.createCell(1).setCellValue("Các món nhẹ dùng trước bữa ăn");
            ex1.createCell(2).setCellValue(1);
            ex1.createCell(3).setCellValue(STATUS_ACTIVE_VI);

            Row ex2 = sheet.createRow(2);
            ex2.createCell(0).setCellValue("Đồ uống");
            ex2.createCell(1).setCellValue("Trà, cà phê và nước giải khát");
            ex2.createCell(2).setCellValue(2);
            ex2.createCell(3).setCellValue(STATUS_ACTIVE_VI);

            addStatusDropdownValidation(sheet, 1000);
            autoFitColumns(sheet, HEADERS.length);

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate category template Excel", e);
            throw new BusinessRuleException("EXCEL_GENERATE_ERROR", "Failed to generate category Excel template: " + e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCategories() {
        CatalogAccess.requireOwner();
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Categories");
            CellStyle headerStyle = createHeaderStyle(workbook);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            List<Category> categories = categoryRepository.findAllByIsDeletedFalse().stream()
                    .sorted(Comparator.comparing(Category::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
                            .thenComparing(Category::getId))
                    .toList();

            int rowIdx = 1;
            for (Category category : categories) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(category.getName());
                row.createCell(1).setCellValue(category.getDescription() != null ? category.getDescription() : "");
                row.createCell(2).setCellValue(category.getDisplayOrder() != null ? category.getDisplayOrder() : 0);
                row.createCell(3).setCellValue(Boolean.TRUE.equals(category.getIsActive()) ? STATUS_ACTIVE_VI : STATUS_PAUSED_VI);
            }

            addStatusDropdownValidation(sheet, Math.max(categories.size() + 20, 100));
            autoFitColumns(sheet, HEADERS.length);

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to export categories to Excel", e);
            throw new BusinessRuleException("EXCEL_EXPORT_ERROR", "Failed to export categories Excel file: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public ExcelImportResultResponse importCategories(MultipartFile file) {
        CatalogAccess.requireOwner();
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("INVALID_FILE", "Excel file must not be empty");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null && !originalFilename.endsWith(".xlsx") && !originalFilename.endsWith(".xls")) {
            throw new BusinessRuleException("INVALID_FILE_FORMAT", "Unsupported file format; please upload .xlsx or .xls");
        }

        int totalRows = 0;
        int insertedCount = 0;
        int updatedCount = 0;
        List<String> errors = new ArrayList<>();

        try (InputStream inputStream = file.getInputStream(); Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BusinessRuleException("EMPTY_SHEET", "Excel workbook has no sheets");
            }

            record ParsedCategoryRow(Category existing, String name, String description, int displayOrder, boolean isActive) {}
            Map<String, Category> existingByName = new HashMap<>();
            for (Category c : categoryRepository.findAllByIsDeletedFalse()) {
                if (c.getName() != null) {
                    existingByName.putIfAbsent(c.getName().trim(), c);
                }
            }

            List<ParsedCategoryRow> parsedRows = new ArrayList<>();
            Set<String> seenNames = new HashSet<>();
            int lastRowNum = sheet.getLastRowNum();
            for (int i = 1; i <= lastRowNum; i++) {
                Row row = sheet.getRow(i);
                if (isRowEmpty(row)) {
                    continue;
                }

                totalRows++;
                int displayRowNumber = i + 1;

                try {
                    String name = getCellStringValue(row.getCell(0));
                    if (name == null || name.isBlank()) {
                        errors.add("Dòng " + displayRowNumber + ": Tên danh mục không được để trống");
                        continue;
                    }
                    name = name.trim();
                    if (name.length() > 100) {
                        errors.add("Dòng " + displayRowNumber + ": Tên danh mục tối đa 100 ký tự");
                        continue;
                    }
                    if (!seenNames.add(name.toLowerCase(Locale.ROOT))) {
                        errors.add("Dòng " + displayRowNumber + ": Trùng tên danh mục '" + name + "' trong file");
                        continue;
                    }

                    String description = getCellStringValue(row.getCell(1));
                    if (description != null) {
                        description = description.trim();
                        if (description.isEmpty()) {
                            description = null;
                        } else if (description.length() > 255) {
                            errors.add("Dòng " + displayRowNumber + ": Mô tả tối đa 255 ký tự");
                            continue;
                        }
                    }

                    Integer displayOrder = parseDisplayOrder(row.getCell(2));
                    if (displayOrder == null || displayOrder < 0) {
                        errors.add("Dòng " + displayRowNumber + ": Thứ tự hiển thị phải là số nguyên lớn hơn hoặc bằng 0");
                        continue;
                    }

                    boolean isActive = parseIsActive(getCellStringValue(row.getCell(3)));
                    parsedRows.add(new ParsedCategoryRow(
                            existingByName.get(name), name, description, displayOrder, isActive));
                } catch (Exception ex) {
                    log.warn("Error importing category at row {}: {}", displayRowNumber, ex.getMessage());
                    errors.add("Dòng " + displayRowNumber + ": Lỗi xử lý (" + ex.getMessage() + ")");
                }
            }

            if (!errors.isEmpty()) {
                return ExcelImportResultResponse.builder()
                        .totalRows(totalRows)
                        .insertedCount(0)
                        .updatedCount(0)
                        .errorCount(errors.size())
                        .errors(errors)
                        .build();
            }

            List<Category> toSave = new ArrayList<>(parsedRows.size());
            for (ParsedCategoryRow parsed : parsedRows) {
                if (parsed.existing() != null) {
                    Category existing = parsed.existing();
                    existing.setDescription(parsed.description());
                    existing.setDisplayOrder(parsed.displayOrder());
                    existing.setIsActive(parsed.isActive());
                    toSave.add(existing);
                    updatedCount++;
                } else {
                    toSave.add(Category.builder()
                            .name(parsed.name())
                            .description(parsed.description())
                            .displayOrder(parsed.displayOrder())
                            .isActive(parsed.isActive())
                            .build());
                    insertedCount++;
                }
            }

            categoryRepository.saveAll(toSave);
        } catch (BusinessRuleException bre) {
            throw bre;
        } catch (Exception e) {
            log.error("Failed to parse categories Excel file", e);
            throw new BusinessRuleException("EXCEL_PARSE_ERROR", "Failed to parse categories Excel file: " + e.getMessage());
        }

        return ExcelImportResultResponse.builder()
                .totalRows(totalRows)
                .insertedCount(insertedCount)
                .updatedCount(updatedCount)
                .errorCount(errors.size())
                .errors(errors)
                .build();
    }

    private void addStatusDropdownValidation(Sheet sheet, int lastRow) {
        DataValidationHelper validationHelper = sheet.getDataValidationHelper();
        DataValidationConstraint constraint = validationHelper.createExplicitListConstraint(
                new String[]{STATUS_ACTIVE_VI, STATUS_PAUSED_VI});
        CellRangeAddressList addressList = new CellRangeAddressList(1, lastRow, 3, 3);
        DataValidation validation = validationHelper.createValidation(constraint, addressList);
        validation.setSuppressDropDownArrow(true);
        validation.setShowErrorBox(true);
        validation.createErrorBox(
                "Trạng thái không hợp lệ",
                "Vui lòng chọn một trong các trạng thái: Đang phục vụ, Tạm ngưng phục vụ.");
        sheet.addValidationData(validation);
    }

    private boolean parseIsActive(String raw) {
        if (raw == null || raw.isBlank()) {
            return true;
        }
        String clean = raw.trim().toUpperCase();
        return switch (clean) {
            case "ĐANG PHỤC VỤ", "DANG PHUC VU", "CÓ", "CO", "TRUE", "YES", "1", "ACTIVE" -> true;
            case "TẠM NGƯNG PHỤC VỤ", "TAM NGUNG PHUC VU", "TẠM NGƯNG", "TAM NGUNG", "KHÔNG", "KHONG", "FALSE", "NO", "0", "PAUSED" -> false;
            default -> throw new IllegalArgumentException(
                    "Trạng thái phục vụ '" + raw.trim() + "' không hợp lệ (chỉ nhận: Đang phục vụ, Tạm ngưng phục vụ)");
        };
    }

    private Integer parseDisplayOrder(Cell cell) {
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case NUMERIC -> {
                BigDecimal bd = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros();
                if (bd.scale() > 0) yield null;
                yield bd.intValueExact();
            }
            case STRING -> {
                String str = cell.getStringCellValue().trim();
                if (str.isEmpty() || !str.matches("\\d+")) yield null;
                yield Integer.parseInt(str);
            }
            case FORMULA -> {
                try {
                    BigDecimal bd = BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros();
                    if (bd.scale() > 0) yield null;
                    yield bd.intValueExact();
                } catch (Exception e) {
                    yield null;
                }
            }
            default -> null;
        };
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

    private boolean isRowEmpty(Row row) {
        if (row == null) return true;
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c);
            if (cell != null && cell.getCellType() != CellType.BLANK) {
                String val = getCellStringValue(cell);
                if (val != null && !val.trim().isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    private String getCellStringValue(Cell cell) {
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                double val = cell.getNumericCellValue();
                if (val == (long) val) {
                    yield String.valueOf((long) val);
                } else {
                    yield String.valueOf(val);
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> null;
        };
    }
}
