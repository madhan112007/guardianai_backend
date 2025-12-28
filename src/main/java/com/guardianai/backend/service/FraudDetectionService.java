package com.guardianai.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class FraudDetectionService {

    private final LocalAgentService localAgentService;

    public Map<String, Object> performProactiveFraudCheck(Map<String, Object> transactionData) {
        log.info("Starting local agent fraud detection");
        
        Map<String, Object> result = new HashMap<>();
        java.util.List<String> alerts = new java.util.ArrayList<>();
        java.util.List<String> riskFactors = new java.util.ArrayList<>();
        
        double amount = ((Number) transactionData.getOrDefault("amount", 0)).doubleValue();
        
        // Allow small amounts without extensive checking
        if (amount <= 5000) {
            result.put("decision", "ALLOW");
            result.put("riskScore", 0.1);
            result.put("alerts", java.util.List.of());
            result.put("riskFactors", java.util.List.of("Low amount transaction - minimal risk"));
            return result;
        }
        
        // Block very high amounts
        if (amount > 100000) {
            alerts.add("High Amount Block: Transaction exceeds Rs.1,00,000");
            riskFactors.add("High amount transaction blocked: Rs." + String.format("%.0f", amount));
            result.put("decision", "BLOCK");
            result.put("riskScore", 0.9);
            result.put("alerts", alerts);
            result.put("riskFactors", riskFactors);
            return result;
        }
        
        try {
            log.info("Calling local fraud detection agents for amount: {}", amount);
            
            // Call all agents using local implementations
            CompletableFuture<Map<String, Object>> anomalyFuture = localAgentService.callAnomalyAgent(transactionData);
            CompletableFuture<Map<String, Object>> monitoringFuture = localAgentService.callMonitoringAgent(transactionData);
            CompletableFuture<Map<String, Object>> riskFuture = localAgentService.callRiskScoringAgent(transactionData);
            
            // Wait for all agents
            CompletableFuture.allOf(anomalyFuture, monitoringFuture, riskFuture).get();
            
            // Get agent results
            Map<String, Object> anomalyResult = anomalyFuture.get();
            Map<String, Object> monitoringResult = monitoringFuture.get();
            Map<String, Object> riskResult = riskFuture.get();
            
            double anomalyScore = ((Number) anomalyResult.get("score")).doubleValue();
            double riskScore = ((Number) riskResult.get("riskScore")).doubleValue();
            String monitoringStatus = (String) monitoringResult.get("status");
            
            log.info("Agent results - Anomaly: {}, Risk: {}, Monitoring: {}", anomalyScore, riskScore, monitoringStatus);
            
            // Decision Agent
            CompletableFuture<Map<String, Object>> decisionFuture = localAgentService.callDecisionAgent(transactionData, riskScore);
            Map<String, Object> decisionResult = decisionFuture.get();
            
            String action = (String) decisionResult.get("action");
            String decisionMessage = (String) decisionResult.get("message");
            
            // Build alerts only if there are issues
            if (anomalyScore > 0.5) {
                alerts.add("Agent 1 - Anomaly Detection: Suspicious patterns detected");
                riskFactors.add("Anomaly score: " + String.format("%.1f%%", anomalyScore * 100));
            }
            
            if ("SUSPICIOUS".equals(monitoringStatus) || "FLAGGED".equals(monitoringStatus)) {
                alerts.add("Agent 2 - Transaction Monitor: Suspicious activity flagged");
                riskFactors.add("Monitoring status: " + monitoringStatus);
            }
            
            if (riskScore > 0.6) {
                alerts.add("Agent 3 - Risk Scoring: Elevated risk detected");
                riskFactors.add("Risk score: " + String.format("%.1f%%", riskScore * 100));
            }
            
            if ("BLOCK".equals(action)) {
                alerts.add("Agent 4 - Decision: " + decisionMessage);
                riskFactors.add("Decision agent recommends blocking");
            }
            
            result.put("decision", action);
            result.put("riskScore", riskScore);
            result.put("alerts", alerts);
            result.put("riskFactors", riskFactors);
            result.put("details", Map.of(
                "orchestratedBy", "Local Agent System",
                "agentsExecuted", 4,
                "anomalyScore", anomalyScore,
                "monitoringStatus", monitoringStatus,
                "decisionMessage", decisionMessage
            ));
            
            log.info("Local agent orchestration completed - Decision: {}, Risk: {}", action, riskScore);
            return result;
            
        } catch (Exception e) {
            log.error("Error in agent orchestration, blocking for security", e);
            alerts.add("System Error: Agent orchestration failed");
            riskFactors.add("System error occurred - blocking for security");
            result.put("decision", "BLOCK");
            result.put("riskScore", 1.0);
            result.put("alerts", alerts);
            result.put("riskFactors", riskFactors);
            return result;
        }
    }
}