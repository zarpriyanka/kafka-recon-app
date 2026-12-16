package com.priyanka.recon.service.security;

import com.priyanka.recon.service.api.ReconController;
import com.priyanka.recon.service.engine.ReconEngine;
import com.priyanka.recon.service.kafka.BreakPublisher;
import com.priyanka.recon.service.model.BreakType;
import com.priyanka.recon.service.model.ReconBreak;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks who can call what. Needs neither Kafka nor a .env file. */
@WebMvcTest(controllers = ReconController.class, properties = {
        "recon.security.analyst-password=test-analyst",
        "recon.security.admin-password=test-admin"
})
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ReconEngine engine;

    @MockBean
    private BreakPublisher breakPublisher;

    @Test
    void noLoginIsRejected() throws Exception {
        mvc.perform(get("/breaks")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(get("/breaks").with(httpBasic("analyst", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void analystCanReadBreaks() throws Exception {
        mvc.perform(get("/breaks").with(httpBasic("analyst", "test-analyst")))
                .andExpect(status().isOk());
    }

    @Test
    void analystCannotResolve() throws Exception {
        mvc.perform(post("/breaks/B-1/resolve").with(httpBasic("analyst", "test-analyst")))
                .andExpect(status().isForbidden());
        verify(breakPublisher, never()).resolve(any());
    }

    @Test
    void adminCanResolve() throws Exception {
        when(breakPublisher.resolve("B-1")).thenReturn(Optional.of(
                ReconBreak.of("T-1", BreakType.QUANTITY_MISMATCH, "Traded qty 10, settled qty 9")));
        mvc.perform(post("/breaks/B-1/resolve").with(httpBasic("admin", "test-admin")))
                .andExpect(status().isOk());
    }

    @Test
    void resolvingUnknownBreakIsNotFound() throws Exception {
        when(breakPublisher.resolve("B-404")).thenReturn(Optional.empty());
        mvc.perform(post("/breaks/B-404/resolve").with(httpBasic("admin", "test-admin")))
                .andExpect(status().isNotFound());
    }
}
