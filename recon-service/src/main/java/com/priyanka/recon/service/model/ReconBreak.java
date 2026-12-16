package com.priyanka.recon.service.model;

import java.time.Instant;
import java.util.UUID;

/** A reconciliation break: something that didn't match and needs review. */
public record ReconBreak(
        String breakId,
        String tradeId,
        BreakType type,
        String details,
        Instant detectedAt
) {
    public static ReconBreak of(String tradeId, BreakType type, String details) {
        return new ReconBreak("B-" + UUID.randomUUID().toString().substring(0, 8),
                tradeId, type, details, Instant.now());
    }
}
