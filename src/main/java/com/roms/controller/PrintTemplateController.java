package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.dto.event.PrintJobEvent;
import com.roms.service.PrintTemplateService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/print-templates")
@RequiredArgsConstructor
public class PrintTemplateController {

    private final PrintTemplateService printTemplateService;

    @GetMapping("/preview")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<PrintTemplatePreviewResponse>> getPreview(
            @RequestParam(name = "type", defaultValue = "BILL") PrintJobEvent.JobType type,
            @RequestParam(name = "paperSize", required = false) String paperSize) {
        String html = printTemplateService.renderPreviewHtml(type, paperSize);
        return ResponseEntity.ok(ApiResponse.success(
                "Print template preview generated",
                new PrintTemplatePreviewResponse(type, paperSize, html)
        ));
    }

    @Data
    @AllArgsConstructor
    public static class PrintTemplatePreviewResponse {
        private PrintJobEvent.JobType type;
        private String paperSize;
        private String html;
    }
}
