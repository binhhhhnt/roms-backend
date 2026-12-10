package com.roms.service;

import com.roms.dto.request.CompleteProductionBatchRequest;
import com.roms.dto.request.CreateProductionBatchRequest;
import com.roms.dto.request.UpdateProductionBatchRequest;
import com.roms.dto.response.ProductionBatchResponse;
import com.roms.enums.ProductionBatchStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductionBatchService {

    Page<ProductionBatchResponse> getBatches(ProductionBatchStatus status, Long preparationId, Pageable pageable);

    ProductionBatchResponse getBatchById(Long id);

    ProductionBatchResponse createBatch(CreateProductionBatchRequest request);

    ProductionBatchResponse updateBatch(Long id, UpdateProductionBatchRequest request);

    ProductionBatchResponse completeBatch(Long id, CompleteProductionBatchRequest request);

    ProductionBatchResponse cancelBatch(Long id);
}
