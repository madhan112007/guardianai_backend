package com.guardianai.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
public class LocalAgentService {

    public CompletableFuture<Map<String, Object>> callAnomalyAgent(Map<String, Object> transactionData) {
        return CompletableFuture.supplyAsync(() -> {
            double amount = ((Number) transactionData.getOrDefault("amount", 0)).doubleValue();
            String payeeVPA = (String) transactionData.getOrDefault("payeeVPA", "");
            
            // Anomaly detection logic
            double anomalyScore = 0.0;
            
            if (amount > 100000) anomalyScore = 0.9;
            else if (amount > 50000) anomalyScore = 0.6;
            else if (amount > 25000) anomalyScore = 0.3;
            else anomalyScore = 0.1;
            
            // Check for suspicious patterns
            if (payeeVPA.contains("unknown") || payeeVPA.length() < 5) {
                anomalyScore += 0.2;
            }
            
            Map<String, Object> response = new HashMap<>();
            response.put("score", Math.min(anomalyScore, 1.0));
            response.put("anomalies", anomalyScore > 0.5 ? 
                List.of("high_amount", "suspicious_pattern") : List.of());
            response.put("status", "analyzed");
            
            log.info("Anomaly Agent: Score={}", anomalyScore);
            return response;
        });
    }

    public CompletableFuture<Map<String, Object>> callMonitoringAgent(Map<String, Object> transactionData) {
        return CompletableFuture.supplyAsync(() -> {
            double amount = ((Number) transactionData.getOrDefault("amount", 0)).doubleValue();
            String deviceId = (String) transactionData.getOrDefault("deviceId", "");
            
            // Transaction monitoring logic
            String status = "CLEAN";
            
            if (amount > 200000) status = "BLOCKED";
            else if (amount > 100000) status = "SUSPICIOUS";
            else if (amount > 50000) status = "FLAGGED";
            
            // Check device patterns
            if (deviceId.contains("test") || deviceId.contains("unknown")) {
                if ("CLEAN".equals(status)) status = "FLAGGED";
            }
            
            Map<String, Object> response = new HashMap<>();
            response.put("status", status);
            response.put("result", status);
            response.put("flags", !"CLEAN".equals(status) ? 
                List.of("amount_check", "device_check") : List.of());
            response.put("monitoring_result", status);
            
            log.info("Monitoring Agent: Status={}", status);
            return response;
        });
    }

    public CompletableFuture<Map<String, Object>> callRiskScoringAgent(Map<String, Object> transactionData) {
        return CompletableFuture.supplyAsync(() -> {
            double amount = ((Number) transactionData.getOrDefault("amount", 0)).doubleValue();
            String location = (String) transactionData.getOrDefault("location", "");
            
            // Risk scoring logic
            double riskScore = 0.0;
            
            if (amount > 200000) riskScore = 0.95;
            else if (amount > 100000) riskScore = 0.8;
            else if (amount > 50000) riskScore = 0.5;
            else if (amount > 25000) riskScore = 0.3;
            else if (amount > 10000) riskScore = 0.15;
            else riskScore = 0.05;
            
            // Location-based risk
            if (location.isEmpty() || "unknown".equals(location)) {
                riskScore += 0.1;
            }
            
            String riskLevel = riskScore > 0.7 ? "HIGH" : 
                              riskScore > 0.4 ? "MEDIUM" : "LOW";
            
            Map<String, Object> response = new HashMap<>();
            response.put("riskScore", Math.min(riskScore, 1.0));
            response.put("risk_level", riskLevel);
            response.put("factors", riskScore > 0.5 ? 
                List.of("high_amount", "location_risk") : List.of("normal_profile"));
            
            log.info("Risk Scoring Agent: Score={}, Level={}", riskScore, riskLevel);
            return response;
        });
    }

    public CompletableFuture<Map<String, Object>> callDecisionAgent(Map<String, Object> transactionData, double riskScore) {
        return CompletableFuture.supplyAsync(() -> {
            double amount = ((Number) transactionData.getOrDefault("amount", 0)).doubleValue();
            
            // Decision logic
            String action;
            String message;
            String channel;
            
            // Determine channel
            if (amount < 10000) channel = "UPI";
            else if (amount < 100000) channel = "CARD";
            else channel = "NET_BANKING";
            
            // Decision based on risk score and amount
            if (amount > 200000 || riskScore > 0.9) {
                action = "BLOCK";
                message = "High risk transaction blocked";
            } else if (riskScore > 0.7 || amount > 100000) {
                action = "REVIEW";
                message = "Transaction requires manual review";
            } else {
                action = "ALLOW";
                message = "Low risk transaction allowed";
            }
            
            Map<String, Object> response = new HashMap<>();
            response.put("action", action);
            response.put("message", message);
            response.put("channel", channel);
            response.put("reason_codes", "BLOCK".equals(action) ? 
                List.of("HIGH_RISK") : List.of());
            
            log.info("Decision Agent: Action={}, Message={}", action, message);
            return response;
        });
    }
}