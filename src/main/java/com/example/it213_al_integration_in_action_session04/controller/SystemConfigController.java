package com.example.it213_al_integration_in_action_session04.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Controller doi soat cau hinh he thong va thong tin model LLM theo profile hoat dong.
 */
@RestController
@RequestMapping("/api/v1/incident")
public class SystemConfigController {

    private final Environment environment;

    @Value("${spring.application.name:AI Logistics Incident Reporter}")
    private String applicationName;

    @Value("${spring.ai.openai.chat.options.model:qwen2.5-coder:7b}")
    private String llmModelName;

    @Value("${spring.ai.openai.base-url:http://localhost:11434/v1}")
    private String baseUrl;

    @Value("${app.llm.provider:Unknown}")
    private String llmProvider;

    @Value("${app.llm.environment:LOCAL}")
    private String environmentName;

    @Value("${spring.ai.openai.api-key:N/A}")
    private String apiKey;

    public SystemConfigController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getSystemConfig() {
        Map<String, Object> configDetails = new LinkedHashMap<>();
        
        // Profiles info
        String[] activeProfiles = environment.getActiveProfiles();
        String currentActiveProfile = (activeProfiles.length > 0) ? String.join(", ", activeProfiles) : "default (local)";

        configDetails.put("applicationName", applicationName);
        configDetails.put("activeProfile", currentActiveProfile);
        configDetails.put("environment", environmentName);
        configDetails.put("llmProvider", llmProvider);
        configDetails.put("llmModelName", llmModelName);
        configDetails.put("baseUrl", baseUrl);
        configDetails.put("apiKeyConfigured", apiKey != null && !apiKey.isBlank() && !apiKey.equals("N/A"));
        configDetails.put("timestamp", LocalDateTime.now().toString());

        return ResponseEntity.ok(configDetails);
    }
}
