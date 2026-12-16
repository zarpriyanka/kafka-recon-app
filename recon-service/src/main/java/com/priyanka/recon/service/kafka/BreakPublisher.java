package com.priyanka.recon.service.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.priyanka.recon.service.model.ReconBreak;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

/**
 * Publishes breaks to the recon-breaks topic and keeps the most recent open
 * ones in memory so the REST API can show and resolve them.
 */
@Component
public class BreakPublisher {

    private static final Logger log = LoggerFactory.getLogger(BreakPublisher.class);
    private static final int MAX_RECENT = 500;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String breaksTopic;
    private final Deque<ReconBreak> recentBreaks = new ArrayDeque<>();

    public BreakPublisher(KafkaTemplate<String, String> kafkaTemplate,
                          ObjectMapper objectMapper,
                          @Value("${recon.topics.breaks}") String breaksTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.breaksTopic = breaksTopic;
    }

    public void publish(ReconBreak reconBreak) {
        try {
            String json = objectMapper.writeValueAsString(reconBreak);
            kafkaTemplate.send(breaksTopic, reconBreak.tradeId(), json);
        } catch (JsonProcessingException e) {
            log.error("Could not serialize break {}", reconBreak.breakId(), e);
        }

        synchronized (recentBreaks) {
            recentBreaks.addFirst(reconBreak);
            if (recentBreaks.size() > MAX_RECENT) {
                recentBreaks.removeLast();
            }
        }
    }

    public List<ReconBreak> recentBreaks() {
        synchronized (recentBreaks) {
            return List.copyOf(recentBreaks);
        }
    }

    /** Removes a break from the open list. Empty if no open break has this id. */
    public Optional<ReconBreak> resolve(String breakId) {
        synchronized (recentBreaks) {
            Iterator<ReconBreak> it = recentBreaks.iterator();
            while (it.hasNext()) {
                ReconBreak candidate = it.next();
                if (candidate.breakId().equals(breakId)) {
                    it.remove();
                    return Optional.of(candidate);
                }
            }
            return Optional.empty();
        }
    }
}
