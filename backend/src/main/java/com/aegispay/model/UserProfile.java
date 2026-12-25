package com.aegispay.model;

import jakarta.persistence.*;

@Entity
public class UserProfile {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(unique = true)
    public String userId;
    public String name;
    public double avgAmount;
    public String homeCity;
    public String knownDevice;
    public String trustedContacts;   // comma separated UPI ids
    public boolean locked;
    public boolean unknownRecipientLock;
    public boolean nightFreeze;
}