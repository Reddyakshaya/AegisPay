"""Lexical URL feature extraction + phishing heuristics. Returns score 0-100 and reasons."""
import re
from urllib.parse import urlparse

BRANDS = {"sbi": "onlinesbi.sbi", "hdfc": "hdfcbank.com", "icici": "icicibank.com", "axis": "axisbank.com",
          "paytm": "paytm.com", "phonepe": "phonepe.com", "gpay": "pay.google.com", "npci": "npci.org.in"}
KEYWORDS = ["kyc", "verify", "refund", "update", "login", "secure", "reward", "otp", "blocked", "suspend", "cashback", "claim"]
BAD_TLDS = (".xyz", ".top", ".tk", ".click", ".ml", ".ga", ".cf", ".gq", ".icu", ".work", ".buzz")
SHORTENERS = ("bit.ly", "tinyurl.com", "t.co", "goo.gl", "cutt.ly", "is.gd", "rb.gy")

def scan(url: str):
    reasons, score = [], 0
    raw = url.strip()
    if not re.match(r"^[a-zA-Z]+://", raw):
        raw = "http://" + raw
    p = urlparse(raw)
    host = (p.hostname or "").lower()
    if not host:
        return 80, ["Malformed URL"]
    if p.scheme != "https":
        score += 20; reasons.append("No HTTPS / unverified SSL")
    if re.fullmatch(r"\d{1,3}(\.\d{1,3}){3}", host):
        score += 40; reasons.append("IP address used instead of domain")
    if "@" in raw:
        score += 25; reasons.append("'@' symbol in URL (redirect trick)")
    if host.startswith("xn--") or "xn--" in host:
        score += 30; reasons.append("Punycode / look-alike characters")
    if host in SHORTENERS:
        score += 25; reasons.append("URL shortener hides destination")
    if host.endswith(BAD_TLDS):
        score += 25; reasons.append("Suspicious top-level domain")
    if host.count(".") >= 4:
        score += 15; reasons.append("Too many subdomains")
    if len(raw) > 90:
        score += 10; reasons.append("Very long URL")
    if host.count("-") >= 2:
        score += 10; reasons.append("Multiple hyphens in domain")
    hits = [k for k in KEYWORDS if k in raw.lower()]
    if hits:
        score += min(30, 10 * len(hits)); reasons.append("Phishing keywords: " + ", ".join(hits))
    for brand, real in BRANDS.items():
        if brand in host and not (host == real or host.endswith("." + real)):
            score += 45; reasons.append(f"Domain spoofs brand '{brand}' (real: {real})"); break
    if not reasons:
        reasons.append("No suspicious lexical features")
    return min(100, score), reasons