package com.aegispay.service;

import com.aegispay.model.*;
import com.aegispay.repo.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class RiskService {
    @Autowired BlacklistRepo blacklist;
    @Autowired RecipientRepo recipients;
    @Autowired UserRepo users;
    @Autowired TxRepo txs;
    @Autowired MlClient ml;

    /** Stage 1: recipient / UPI reputation. */
    double recipientScore(String upi, boolean trusted, List<String> why) {
        if (blacklist.findByValue(upi).isPresent()) {
            why.add("Recipient is on the scammer blacklist: " + blacklist.findByValue(upi).get().reason);
            return 100;
        }
        if (trusted) { why.add("Recipient is a trusted contact"); return 0; }
        Optional<RecipientProfile> p = recipients.findByUpiId(upi);
        if (p.isEmpty()) { why.add("Unknown recipient (no history)"); return 35; }
        RecipientProfile r = p.get();
        double s = 0;
        if (r.accountAgeDays < 7) { s += 40; why.add("Recipient account is only " + r.accountAgeDays + " days old"); }
        else if (r.accountAgeDays < 30) { s += 20; why.add("Recipient account is less than 30 days old"); }
        if (r.complaintCount > 0) { s += Math.min(45, r.complaintCount * 15); why.add(r.complaintCount + " fraud complaint(s) against recipient"); }
        if (r.incoming24h > 20) { s += 25; why.add("Mule-like pattern: " + r.incoming24h + " incoming transfers in 24h"); }
        return Math.min(100, s);
    }

    /** Stage 3: malicious link / URL guard. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> urlCheck(String link) {
        Map<String, Object> out = new HashMap<>();
        List<String> why = new ArrayList<>();
        double score = 0;
        if (link != null && !link.isBlank()) {
            String host = "";
            try { host = new URI(link.startsWith("http") ? link : "http://" + link).getHost(); } catch (Exception ignored) {}
            if (host != null && blacklist.findByValue(host.toLowerCase()).isPresent()) {
                score = 100; why.add("Domain is in the malicious URL blacklist");
            } else {
                Map<String, Object> r = ml.scanUrl(link);
                score = ((Number) r.get("score")).doubleValue();
                why.addAll((List<String>) r.get("reasons"));
            }
        }
        out.put("score", score); out.put("reasons", why);
        return out;
    }

    /** Stage 2 + 4: behaviour analysis, composite score and policy engine. */
    @SuppressWarnings("unchecked")
    public PaymentResponse evaluate(PaymentRequest r) {
        PaymentResponse res = new PaymentResponse();
        UserProfile u = users.findByUserId(r.userId).orElseThrow(() -> new RuntimeException("Unknown user"));
        String upi = r.recipientUpi.trim().toLowerCase();
        List<String> why = res.reasons;

        if (u.locked) {
            res.decision = "BLOCK"; res.riskScore = 100; res.accountLocked = true;
            why.add("This account was blocked after a scam was detected");
            res.message = "Account blocked. Contact admin to unlock.";
            save(r, res); return res;
        }

        boolean trusted = u.trustedContacts != null && Arrays.asList(u.trustedContacts.toLowerCase().split(",")).contains(upi);
        res.recipientScore = recipientScore(upi, trusted, why);

        int hour = r.simulatedHour != null ? r.simulatedHour : LocalTime.now().getHour();
        int burst = txs.countByUserIdAndCreatedAtAfter(u.userId, LocalDateTime.now().minusMinutes(2));
        int newRecipient = trusted ? 0 : 1;
        int newDevice = (r.deviceId != null && r.deviceId.equals(u.knownDevice)) ? 0 : 1;
        int geo = (r.city != null && r.city.equalsIgnoreCase(u.homeCity)) ? 0 : 1;
        double ratio = r.amount / Math.max(1, u.avgAmount);
        res.behaviorScore = ml.behaviorScore(ratio, hour, newRecipient, newDevice, burst, geo);
        if (ratio > 3) why.add(String.format("Amount is %.1fx the user's average", ratio));
        if (newDevice == 1) why.add("Unrecognised device fingerprint");
        if (geo == 1) why.add("Geolocation differs from home city");
        if (burst >= 3) why.add(burst + " transactions in the last 2 minutes (burst)");
        if (hour < 6) why.add("Unusual time of day (" + hour + ":00)");
        if (r.remoteAccess) { res.behaviorScore = Math.max(res.behaviorScore, 90); why.add("Remote-access / screen-sharing session detected"); }

        Map<String, Object> url = urlCheck(r.link);
        res.urlScore = ((Number) url.get("score")).doubleValue();
        why.addAll((List<String>) url.get("reasons"));

        double weighted = 0.35 * res.recipientScore + 0.40 * res.behaviorScore + 0.25 * res.urlScore;
        double max = Math.max(res.recipientScore, Math.max(res.behaviorScore, res.urlScore));
        res.riskScore = Math.round(Math.min(100, Math.max(weighted, 0.85 * max)) * 10) / 10.0;

        // user security controls
        if (u.nightFreeze && hour < 6) { res.riskScore = Math.max(res.riskScore, 71); why.add("Night-Time Transfer Freeze rule triggered"); }
        if (u.unknownRecipientLock && !trusted) { res.riskScore = Math.max(res.riskScore, 71); why.add("Unknown Recipient Lock rule triggered"); }

        if (res.riskScore > 70) {
            res.decision = "BLOCK"; res.message = "Transaction BLOCKED before settlement.";
            u.locked = true; users.save(u); res.accountLocked = true;
            res.message += " Your account is now blocked.";
        } else if (res.riskScore >= 40) {
            res.decision = "STEP_UP"; res.message = "Medium risk: additional verification (OTP / biometric) required.";
        } else {
            res.decision = "APPROVE"; res.message = "Payment approved.";
        }
        save(r, res);
        return res;
    }

    private void save(PaymentRequest r, PaymentResponse res) {
        TransactionLog t = new TransactionLog();
        t.userId = r.userId; t.recipientUpi = r.recipientUpi; t.amount = r.amount; t.link = r.link;
        t.recipientScore = res.recipientScore; t.behaviorScore = res.behaviorScore; t.urlScore = res.urlScore;
        t.riskScore = res.riskScore; t.decision = res.decision;
        String joined = String.join(" | ", res.reasons);
        t.reasons = joined.length() > 990 ? joined.substring(0, 990) : joined;
        txs.save(t);
    }
}