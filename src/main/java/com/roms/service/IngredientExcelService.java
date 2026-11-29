package com.roms.service;

public interface IngredientExcelService {

    /**
     * Tạo file mẫu Excel (.xlsx) để nhập nguyên liệu kho.
     *
     * @return mảng byte của file Excel
     */
    byte[] generateTemplate();

    /**
     * Xuất toàn bộ danh sách nguyên liệu và tồn kho hiện có ra file Excel (.xlsx).
     *
     * @return mảng byte của file Excel
     */
    byte[] exportIngredients();
}

