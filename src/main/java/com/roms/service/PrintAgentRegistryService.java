package com.roms.service;

import com.roms.dto.event.PrintJobEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PrintAgentRegistryService {

    private static final long ONLINE_TTL_SECONDS = 75;

    private final String configuredKey;
    private final Map<String, AgentSnapshot> agents = new ConcurrentHashMap<>();

    public PrintAgentRegistryService(@Value("${app.print-agent.key:}") String configuredKey) {
        this.configuredKey = configuredKey != null ? configuredKey.trim() : "";
    }

    public boolean isValidKey(String providedKey) {
        if (!StringUtils.hasText(configuredKey) || !StringUtils.hasText(providedKey)) {
            return false;
        }
        return MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8),
                providedKey.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    public void updatePrinters(List<String> printerNames) {
        updatePrinters("default", printerNames);
    }

    public void updatePrinters(String agentId, List<String> printerNames) {
        updateAgent(agentId, printerNames, null);
    }

    public void updateAgent(String agentId, List<String> printerNames, List<ManagedPrinterInfo> managedPrinters) {
        String key = StringUtils.hasText(agentId) ? agentId.trim() : "default";
        List<String> sanitized = printerNames == null
                ? Collections.emptyList()
                : printerNames.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .distinct()
                        .toList();
        List<ManagedPrinterInfo> sanitizedManaged = managedPrinters == null
                ? Collections.emptyList()
                : List.copyOf(managedPrinters);
        agents.put(key, new AgentSnapshot(List.copyOf(sanitized), sanitizedManaged, Instant.now()));
    }

    public boolean isOnline() {
        Instant cutoff = Instant.now().minusSeconds(ONLINE_TTL_SECONDS);
        return agents.values().stream().anyMatch(a -> a.lastSeenAt().isAfter(cutoff));
    }

    public Instant getLastSeenAt() {
        Instant cutoff = Instant.now().minusSeconds(ONLINE_TTL_SECONDS);
        return agents.values().stream()
                .map(AgentSnapshot::lastSeenAt)
                .filter(t -> t.isAfter(cutoff))
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    public List<String> getPrinters() {
        Instant cutoff = Instant.now().minusSeconds(ONLINE_TTL_SECONDS);
        return agents.values().stream()
                .filter(a -> a.lastSeenAt().isAfter(cutoff))
                .flatMap(a -> a.printers().stream())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public List<AgentStatusInfo> getAgentStatuses() {
        Instant cutoff = Instant.now().minusSeconds(ONLINE_TTL_SECONDS);
        return agents.entrySet().stream()
                .filter(e -> e.getValue().lastSeenAt().isAfter(cutoff))
                .sorted(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                .map(e -> new AgentStatusInfo(
                        e.getKey(),
                        true,
                        e.getValue().lastSeenAt(),
                        e.getValue().managedPrinters()
                ))
                .toList();
    }

    public ResolvedTarget resolveTarget(
            PrintJobEvent.JobType jobType,
            String stationCode,
            String preferredAgentId) {
        Instant cutoff = Instant.now().minusSeconds(ONLINE_TTL_SECONDS);
        List<Map.Entry<String, AgentSnapshot>> active = agents.entrySet().stream()
                .filter(e -> e.getValue().lastSeenAt().isAfter(cutoff))
                .sorted(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                .toList();

        if (StringUtils.hasText(preferredAgentId)) {
            String trimmedPref = preferredAgentId.trim();
            for (var entry : active) {
                if (entry.getKey().equalsIgnoreCase(trimmedPref)) {
                    ManagedPrinterInfo match = findMatchingPrinter(entry.getValue().managedPrinters(), jobType, stationCode);
                    if (match != null) {
                        return new ResolvedTarget(entry.getKey(), match.name(), match.paperSize());
                    }
                    break;
                }
            }
        }

        for (var entry : active) {
            ManagedPrinterInfo match = findMatchingPrinter(entry.getValue().managedPrinters(), jobType, stationCode);
            if (match != null) {
                return new ResolvedTarget(entry.getKey(), match.name(), match.paperSize());
            }
        }
        return null;
    }

    private ManagedPrinterInfo findMatchingPrinter(
            List<ManagedPrinterInfo> printers,
            PrintJobEvent.JobType jobType,
            String stationCode) {
        if (printers == null || printers.isEmpty() || jobType == null) {
            return null;
        }
        if (jobType == PrintJobEvent.JobType.BILL || jobType == PrintJobEvent.JobType.PROFORMA) {
            return printers.stream()
                    .filter(p -> "CASHIER".equalsIgnoreCase(p.role()))
                    .findFirst()
                    .orElse(null);
        }
        if (StringUtils.hasText(stationCode)) {
            String code = stationCode.trim();
            ManagedPrinterInfo stationMatch = printers.stream()
                    .filter(p -> "STATION".equalsIgnoreCase(p.role()))
                    .filter(p -> p.stationCode() != null && code.equalsIgnoreCase(p.stationCode().trim()))
                    .findFirst()
                    .orElse(null);
            if (stationMatch != null) {
                return stationMatch;
            }
        }
        return printers.stream()
                .filter(p -> jobType.name().equalsIgnoreCase(p.role()))
                .findFirst()
                .orElse(null);
    }

    public record ManagedPrinterInfo(
            String printerId,
            String name,
            String paperSize,
            String role,
            String stationCode,
            String stationName,
            boolean online
    ) {}

    public record AgentStatusInfo(
            String agentId,
            boolean online,
            Instant lastSeenAt,
            List<ManagedPrinterInfo> printers
    ) {}

    public record ResolvedTarget(
            String agentId,
            String printerName,
            String paperSize
    ) {}

    private record AgentSnapshot(
            List<String> printers,
            List<ManagedPrinterInfo> managedPrinters,
            Instant lastSeenAt
    ) {}
}
