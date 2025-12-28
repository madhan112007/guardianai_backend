package com.guardianai.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class ReceiverAnalysisService {

    // Simulated database of receiver profiles
    private final Map<String, ReceiverProfile> receiverProfiles = new ConcurrentHashMap<>();
    
    public ReceiverAnalysisService() {
        // Initialize with some test data
        initializeTestData();
    }
    
    public Map<String, Object> analyzeReceiver(String payeeVPA, double transactionAmount) {
        log.info("Analyzing receiver: {} for amount: Rs.{}", payeeVPA, transactionAmount);
        
        ReceiverProfile profile = receiverProfiles.getOrDefault(payeeVPA, createNewProfile(payeeVPA));
        
        Map<String, Object> analysis = new HashMap<>();
        List<String> riskFactors = new ArrayList<>();
        List<String> alerts = new ArrayList<>();
        double riskScore = 0.0;
        
        // 1. Check spam reports
        int spamReports = profile.getSpamReports();
        if (spamReports > 10) {
            riskScore += 0.8;
            alerts.add("HIGH RISK: Receiver has " + spamReports + " spam reports");
            riskFactors.add("Multiple spam complaints filed against this VPA");
        } else if (spamReports > 5) {
            riskScore += 0.4;
            alerts.add("MEDIUM RISK: Receiver has " + spamReports + " spam reports");
            riskFactors.add("Some spam complaints reported for this VPA");
        }
        
        // 2. Analyze transaction patterns
        List<Transaction> recentTransactions = profile.getRecentTransactions();
        if (!recentTransactions.isEmpty()) {
            double avgAmount = recentTransactions.stream()
                .mapToDouble(Transaction::getAmount)
                .average().orElse(0.0);
            
            // Check for unusual amount patterns
            if (transactionAmount > avgAmount * 10) {
                riskScore += 0.6;
                alerts.add("ANOMALY: Transaction amount significantly higher than receiver's usual pattern");
                riskFactors.add("Amount is " + String.format("%.1fx", transactionAmount/avgAmount) + " higher than average");
            }
            
            // Check transaction frequency
            long todayTransactions = recentTransactions.stream()
                .filter(t -> t.getTimestamp().toLocalDate().equals(LocalDateTime.now().toLocalDate()))
                .count();
            
            if (todayTransactions > 50) {
                riskScore += 0.7;
                alerts.add("HIGH FREQUENCY: Receiver has " + todayTransactions + " transactions today");
                riskFactors.add("Unusually high transaction frequency detected");
            } else if (todayTransactions > 20) {
                riskScore += 0.3;
                alerts.add("MEDIUM FREQUENCY: Receiver has " + todayTransactions + " transactions today");
                riskFactors.add("Above normal transaction frequency");
            }
        }
        
        // 3. Check account age and verification
        if (profile.getAccountAge() < 30) {
            riskScore += 0.4;
            alerts.add("NEW ACCOUNT: Receiver account is only " + profile.getAccountAge() + " days old");
            riskFactors.add("Recently created account - limited transaction history");
        }
        
        if (!profile.isVerified()) {
            riskScore += 0.3;
            riskFactors.add("Unverified account - identity not confirmed");
        }
        
        // 4. Check for blacklisted patterns
        if (profile.isBlacklisted()) {
            riskScore = 1.0;
            alerts.add("BLACKLISTED: Receiver is on fraud blacklist");
            riskFactors.add("Account flagged for fraudulent activities");
        }
        
        // 5. Behavioral analysis
        if (profile.hasNightTimeActivity() && isNightTime()) {
            riskScore += 0.2;
            riskFactors.add("Unusual timing - transaction during suspicious hours");
        }
        
        // Update profile with new transaction
        profile.addTransaction(new Transaction(transactionAmount, LocalDateTime.now()));
        receiverProfiles.put(payeeVPA, profile);
        
        // Determine final decision
        String decision = riskScore > 0.7 ? "BLOCK" : riskScore > 0.4 ? "REVIEW" : "ALLOW";
        String riskLevel = riskScore > 0.7 ? "HIGH" : riskScore > 0.4 ? "MEDIUM" : "LOW";
        
        analysis.put("decision", decision);
        analysis.put("riskScore", Math.min(riskScore, 1.0));
        analysis.put("riskLevel", riskLevel);
        analysis.put("alerts", alerts);
        analysis.put("riskFactors", riskFactors);
        analysis.put("receiverProfile", Map.of(
            "vpa", payeeVPA,
            "spamReports", spamReports,
            "accountAge", profile.getAccountAge(),
            "verified", profile.isVerified(),
            "totalTransactions", recentTransactions.size(),
            "avgTransactionAmount", recentTransactions.isEmpty() ? 0 : 
                recentTransactions.stream().mapToDouble(Transaction::getAmount).average().orElse(0.0)
        ));
        
        log.info("Receiver analysis completed - VPA: {}, Risk: {}, Decision: {}", payeeVPA, riskScore, decision);
        return analysis;
    }
    
    private ReceiverProfile createNewProfile(String vpa) {
        ReceiverProfile profile = new ReceiverProfile();
        profile.setVpa(vpa);
        profile.setAccountAge(new Random().nextInt(365) + 1); // Random age 1-365 days
        profile.setVerified(new Random().nextBoolean());
        profile.setSpamReports(new Random().nextInt(3)); // 0-2 spam reports for new accounts
        profile.setBlacklisted(false);
        return profile;
    }
    
    private void initializeTestData() {
        // Suspicious account
        ReceiverProfile suspicious = new ReceiverProfile();
        suspicious.setVpa("suspicious@paytm");
        suspicious.setSpamReports(15);
        suspicious.setAccountAge(10);
        suspicious.setVerified(false);
        suspicious.setBlacklisted(false);
        receiverProfiles.put("suspicious@paytm", suspicious);
        
        // Blacklisted account
        ReceiverProfile blacklisted = new ReceiverProfile();
        blacklisted.setVpa("fraud@paytm");
        blacklisted.setSpamReports(25);
        blacklisted.setAccountAge(5);
        blacklisted.setVerified(false);
        blacklisted.setBlacklisted(true);
        receiverProfiles.put("fraud@paytm", blacklisted);
        
        // Legitimate account
        ReceiverProfile legitimate = new ReceiverProfile();
        legitimate.setVpa("merchant@okaxis");
        legitimate.setSpamReports(1);
        legitimate.setAccountAge(180);
        legitimate.setVerified(true);
        legitimate.setBlacklisted(false);
        receiverProfiles.put("merchant@okaxis", legitimate);
    }
    
    private boolean isNightTime() {
        int hour = LocalDateTime.now().getHour();
        return hour >= 23 || hour <= 5;
    }
    
    // Inner classes for data structures
    private static class ReceiverProfile {
        private String vpa;
        private int spamReports;
        private int accountAge;
        private boolean verified;
        private boolean blacklisted;
        private List<Transaction> recentTransactions = new ArrayList<>();
        
        public void addTransaction(Transaction transaction) {
            recentTransactions.add(0, transaction);
            if (recentTransactions.size() > 100) {
                recentTransactions = recentTransactions.subList(0, 100);
            }
        }
        
        public boolean hasNightTimeActivity() {
            return recentTransactions.stream()
                .anyMatch(t -> {
                    int hour = t.getTimestamp().getHour();
                    return hour >= 23 || hour <= 5;
                });
        }
        
        // Getters and setters
        public String getVpa() { return vpa; }
        public void setVpa(String vpa) { this.vpa = vpa; }
        public int getSpamReports() { return spamReports; }
        public void setSpamReports(int spamReports) { this.spamReports = spamReports; }
        public int getAccountAge() { return accountAge; }
        public void setAccountAge(int accountAge) { this.accountAge = accountAge; }
        public boolean isVerified() { return verified; }
        public void setVerified(boolean verified) { this.verified = verified; }
        public boolean isBlacklisted() { return blacklisted; }
        public void setBlacklisted(boolean blacklisted) { this.blacklisted = blacklisted; }
        public List<Transaction> getRecentTransactions() { return recentTransactions; }
    }
    
    private static class Transaction {
        private double amount;
        private LocalDateTime timestamp;
        
        public Transaction(double amount, LocalDateTime timestamp) {
            this.amount = amount;
            this.timestamp = timestamp;
        }
        
        public double getAmount() { return amount; }
        public LocalDateTime getTimestamp() { return timestamp; }
    }
}