package com.guardianai.backend.service;

import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final RazorpayClient razorpayClient;
    
    @Value("${razorpay.key.id}")
    private String keyId;

    public Map<String, Object> createOrder(double amount, String currency, String receipt) {
        try {
            // Check if we have valid credentials
            if ("rzp_test_your_key_id".equals(keyId) || keyId == null || keyId.isEmpty()) {
                log.warn("Using mock Razorpay order creation - invalid credentials");
                return createMockOrder(amount, currency, receipt);
            }
            
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", (int)(amount * 100));
            orderRequest.put("currency", currency);
            orderRequest.put("receipt", receipt);

            Order order = razorpayClient.orders.create(orderRequest);
            
            Map<String, Object> response = new HashMap<>();
            response.put("orderId", order.get("id"));
            response.put("amount", order.get("amount"));
            response.put("currency", order.get("currency"));
            response.put("status", order.get("status"));
            
            log.info("Created Razorpay order: {}", order.get("id").toString());
            return response;
            
        } catch (Exception e) {
            log.error("Error creating Razorpay order, using mock order", e);
            return createMockOrder(amount, currency, receipt);
        }
    }

    public Map<String, Object> capturePayment(String paymentId, double amount) {
        try {
            // Check if we have valid credentials
            if ("rzp_test_your_key_id".equals(keyId) || keyId == null || keyId.isEmpty()) {
                log.warn("Using mock payment capture - invalid credentials");
                return createMockCapture(paymentId, amount);
            }
            
            Payment payment = razorpayClient.payments.fetch(paymentId);
            
            JSONObject captureRequest = new JSONObject();
            captureRequest.put("amount", (int)(amount * 100));
            
            Payment capturedPayment = razorpayClient.payments.capture(paymentId, captureRequest);
            
            Map<String, Object> response = new HashMap<>();
            response.put("paymentId", capturedPayment.get("id"));
            response.put("status", capturedPayment.get("status"));
            response.put("amount", capturedPayment.get("amount"));
            
            log.info("Captured payment: {}", paymentId);
            return response;
            
        } catch (Exception e) {
            log.error("Error capturing payment, using mock capture: {}", paymentId, e);
            return createMockCapture(paymentId, amount);
        }
    }
    
    private Map<String, Object> createMockOrder(double amount, String currency, String receipt) {
        Map<String, Object> response = new HashMap<>();
        response.put("orderId", "order_mock_" + UUID.randomUUID().toString().substring(0, 8));
        response.put("amount", (int)(amount * 100));
        response.put("currency", currency);
        response.put("status", "created");
        response.put("receipt", receipt);
        response.put("mock", true);
        
        log.info("Created mock Razorpay order for amount: Rs.{}", amount);
        return response;
    }
    
    private Map<String, Object> createMockCapture(String paymentId, double amount) {
        Map<String, Object> response = new HashMap<>();
        response.put("paymentId", paymentId);
        response.put("status", "captured");
        response.put("amount", (int)(amount * 100));
        response.put("mock", true);
        
        log.info("Mock captured payment: {} for amount: Rs.{}", paymentId, amount);
        return response;
    }
}