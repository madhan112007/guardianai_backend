package com.guardianai.backend.controller;

import com.guardianai.backend.service.OrkesService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/test")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class OrkesTestController {

    private final OrkesService orkesService;

    @PostMapping("/orkes")
    public ResponseEntity<Map<String, Object>> testOrkes(@RequestBody Map<String, Object> testData) {
        try {
            Map<String, Object> result = orkesService.executeWorkflow("fraud_detection_workflow", testData);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of(
                "error", e.getMessage(),
                "status", "Orkes workflow failed",
                "fallback", "Using direct agent calls"
            ));
        }
    }

    @GetMapping("/orkes/health")
    public ResponseEntity<Map<String, String>> orkesHealth() {
        return ResponseEntity.ok(Map.of(
            "status", "Testing Orkes connectivity",
            "workflow", "fraud_detection_workflow",
            "mode", "test"
        ));
    }
}