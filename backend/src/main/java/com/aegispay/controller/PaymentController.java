package com.aegispay.controller;

import com.aegispay.model.*;
import com.aegispay.repo.*;
import com.aegispay.service.RiskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class PaymentController {
    @Autowired RiskService risk;
    @Autowired UserRepo users;
    @Autowired TxRepo txs;
    @Autowired BlacklistRepo blacklist;

    @PostMapping("/pay")
    public PaymentResponse pay(@RequestBody PaymentRequest r) { return risk.evaluate(r); }

    @PostMapping("/scan-url")
    public Map<String, Object> scan(@RequestBody Map<String, String> body) {
        Map<String, Object> out = risk.urlCheck(body.get("url"));
        double s = ((Number) out.get("score")).doubleValue();
        out.put("verdict", s > 70 ? "BLOCK" : s >= 40 ? "SUSPICIOUS" : "SAFE");
        return out;
    }

    @GetMapping("/user/{id}")
    public UserProfile user(@PathVariable String id) { return users.findByUserId(id).orElseThrow(); }

    @PostMapping("/user/{id}/settings")
    public UserProfile settings(@PathVariable String id, @RequestBody Map<String, Object> b) {
        UserProfile u = users.findByUserId(id).orElseThrow();
        if (b.containsKey("unknownRecipientLock")) u.unknownRecipientLock = (Boolean) b.get("unknownRecipientLock");
        if (b.containsKey("nightFreeze")) u.nightFreeze = (Boolean) b.get("nightFreeze");
        if (b.containsKey("trustedContacts")) u.trustedContacts = (String) b.get("trustedContacts");
        return users.save(u);
    }

    @GetMapping("/admin/logs")
    public List<TransactionLog> logs() { return txs.findTop50ByOrderByCreatedAtDesc(); }

    @GetMapping("/admin/stats")
    public Map<String, Object> stats() {
        List<TransactionLog> all = txs.findAll();
        Map<String, Object> m = new HashMap<>();
        m.put("total", all.size());
        for (String d : List.of("APPROVE", "STEP_UP", "BLOCK"))
            m.put(d, all.stream().filter(t -> d.equals(t.decision)).count());
        double saved = all.stream().filter(t -> "BLOCK".equals(t.decision)).mapToDouble(t -> t.amount).sum();
        m.put("amountProtected", saved);
        return m;
    }

    @GetMapping("/admin/blacklist")
    public List<BlacklistEntry> bl() { return blacklist.findAll(); }

    @PostMapping("/admin/blacklist")
    public BlacklistEntry addBl(@RequestBody BlacklistEntry e) {
        return blacklist.save(new BlacklistEntry(e.type, e.value, e.reason));
    }

    @DeleteMapping("/admin/blacklist/{id}")
    public void delBl(@PathVariable Long id) { blacklist.deleteById(id); }

    @PostMapping("/admin/unlock/{userId}")
    public UserProfile unlock(@PathVariable String userId) {
        UserProfile u = users.findByUserId(userId).orElseThrow();
        u.locked = false;
        return users.save(u);
    }
}