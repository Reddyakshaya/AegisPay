package com.aegispay.model;

import jakarta.persistence.*;

@Entity
public class BlacklistEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String type;   // UPI, ACCOUNT, PHONE, URL
    @Column(unique = true)
    public String value;
    public String reason;

    public BlacklistEntry() {}
    public BlacklistEntry(String type, String value, String reason) {
        this.type = type; this.value = value.toLowerCase(); this.reason = reason;
    }
}