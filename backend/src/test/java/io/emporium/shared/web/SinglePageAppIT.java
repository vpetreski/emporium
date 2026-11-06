package io.emporium.shared.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.emporium.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class SinglePageAppIT {

    @Autowired
    MockMvc mvc;

    @Test
    void servesTheApplicationShellForClientSideRoutes() throws Exception {
        mvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<div id=\"root\">")));
        mvc.perform(get("/")).andExpect(status().isOk());
    }

    @Test
    void doesNotHideMissingFilesOrUnknownApiRoutes() throws Exception {
        mvc.perform(get("/assets/missing.js")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/unknown").with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }
}
