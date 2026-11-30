package com.roms.service;

import com.roms.dto.response.ExcelImportResultResponse;
import org.springframework.web.multipart.MultipartFile;

public interface CategoryExcelService {

    byte[] generateTemplate();

    byte[] exportCategories();

    ExcelImportResultResponse importCategories(MultipartFile file);
}
