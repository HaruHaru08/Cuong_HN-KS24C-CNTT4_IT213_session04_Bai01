package com.example.it213_al_integration_in_action_session04.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("cloud")
class SystemConfigControllerCloudTest {

    @Autowired
    private SystemConfigController systemConfigController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(systemConfigController).build();
    }

    @Test
    void testGetSystemConfig_CloudProfile() throws Exception {
        mockMvc.perform(get("/api/v1/incident/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationName").value("AI Logistics Incident Reporter"))
                .andExpect(jsonPath("$.activeProfile").value("cloud"))
                .andExpect(jsonPath("$.llmModelName").value("google/gemini-2.5-flash"))
                .andExpect(jsonPath("$.environment").value("CLOUD"))
                .andExpect(jsonPath("$.llmProvider").value("OpenRouter (Cloud Gateway)"));
    }
}
