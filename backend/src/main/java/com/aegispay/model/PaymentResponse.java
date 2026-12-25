package com.aegispay.model;

import java.util.ArrayList;
import java.util.List;

public class PaymentResponse {
    public String decision;
    public double riskScore, recipientScore, behaviorScore, urlScore;
    public String message;
    public boolean accountLocked;
    public List<String> reasons = new ArrayList<>();
}