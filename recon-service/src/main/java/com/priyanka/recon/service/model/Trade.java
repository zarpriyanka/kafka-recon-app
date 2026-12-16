package com.priyanka.recon.service.model;

import java.math.BigDecimal;
import java.time.Instant;

public record Trade(
        String tradeId,
        String symbol,
        String side,
        long quantity,
        BigDecimal price,
        Instant tradeTime
) {
}
