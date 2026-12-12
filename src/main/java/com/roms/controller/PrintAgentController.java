package com.roms.controller;

import com.roms.common.ApiResponse;
import com.roms.exception.UnauthorizedException;
import com.roms.repository.KitchenStationRepository;
import com.roms.service.PrintAgentRegistryService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/print-agent")
@RequiredArgsConstructor
public class PrintAgentController {

    private final PrintAgentRegistryService printAgentRegistryService;
    private final KitchenStationRepository kitchenStationRepository;

    @PostMapping("/printers")
    public ResponseEntity<ApiResponse<Void>> registerPrinters(
            @RequestHeader(value = "X-Print-Agent-Key", required = false) String agentKey,
            @RequestBody(required = false) RegisterPrintersRequest request) {
        if (!printAgentRegistryService.isValidKey(agentKey)) {
            throw new UnauthorizedException("Invalid Print Agent key");
        }
        List<String> printers = request != null ? request.getPrinters() : List.of();
        List<PrintAgentRegistryService.ManagedPrinterInfo> managed = request != null && request.getManagedPrinters() != null
                ? request.getManagedPrinters().stream()
                        .map(m -> new PrintAgentRegistryService.ManagedPrinterInfo(
                                m.getPrinterId(),
                                m.getName(),
                                m.getPaperSize(),
                                m.getRole(),
                                m.getStationCode(),
                                m.getStationName(),
                                m.isOnline()))
                        .toList()
                : List.of();
        String agentId = request != null ? request.getAgentId() : null;
        printAgentRegistryService.updateAgent(agentId, printers, managed);
        return ResponseEntity.ok(ApiResponse.success("Print agent printers registered", null));
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('OWNER', 'SERVICE_STAFF', 'CASHIER_STAFF', 'KITCHEN_STAFF')")
    public ResponseEntity<ApiResponse<PrintAgentStatusResponse>> getStatus() {
        boolean online = printAgentRegistryService.isOnline();
        Instant lastSeenAt = printAgentRegistryService.getLastSeenAt();
        List<String> printers = printAgentRegistryService.getPrinters();
        List<PrintAgentRegistryService.AgentStatusInfo> agents = printAgentRegistryService.getAgentStatuses();
        return ResponseEntity.ok(ApiResponse.success("Print agent status retrieved",
                new PrintAgentStatusResponse(online, lastSeenAt, printers, agents)));
    }

    @GetMapping("/stations")
    public ResponseEntity<ApiResponse<List<AgentStationDto>>> getStationsForAgent(
            @RequestHeader(value = "X-Print-Agent-Key", required = false) String agentKey) {
        if (!printAgentRegistryService.isValidKey(agentKey)) {
            throw new UnauthorizedException("Invalid Print Agent key");
        }
        List<AgentStationDto> stations = kitchenStationRepository.findByIsActiveTrueOrderByCreatedAtDescIdDesc()
                .stream()
                .map(s -> new AgentStationDto(s.getCode(), s.getName()))
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Active kitchen stations retrieved", stations));
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterPrintersRequest {
        private String agentId;
        private List<String> printers;
        private List<ManagedPrinterDto> managedPrinters;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ManagedPrinterDto {
        private String printerId;
        private String name;
        private String paperSize;
        private String role;
        private String stationCode;
        private String stationName;
        private boolean online;
    }

    @Data
    @AllArgsConstructor
    public static class PrintAgentStatusResponse {
        private boolean online;
        private Instant lastSeenAt;
        private List<String> printers;
        private List<PrintAgentRegistryService.AgentStatusInfo> agents;
    }

    @Data
    @AllArgsConstructor
    public static class AgentStationDto {
        private String code;
        private String name;
    }
}
