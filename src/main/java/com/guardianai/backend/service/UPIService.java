package com.guardianai.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UPIService {

    private final WebClient webClient;
    private final FraudDetectionService fraudDetectionService;
    private final BankAccountService bankAccountService;
    private final ReceiverAnalysisService receiverAnalysisService;
    private final PaymentService paymentService;

    @Value("${fraud.risk.threshold:65.0}")
    private double riskThreshold;

    public Map<String, Object> processUPITransaction(Map<String, Object> upiRequest) {
        String transactionId = UUID.randomUUID().toString();
        
        try {
            log.info("Processing UPI transaction: {}", transactionId);
            
            // Step 1: Extract UPI transaction details
            Map<String, Object> transactionData = extractTransactionData(upiRequest, transactionId);
            String payerVPA = (String) transactionData.get("payerVPA");
            String payeeVPA = (String) transactionData.get("payeeVPA");
            double amount = ((Number) transactionData.get("amount")).doubleValue();
            
            // Step 2: Check payer account balance
            Map<String, Object> balanceCheck = bankAccountService.checkBalance(payerVPA);
            double availableBalance = ((Number) balanceCheck.get("balance")).doubleValue();
            
            if (availableBalance < amount) {
                return createFailureResponse(transactionId, "INSUFFICIENT_FUNDS", 
                    "Insufficient balance. Available: Rs." + String.format("%.2f", availableBalance) + 
                    ", Required: Rs." + String.format("%.2f", amount), amount);
            }
            
            // Step 3: Analyze receiver profile and history
            Map<String, Object> receiverAnalysis = receiverAnalysisService.analyzeReceiver(payeeVPA, amount);
            String receiverDecision = (String) receiverAnalysis.get("decision");
            double receiverRiskScore = ((Number) receiverAnalysis.get("riskScore")).doubleValue();
            
            if ("BLOCK".equals(receiverDecision)) {
                Map<String, Object> blockResponse = createBlockedResponse(transactionId, receiverRiskScore, "Receiver flagged as high risk", amount);
                blockResponse.put("receiverAnalysis", receiverAnalysis);
                blockResponse.put("agentAlerts", receiverAnalysis.get("alerts"));
                blockResponse.put("riskFactors", receiverAnalysis.get("riskFactors"));
                return blockResponse;
            }
            
            // Step 4: Proactive fraud detection using agents
            Map<String, Object> fraudResult = fraudDetectionService.performProactiveFraudCheck(transactionData);
            
            double riskScore = ((Number) fraudResult.getOrDefault("riskScore", 0.0)).doubleValue();
            String decision = (String) fraudResult.getOrDefault("decision", "BLOCK");
            
            // Step 5: Decision based on combined risk (receiver + fraud detection)
            double combinedRiskScore = Math.max(riskScore, receiverRiskScore);
            double riskPercentage = combinedRiskScore * 100;
            if (riskPercentage > riskThreshold || "BLOCK".equals(decision)) {
                Map<String, Object> blockResponse = createBlockedResponse(transactionId, combinedRiskScore, "High fraud risk detected", amount);
                // Add detailed fraud analysis
                blockResponse.put("fraudDetails", fraudResult.get("details"));
                blockResponse.put("receiverAnalysis", receiverAnalysis);
                List<String> combinedAlerts = new ArrayList<>();
                if (fraudResult.get("alerts") != null) {
                    combinedAlerts.addAll((List<String>) fraudResult.get("alerts"));
                }
                if (receiverAnalysis.get("alerts") != null) {
                    combinedAlerts.addAll((List<String>) receiverAnalysis.get("alerts"));
                }
                blockResponse.put("agentAlerts", combinedAlerts);
                
                List<String> combinedRiskFactors = new ArrayList<>();
                if (fraudResult.get("riskFactors") != null) {
                    combinedRiskFactors.addAll((List<String>) fraudResult.get("riskFactors"));
                }
                if (receiverAnalysis.get("riskFactors") != null) {
                    combinedRiskFactors.addAll((List<String>) receiverAnalysis.get("riskFactors"));
                }
                blockResponse.put("riskFactors", combinedRiskFactors);
                return blockResponse;
            }
            
            // Step 6: Create Razorpay order for approved transactions
            String receipt = "upi_" + transactionId;
            Map<String, Object> razorpayOrder = paymentService.createOrder(amount, "INR", receipt);
            
            // Step 7: Debit payer account
            Map<String, Object> debitResult = bankAccountService.debitAccount(payerVPA, amount);
            if (!"SUCCESS".equals(debitResult.get("status"))) {
                return createFailureResponse(transactionId, "DEBIT_FAILED", 
                    (String) debitResult.get("message"), amount);
            }
            
            // Step 8: Credit payee account (create if doesn't exist)
            if (!bankAccountService.hasAccount(payeeVPA)) {
                bankAccountService.createAccount(payeeVPA, 0.0);
            }
            Map<String, Object> creditResult = bankAccountService.creditAccount(payeeVPA, amount);
            
            // Step 9: Process through PSP and NPCI
            Map<String, Object> pspResponse = processThroughPSP(transactionData);
            
            if ("SUCCESS".equals(pspResponse.get("status"))) {
                Map<String, Object> successResponse = forwardToNPCI(transactionData, pspResponse);
                successResponse.put("debitDetails", debitResult);
                successResponse.put("creditDetails", creditResult);
                successResponse.put("payerBalance", debitResult.get("currentBalance"));
                successResponse.put("payeeBalance", creditResult.get("currentBalance"));
                successResponse.put("receiverAnalysis", receiverAnalysis);
                successResponse.put("razorpayOrder", razorpayOrder);
                successResponse.put("razorpayOrderId", razorpayOrder.get("orderId"));
                return successResponse;
            } else {
                // Rollback debit if PSP fails
                bankAccountService.creditAccount(payerVPA, amount);
                bankAccountService.debitAccount(payeeVPA, amount);
                return createFailureResponse(transactionId, "PSP_DECLINED", "PSP declined transaction", amount);
            }
            
        } catch (Exception e) {
            log.error("Error processing UPI transaction: {}", transactionId, e);
            return createFailureResponse(transactionId, "SYSTEM_ERROR", "System error occurred: " + e.getMessage(), 0.0);
        }
    }
    
    private Map<String, Object> extractTransactionData(Map<String, Object> upiRequest, String transactionId) {
        Map<String, Object> data = new HashMap<>();
        data.put("transactionId", transactionId);
        data.put("amount", upiRequest.get("amount"));
        data.put("payerVPA", upiRequest.get("payerVPA"));
        data.put("payeeVPA", upiRequest.get("payeeVPA"));
        data.put("merchantId", upiRequest.getOrDefault("merchantId", "RwhfZun9PeBpXh"));
        data.put("deviceId", upiRequest.get("deviceId"));
        data.put("location", upiRequest.get("location"));
        data.put("timestamp", java.time.Instant.now().toString());
        data.put("channel", "UPI");
        return data;
    }
    
    private Map<String, Object> processThroughPSP(Map<String, Object> transactionData) {
        // Simulate PSP processing (replace with actual PSP integration)
        Map<String, Object> pspResponse = new HashMap<>();
        pspResponse.put("status", "SUCCESS");
        pspResponse.put("pspTransactionId", "PSP_" + UUID.randomUUID().toString());
        pspResponse.put("timestamp", java.time.Instant.now().toString());
        
        log.info("PSP approved transaction: {}", transactionData.get("transactionId"));
        return pspResponse;
    }
    
    private Map<String, Object> forwardToNPCI(Map<String, Object> transactionData, Map<String, Object> pspResponse) {
        // Simulate NPCI processing (replace with actual NPCI integration)
        Map<String, Object> npciResponse = new HashMap<>();
        npciResponse.put("status", "SUCCESS");
        npciResponse.put("npciTransactionId", "NPCI_" + UUID.randomUUID().toString());
        npciResponse.put("upiTransactionId", transactionData.get("transactionId"));
        npciResponse.put("amount", transactionData.get("amount"));
        npciResponse.put("timestamp", java.time.Instant.now().toString());
        npciResponse.put("message", "Transaction completed successfully");
        
        log.info("NPCI processed transaction: {}", transactionData.get("transactionId"));
        return npciResponse;
    }
    
    private Map<String, Object> createFailureResponse(String transactionId, String errorCode, String reason, double amount) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "FAILED");
        response.put("transactionId", transactionId);
        response.put("upiTransactionId", transactionId);
        response.put("amount", amount);
        response.put("errorCode", errorCode);
        response.put("reason", reason);
        response.put("message", reason);
        response.put("timestamp", java.time.Instant.now().toString());
        
        log.warn("Transaction failed: {} - Code: {} - Reason: {}", transactionId, errorCode, reason);
        return response;
    }
    
    private Map<String, Object> createBlockedResponse(String transactionId, double riskScore, String reason, double amount) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "BLOCKED");
        response.put("transactionId", transactionId);
        response.put("upiTransactionId", transactionId);
        response.put("amount", amount);
        response.put("riskScore", riskScore);
        response.put("reason", reason);
        response.put("message", reason);
        response.put("timestamp", java.time.Instant.now().toString());
        
        log.warn("Transaction blocked: {} - Risk: {} - Reason: {}", transactionId, riskScore, reason);
        return response;
    }
    
    public Map<String, Object> checkAccountBalance(String vpa) {
        return bankAccountService.checkBalance(vpa);
    }
    
    public Map<String, Object> captureRazorpayPayment(String paymentId, String orderId, double amount) {
        try {
            Map<String, Object> captureResult = paymentService.capturePayment(paymentId, amount);
            
            Map<String, Object> response = new HashMap<>();
            response.put("status", "CAPTURED");
            response.put("paymentId", paymentId);
            response.put("orderId", orderId);
            response.put("amount", amount);
            response.put("captureDetails", captureResult);
            response.put("timestamp", java.time.Instant.now().toString());
            
            log.info("Razorpay payment captured: {} for amount: Rs.{}", paymentId, amount);
            return response;
        } catch (Exception e) {
            log.error("Error capturing Razorpay payment: {}", paymentId, e);
            throw new RuntimeException("Payment capture failed: " + e.getMessage());
        }
    }
}