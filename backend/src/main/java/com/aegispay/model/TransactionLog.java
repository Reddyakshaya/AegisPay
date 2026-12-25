package com.aegispay.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class TransactionLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String userId;
    public String recipientUpi;
    public double amount;
    public String link;
    public double recipientScore, behaviorScore, urlScore, riskScore;
    public String decision;   // APPROVE, STEP_UP, BLOCK
    @Column(length = 1000)
    public String reasons;
    public LocalDateTime createdAt = LocalDateTime.now();
}