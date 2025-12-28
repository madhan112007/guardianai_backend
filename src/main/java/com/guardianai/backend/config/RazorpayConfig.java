package com.guardianai.backend.config;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class RazorpayConfig {

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    @Bean
    public RazorpayClient razorpayClient() throws RazorpayException {
        try {
            // Check if we have valid credentials
            if ("rzp_test_your_key_id".equals(keyId) || keyId == null || keyId.isEmpty() ||
                "your_secret_key".equals(keySecret) || keySecret == null || keySecret.isEmpty()) {
                log.warn("Invalid Razorpay credentials detected, creating client with dummy values for mock mode");
                // Create client with dummy values - PaymentService will handle mock responses
                return new RazorpayClient("rzp_test_dummy", "dummy_secret");
            }
            
            log.info("Creating Razorpay client with key: {}", keyId);
            return new RazorpayClient(keyId, keySecret);
        } catch (Exception e) {
            log.error("Error creating Razorpay client, using dummy client for mock mode", e);
            return new RazorpayClient("rzp_test_dummy", "dummy_secret");
        }
    }
}