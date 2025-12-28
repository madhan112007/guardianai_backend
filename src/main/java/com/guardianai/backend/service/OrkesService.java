package com.guardianai.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrkesService {

    private final WebClient webClient;

    @Value("${orkes.conductor.server.url}")
    private String orkesServerUrl;

    @Value("${orkes.conductor.key.id}")
    private String keyId;

    @Value("${orkes.conductor.key.secret}")
    private String keySecret;

    public Map<String, Object> executeWorkflow(String workflowName, Map<String, Object> input) {
        try {
            String workflowId = UUID.randomUUID().toString();
            
            log.info("Starting Orkes workflow: {} with credentials: {}:{}", workflowName, keyId, keySecret.substring(0, 10) + "...");
            
            // Start workflow execution using proper Orkes format
            Map<String, Object> workflowRequest = new HashMap<>();
            workflowRequest.put("name", workflowName);
            workflowRequest.put("version", 1);
            workflowRequest.put("correlationId", workflowId);
            workflowRequest.put("input", input);

            // Use proper authentication format: keyId:keySecret
            String authHeader = keyId + ":" + keySecret;
            
            Map<String, Object> startResponse = webClient.post()
                .uri(orkesServerUrl + "/workflow")
                .header("X-Authorization", authHeader)
                .header("Content-Type", "application/json")
                .bodyValue(workflowRequest)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

            if (startResponse != null && startResponse.containsKey("workflowId")) {
                String executionId = (String) startResponse.get("workflowId");
                log.info("Workflow started with execution ID: {}", executionId);
                return pollWorkflowCompletion(executionId);
            } else {
                log.error("Failed to start workflow: {}", startResponse);
                return createErrorResponse("Failed to start workflow");
            }

        } catch (Exception e) {
            log.error("Error executing Orkes workflow: {}", e.getMessage());
            return createErrorResponse(e.getMessage());
        }
    }

    private Map<String, Object> pollWorkflowCompletion(String workflowId) {
        int maxAttempts = 30;
        int attempt = 0;

        while (attempt < maxAttempts) {
            try {
                String authHeader = keyId + ":" + keySecret;
                
                Map<String, Object> status = webClient.get()
                    .uri(orkesServerUrl + "/workflow/" + workflowId)
                    .header("X-Authorization", authHeader)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();

                if (status != null) {
                    String workflowStatus = (String) status.get("status");
                    
                    if ("COMPLETED".equals(workflowStatus)) {
                        log.info("Workflow completed successfully: {}", workflowId);
                        Map<String, Object> output = (Map<String, Object>) status.get("output");
                        return output != null ? output : new HashMap<>();
                    } else if ("FAILED".equals(workflowStatus) || "TERMINATED".equals(workflowStatus)) {
                        log.error("Workflow failed: {} - Status: {}", workflowId, workflowStatus);
                        return createErrorResponse("Workflow execution failed: " + workflowStatus);
                    }
                }

                Thread.sleep(1000);
                attempt++;

            } catch (Exception e) {
                log.error("Error polling workflow status: {}", e.getMessage());
                break;
            }
        }

        log.warn("Workflow polling timeout: {}", workflowId);
        return createErrorResponse("Workflow execution timeout");
    }

    private Map<String, Object> createErrorResponse(String error) {
        Map<String, Object> response = new HashMap<>();
        response.put("decision", "BLOCK");
        response.put("riskScore", 1.0);
        response.put("error", error);
        response.put("alerts", java.util.List.of("⚠️ Orkes Error: " + error));
        response.put("riskFactors", java.util.List.of("Workflow execution failed - blocking for security"));
        return response;
    }
}