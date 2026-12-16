package com.priyanka.recon.service.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Settlement(
        String settlementId,
        String tradeId,
        long quantity,
        BigDecimal amount,
        Instant settledAt
) {
}
