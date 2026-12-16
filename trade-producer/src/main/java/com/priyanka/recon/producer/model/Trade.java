package com.priyanka.recon.producer.model;

import java.math.BigDecimal;
import java.time.Instant;

/** A trade booked by the front office. */
public record Trade(
        String tradeId,
        String symbol,
        Side side,
        long quantity,
        BigDecimal price,
        Instant tradeTime
) {
    public enum Side { BUY, SELL }
}
