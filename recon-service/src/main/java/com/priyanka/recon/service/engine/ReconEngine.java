package com.priyanka.recon.service.engine;

import com.priyanka.recon.service.kafka.BreakPublisher;
import com.priyanka.recon.service.model.BreakType;
import com.priyanka.recon.service.model.ReconBreak;
import com.priyanka.recon.service.model.Settlement;
import com.priyanka.recon.service.model.Trade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Core matching logic.
 *
 * Trades and settlements can arrive in any order, so whichever side arrives
 * first waits in a "pending" map until the other side shows up. If the other
 * side never arrives within the timeout, the sweeper raises a break.
 *
 * Methods are synchronized because the trades listener, the settlements
 * listener and the sweeper run on different threads and share the maps.
 */
@Service
public class ReconEngine {

    private static final Logger log = LoggerFactory.getLogger(ReconEngine.class);

    private record Pending<T>(T event, Instant receivedAt) { }

    private final Map<String, Pending<Trade>> pendingTrades = new HashMap<>();
    private final Map<String, Pending<Settlement>> pendingSettlements = new HashMap<>();
    private final Map<BreakType, Long> breakCounts = new EnumMap<>(BreakType.class);
    private long matchedCount = 0;

    private final BreakPublisher breakPublisher;
    private final Duration matchTimeout;
    private final BigDecimal amountTolerance;

    public ReconEngine(BreakPublisher breakPublisher,
                       @Value("${recon.match-timeout-ms}") long matchTimeoutMs,
                       @Value("${recon.amount-tolerance}") BigDecimal amountTolerance) {
        this.breakPublisher = breakPublisher;
        this.matchTimeout = Duration.ofMillis(matchTimeoutMs);
        this.amountTolerance = amountTolerance;
    }

    public synchronized void onTrade(Trade trade) {
        Pending<Settlement> waiting = pendingSettlements.remove(trade.tradeId());
        if (waiting != null) {
            reconcile(trade, waiting.event());
        } else {
            pendingTrades.put(trade.tradeId(), new Pending<>(trade, Instant.now()));
        }
    }

    public synchronized void onSettlement(Settlement settlement) {
        Pending<Trade> waiting = pendingTrades.remove(settlement.tradeId());
        if (waiting != null) {
            reconcile(waiting.event(), settlement);
        } else {
            // Settlement arrived before its trade: wait for the trade
            pendingSettlements.put(settlement.tradeId(), new Pending<>(settlement, Instant.now()));
        }
    }

    private void reconcile(Trade trade, Settlement settlement) {
        if (trade.quantity() != settlement.quantity()) {
            raise(ReconBreak.of(trade.tradeId(), BreakType.QUANTITY_MISMATCH,
                    "Traded qty " + trade.quantity() + ", settled qty " + settlement.quantity()));
            return;
        }

        BigDecimal expectedAmount = trade.price().multiply(BigDecimal.valueOf(trade.quantity()));
        if (expectedAmount.subtract(settlement.amount()).abs().compareTo(amountTolerance) > 0) {
            raise(ReconBreak.of(trade.tradeId(), BreakType.AMOUNT_MISMATCH,
                    "Expected amount " + expectedAmount + ", settled amount " + settlement.amount()));
            return;
        }

        matchedCount++;
        log.info("MATCHED {}", trade.tradeId());
    }

    /** Raises breaks for anything that has waited longer than the timeout. */
    @Scheduled(fixedDelayString = "${recon.sweep-interval-ms}")
    public synchronized void sweepExpired() {
        Instant cutoff = Instant.now().minus(matchTimeout);

        Iterator<Map.Entry<String, Pending<Trade>>> trades = pendingTrades.entrySet().iterator();
        while (trades.hasNext()) {
            Map.Entry<String, Pending<Trade>> entry = trades.next();
            if (entry.getValue().receivedAt().isBefore(cutoff)) {
                trades.remove();
                raise(ReconBreak.of(entry.getKey(), BreakType.MISSING_SETTLEMENT,
                        "No settlement received within " + matchTimeout.toSeconds() + "s"));
            }
        }

        Iterator<Map.Entry<String, Pending<Settlement>>> settlements = pendingSettlements.entrySet().iterator();
        while (settlements.hasNext()) {
            Map.Entry<String, Pending<Settlement>> entry = settlements.next();
            if (entry.getValue().receivedAt().isBefore(cutoff)) {
                String settlementId = entry.getValue().event().settlementId();
                settlements.remove();
                raise(ReconBreak.of(entry.getKey(), BreakType.ORPHAN_SETTLEMENT,
                        "Settlement " + settlementId + " has no matching trade"));
            }
        }
    }

    private void raise(ReconBreak reconBreak) {
        breakCounts.merge(reconBreak.type(), 1L, Long::sum);
        log.warn("BREAK {} {}: {}", reconBreak.type(), reconBreak.tradeId(), reconBreak.details());
        breakPublisher.publish(reconBreak);
    }

    public synchronized ReconStats stats() {
        return new ReconStats(matchedCount, new HashMap<>(breakCounts),
                pendingTrades.size(), pendingSettlements.size());
    }

    public record ReconStats(long matched,
                             Map<BreakType, Long> breaks,
                             int pendingTrades,
                             int pendingSettlements) {
    }
}
