package com.guardianai.backend.controller;

import com.guardianai.backend.service.UPIService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/upi")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = {"http://localhost:3000", "http://127.0.0.1:3000"}, 
             methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.OPTIONS},
             allowedHeaders = "*",
             allowCredentials = "true")
public class UPIController {

    private final UPIService upiService;

    @PostMapping("/transfer")
    public ResponseEntity<Map<String, Object>> processTransfer(@RequestBody Map<String, Object> request) {
        try {
            log.info("Processing UPI transfer request: {}", request);
            Map<String, Object> result = upiService.processUPITransaction(request);
            
            // Always return success=true for frontend, let frontend handle based on status
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.putAll(result);
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error processing UPI transfer", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "status", "ERROR",
                "message", "System error: " + e.getMessage()
            ));
        }
    }

    @RequestMapping(value = "/transfer", method = RequestMethod.OPTIONS)
    public ResponseEntity<?> handleOptions() {
        return ResponseEntity.ok().build();
    }
    
    @GetMapping("/balance/{vpa}")
    public ResponseEntity<Map<String, Object>> checkBalance(@PathVariable String vpa) {
        try {
            log.info("Checking balance for VPA: {}", vpa);
            Map<String, Object> result = upiService.checkAccountBalance(vpa);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error checking balance for VPA: {}", vpa, e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "Balance check failed: " + e.getMessage()
            ));
        }
    }
    
    @PostMapping("/capture-payment")
    public ResponseEntity<Map<String, Object>> capturePayment(@RequestBody Map<String, Object> request) {
        try {
            String paymentId = (String) request.get("paymentId");
            String orderId = (String) request.get("orderId");
            Double amount = ((Number) request.get("amount")).doubleValue();
            
            log.info("Capturing Razorpay payment: {} for order: {}", paymentId, orderId);
            
            Map<String, Object> captureResult = upiService.captureRazorpayPayment(paymentId, orderId, amount);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.putAll(captureResult);
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error capturing payment", e);
            return ResponseEntity.ok(Map.of(
                "success", false,
                "message", "Payment capture failed: " + e.getMessage()
            ));
        }
    }
}