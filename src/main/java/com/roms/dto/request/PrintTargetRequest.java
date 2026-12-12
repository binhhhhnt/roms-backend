package com.roms.dto.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PrintTargetRequest {
    private String agentId;
    private String printerName;
    private String paperSize;
}
