package com.aegispay.model;

public class PaymentRequest {
    public String userId;
    public String recipientUpi;
    public double amount;
    public String link;            // optional payment/banking link
    public String deviceId;
    public String city;
    public boolean remoteAccess;   // simulated screen-share / remote-control flag
    public Integer simulatedHour;  // optional, to simulate night-time transfers
}