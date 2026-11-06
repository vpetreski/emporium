package io.emporium.shared.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.emporium.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMetrics
class OperationsIT {

    @Autowired
    MockMvc mvc;

    @Test
    void exposesLivenessAndReadinessProbes() throws Exception {
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void exposesPrometheusMetrics() throws Exception {
        mvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("jvm_memory_used_bytes")));
    }

    @Test
    void echoesOrCreatesARequestIdAndPutsItInProblems() throws Exception {
        mvc.perform(get("/api/v1/products/not-a-uuid").header(RequestIdFilter.HEADER, "trace-123"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(RequestIdFilter.HEADER, "trace-123"))
                .andExpect(jsonPath("$.requestId").value("trace-123"));
        mvc.perform(get("/api/v1/auth/session").header(RequestIdFilter.HEADER, "bad id with spaces"))
                .andExpect(header().string(RequestIdFilter.HEADER, matchesPattern("[0-9a-f-]{36}")));
    }
}
