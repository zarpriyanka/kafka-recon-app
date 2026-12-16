package com.priyanka.recon.service.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyanka.recon.service.engine.ReconEngine;
import com.priyanka.recon.service.model.Settlement;
import com.priyanka.recon.service.model.Trade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Reads JSON messages from the two input topics and hands them to the engine. */
@Component
public class ReconListeners {

    private static final Logger log = LoggerFactory.getLogger(ReconListeners.class);

    private final ReconEngine engine;
    private final ObjectMapper objectMapper;

    public ReconListeners(ReconEngine engine, ObjectMapper objectMapper) {
        this.engine = engine;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${recon.topics.trades}")
    public void onTrade(String json) {
        try {
            engine.onTrade(objectMapper.readValue(json, Trade.class));
        } catch (JsonProcessingException e) {
            log.error("Skipping malformed trade message: {}", json, e);
        }
    }

    @KafkaListener(topics = "${recon.topics.settlements}")
    public void onSettlement(String json) {
        try {
            engine.onSettlement(objectMapper.readValue(json, Settlement.class));
        } catch (JsonProcessingException e) {
            log.error("Skipping malformed settlement message: {}", json, e);
        }
    }
}
