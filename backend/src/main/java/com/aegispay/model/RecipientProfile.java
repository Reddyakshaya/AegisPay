package com.aegispay.model;

import jakarta.persistence.*;

@Entity
public class RecipientProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(unique = true)
    public String upiId;
    public int accountAgeDays;
    public int complaintCount;
    public int incoming24h;   // incoming transfers in last 24h (velocity)

    public RecipientProfile() {}
    public RecipientProfile(String upiId, int age, int complaints, int incoming) {
        this.upiId = upiId.toLowerCase(); this.accountAgeDays = age;
        this.complaintCount = complaints; this.incoming24h = incoming;
    }
}