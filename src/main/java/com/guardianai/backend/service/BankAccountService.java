package com.guardianai.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class BankAccountService {

    // Simulated bank accounts with balances
    private final Map<String, Double> accountBalances = new ConcurrentHashMap<>();
    
    public BankAccountService() {
        // Initialize with some test accounts
        accountBalances.put("user@paytm", 25000.0);
        accountBalances.put("test@paytm", 50000.0);
        accountBalances.put("demo@paytm", 10000.0);
    }
    
    public Map<String, Object> checkBalance(String vpa) {
        Map<String, Object> result = new HashMap<>();
        Double balance = accountBalances.getOrDefault(vpa, 0.0);
        
        result.put("vpa", vpa);
        result.put("balance", balance);
        result.put("status", "SUCCESS");
        
        log.info("Balance check for {}: Rs.{}", vpa, balance);
        return result;
    }
    
    public Map<String, Object> debitAccount(String vpa, double amount) {
        Map<String, Object> result = new HashMap<>();
        Double currentBalance = accountBalances.getOrDefault(vpa, 0.0);
        
        if (currentBalance < amount) {
            result.put("status", "INSUFFICIENT_FUNDS");
            result.put("message", "Insufficient balance. Available: Rs." + String.format("%.2f", currentBalance));
            result.put("currentBalance", currentBalance);
            log.warn("Insufficient funds for {}: Required Rs.{}, Available Rs.{}", vpa, amount, currentBalance);
            return result;
        }
        
        // Debit the amount
        double newBalance = currentBalance - amount;
        accountBalances.put(vpa, newBalance);
        
        result.put("status", "SUCCESS");
        result.put("message", "Amount debited successfully");
        result.put("debitedAmount", amount);
        result.put("previousBalance", currentBalance);
        result.put("currentBalance", newBalance);
        
        log.info("Debited Rs.{} from {}: New balance Rs.{}", amount, vpa, newBalance);
        return result;
    }
    
    public Map<String, Object> creditAccount(String vpa, double amount) {
        Map<String, Object> result = new HashMap<>();
        Double currentBalance = accountBalances.getOrDefault(vpa, 0.0);
        
        // Credit the amount
        double newBalance = currentBalance + amount;
        accountBalances.put(vpa, newBalance);
        
        result.put("status", "SUCCESS");
        result.put("message", "Amount credited successfully");
        result.put("creditedAmount", amount);
        result.put("previousBalance", currentBalance);
        result.put("currentBalance", newBalance);
        
        log.info("Credited Rs.{} to {}: New balance Rs.{}", amount, vpa, newBalance);
        return result;
    }
    
    public boolean hasAccount(String vpa) {
        return accountBalances.containsKey(vpa);
    }
    
    public void createAccount(String vpa, double initialBalance) {
        accountBalances.put(vpa, initialBalance);
        log.info("Created account for {} with initial balance Rs.{}", vpa, initialBalance);
    }
}