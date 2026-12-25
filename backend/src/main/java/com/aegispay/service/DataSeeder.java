package com.aegispay.service;

import com.aegispay.model.*;
import com.aegispay.repo.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {
    @Autowired UserRepo users;
    @Autowired BlacklistRepo blacklist;
    @Autowired RecipientRepo recipients;

    @Override
    public void run(String... args) {
        if (users.count() == 0) {
            UserProfile u = new UserProfile();
            u.userId = "user1"; u.name = "Demo User"; u.avgAmount = 2000; u.homeCity = "Vijayawada";
            u.knownDevice = "device-abc-123"; u.trustedContacts = "mom@upi,rent@upi,friend@upi";
            users.save(u);
        }
        if (blacklist.count() == 0) {
            blacklist.save(new BlacklistEntry("UPI", "scammer123@upi", "Reported lottery scam"));
            blacklist.save(new BlacklistEntry("UPI", "refund.help@upi", "Fake refund support"));
            blacklist.save(new BlacklistEntry("URL", "sbi-kyc-update.xyz", "Known phishing domain"));
        }
        if (recipients.count() == 0) {
            recipients.save(new RecipientProfile("newshop@upi", 3, 0, 2));
            recipients.save(new RecipientProfile("mule77@upi", 5, 4, 60));
            recipients.save(new RecipientProfile("grocery@upi", 900, 0, 8));
        }
    }
}