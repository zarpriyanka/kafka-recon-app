package com.priyanka.recon.service.api;

import com.priyanka.recon.service.engine.ReconEngine;
import com.priyanka.recon.service.kafka.BreakPublisher;
import com.priyanka.recon.service.model.ReconBreak;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

@RestController
public class ReconController {

    private static final Logger log = LoggerFactory.getLogger(ReconController.class);

    private final ReconEngine engine;
    private final BreakPublisher breakPublisher;

    public ReconController(ReconEngine engine, BreakPublisher breakPublisher) {
        this.engine = engine;
        this.breakPublisher = breakPublisher;
    }

    /** Most recent open breaks, newest first. */
    @GetMapping("/breaks")
    public List<ReconBreak> breaks() {
        return breakPublisher.recentBreaks();
    }

    /** Matched count, breaks by type, and how many items are still waiting. */
    @GetMapping("/stats")
    public ReconEngine.ReconStats stats() {
        return engine.stats();
    }

    /** Admin only: closes a break and logs who closed it. */
    @PostMapping("/breaks/{breakId}/resolve")
    public ResponseEntity<ReconBreak> resolve(@PathVariable("breakId") String breakId, Principal principal) {
        Optional<ReconBreak> resolved = breakPublisher.resolve(breakId);
        resolved.ifPresent(b ->
                log.info("RESOLVED {} (trade {}) by {}", b.breakId(), b.tradeId(), principal.getName()));
        return ResponseEntity.of(resolved);
    }
}
