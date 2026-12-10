package com.roms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelReturnAuditPageResponse {
    private CancelReturnAuditSummaryResponse summary;
    private List<CancelReturnAuditItemResponse> items;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
}
