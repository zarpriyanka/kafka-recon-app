package com.priyanka.recon.producer;

import com.priyanka.recon.producer.model.Settlement;
import com.priyanka.recon.producer.model.Trade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates a fake trade every few seconds and (usually) its settlement.
 * Some settlements are deliberately missing or wrong so the recon service
 * has breaks to find.
 *
 * Messages are keyed by tradeId, so a trade and its settlement always land
 * on the same partition number in their topics.
 */
@Component
public class TradeSimulator {

    private static final Logger log = LoggerFactory.getLogger(TradeSimulator.class);
    private static final List<String> SYMBOLS = List.of("AAPL", "MSFT", "GOOGL", "AMZN", "ORCL", "NVDA");

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String tradesTopic;
    private final String settlementsTopic;
    private final double missingSettlementRate;
    private final double mismatchRate;

    public TradeSimulator(KafkaTemplate<String, Object> kafkaTemplate,
                          @Value("${recon.topics.trades}") String tradesTopic,
                          @Value("${recon.topics.settlements}") String settlementsTopic,
                          @Value("${recon.simulator.missing-settlement-rate}") double missingSettlementRate,
                          @Value("${recon.simulator.mismatch-rate}") double mismatchRate) {
        this.kafkaTemplate = kafkaTemplate;
        this.tradesTopic = tradesTopic;
        this.settlementsTopic = settlementsTopic;
        this.missingSettlementRate = missingSettlementRate;
        this.mismatchRate = mismatchRate;
    }

    @Scheduled(fixedRateString = "${recon.simulator.interval-ms}")
    public void publishTradeAndSettlement() {
        ThreadLocalRandom random = ThreadLocalRandom.current();

        Trade trade = new Trade(
                "T-" + UUID.randomUUID().toString().substring(0, 8),
                SYMBOLS.get(random.nextInt(SYMBOLS.size())),
                random.nextBoolean() ? Trade.Side.BUY : Trade.Side.SELL,
                random.nextLong(10, 1000),
                BigDecimal.valueOf(random.nextDouble(50, 500)).setScale(2, RoundingMode.HALF_UP),
                Instant.now()
        );
        kafkaTemplate.send(tradesTopic, trade.tradeId(), trade);
        log.info("Sent trade {} {} {} @ {}", trade.tradeId(), trade.quantity(), trade.symbol(), trade.price());

        // Break type 1: settlement never arrives
        if (random.nextDouble() < missingSettlementRate) {
            log.warn("Simulating MISSING settlement for {}", trade.tradeId());
            return;
        }

        // Break type 2: settlement arrives with the wrong quantity
        long settledQty = trade.quantity();
        if (random.nextDouble() < mismatchRate) {
            settledQty = trade.quantity() - random.nextLong(1, 10);
            log.warn("Simulating QUANTITY MISMATCH for {}: {} vs {}", trade.tradeId(), trade.quantity(), settledQty);
        }

        Settlement settlement = new Settlement(
                "S-" + UUID.randomUUID().toString().substring(0, 8),
                trade.tradeId(),
                settledQty,
                trade.price().multiply(BigDecimal.valueOf(settledQty)),
                Instant.now()
        );
        kafkaTemplate.send(settlementsTopic, settlement.tradeId(), settlement);
    }
}
