-- AegisPay database (MySQL 8)
-- Tables are created automatically by the Spring Boot backend (ddl-auto=update)
-- and the demo data is inserted by DataSeeder.java. This file is for reference.

CREATE DATABASE IF NOT EXISTS aegispay;
USE aegispay;

-- Tables created by the backend:
--   blacklist_entry   (id, type, value, reason)
--   recipient_profile (id, upi_id, account_age_days, complaint_count, incoming24h)
--   user_profile      (id, user_id, name, avg_amount, home_city, known_device,
--                      trusted_contacts, locked, unknown_recipient_lock, night_freeze)
--   transaction_log   (id, user_id, recipient_upi, amount, link, recipient_score,
--                      behavior_score, url_score, risk_score, decision, reasons, created_at)

-- Useful queries
SELECT type, value, reason FROM blacklist_entry;
SELECT recipient_upi, amount, risk_score, decision, created_at FROM transaction_log ORDER BY id DESC LIMIT 10;
SELECT decision, COUNT(*) AS payments FROM transaction_log GROUP BY decision;
