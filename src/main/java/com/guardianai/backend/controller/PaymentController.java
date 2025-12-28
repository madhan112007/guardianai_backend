package com.guardianai.backend.controller;

import com.guardianai.backend.service.FraudDetectionService;
import com.guardianai.backend.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PaymentController {

    private final FraudDetectionService fraudDetectionService;
    private final PaymentService paymentService;

    @PostMapping("/payment/process")
    public ResponseEntity<Map<String, Object>> processPayment(@RequestBody Map<String, Object> paymentData) {
        try {
            Map<String, Object> result = fraudDetectionService.performProactiveFraudCheck(paymentData);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/payment/capture")
    public ResponseEntity<Map<String, Object>> capturePayment(@RequestBody Map<String, Object> captureData) {
        try {
            String paymentId = (String) captureData.get("paymentId");
            double amount = ((Number) captureData.get("amount")).doubleValue();
            
            Map<String, Object> result = paymentService.capturePayment(paymentId, amount);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}