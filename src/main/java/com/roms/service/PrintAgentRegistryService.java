package com.roms.service;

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
        String key = StringUtils.hasText(agentId) ? agentId.trim() : "default";
        List<String> sanitized = printerNames == null
                ? Collections.emptyList()
                : printerNames.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .distinct()
                        .toList();
        agents.put(key, new AgentSnapshot(List.copyOf(sanitized), Instant.now()));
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

    private record AgentSnapshot(List<String> printers, Instant lastSeenAt) {}
}
