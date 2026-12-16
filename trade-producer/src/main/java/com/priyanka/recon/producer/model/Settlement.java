package com.priyanka.recon.producer.model;

import java.math.BigDecimal;
import java.time.Instant;

/** A settlement confirmation from the back office / custodian for a trade. */
public record Settlement(
        String settlementId,
        String tradeId,
        long quantity,
        BigDecimal amount,
        Instant settledAt
) {
}
