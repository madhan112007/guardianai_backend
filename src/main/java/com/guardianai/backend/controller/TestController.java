package com.guardianai.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/test")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TestController {

    @PostMapping("/simple")
    public ResponseEntity<Map<String, Object>> simpleTest(@RequestBody Map<String, Object> request) {
        Map<String, Object> response = new HashMap<>();
        
        double amount = ((Number) request.get("amount")).doubleValue();
        
        // Simple risk logic for testing
        if (amount > 10000) {
            response.put("status", "BLOCKED");
            response.put("reason", "Amount too high");
            response.put("riskScore", 0.8);
        } else {
            response.put("status", "SUCCESS");
            response.put("upiTransactionId", "UPI_" + UUID.randomUUID().toString());
            response.put("amount", amount);
            response.put("riskScore", 0.2);
        }
        
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}