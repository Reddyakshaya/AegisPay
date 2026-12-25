package com.aegispay.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import java.util.*;

/** Calls the Python FastAPI ML service; falls back to simple rules if it is down. */
@Component
public class MlClient {
    private final RestTemplate rt = new RestTemplate();
    @Value("${ml.url}") private String mlUrl;

    @SuppressWarnings("unchecked")
    public double behaviorScore(double ratio, int hour, int newRecipient, int newDevice, int burst, int geo) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount_ratio", ratio); body.put("hour", hour); body.put("new_recipient", newRecipient);
        body.put("new_device", newDevice); body.put("burst", burst); body.put("geo_mismatch", geo);
        try {
            Map<String, Object> r = rt.postForObject(mlUrl + "/predict", body, Map.class);
            return ((Number) r.get("score")).doubleValue();
        } catch (Exception e) {   // fallback heuristic
            double s = Math.min(40, ratio * 6) + newRecipient * 15 + newDevice * 20 + burst * 5 + geo * 15;
            return Math.min(100, s);
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> scanUrl(String url) {
        try {
            return rt.postForObject(mlUrl + "/scan-url", Map.of("url", url), Map.class);
        } catch (Exception e) {
            return Map.of("score", 50, "reasons", List.of("ML service unavailable - URL treated as medium risk"));
        }
    }
}