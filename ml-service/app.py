from fastapi import FastAPI
from pydantic import BaseModel
import pickle
from url_scan import scan
import ml_models  # needed so the saved models can be loaded

app = FastAPI(title="AegisPay ML Service")
with open("models.pkl", "rb") as f:
    M = pickle.load(f)

class Behavior(BaseModel):
    amount_ratio: float
    hour: int
    new_recipient: int
    new_device: int
    burst: int
    geo_mismatch: int

class Url(BaseModel):
    url: str

@app.get("/health")
def health():
    return {"status": "ok"}

@app.post("/predict")
def predict(b: Behavior):
    x = [b.amount_ratio, b.hour, b.new_recipient, b.new_device, b.burst, b.geo_mismatch]
    p = M["rf"].proba_one(x)
    anomaly = M["iso"].anomaly(x)
    return {"score": round(100 * (0.7 * p + 0.3 * anomaly), 1), "rf_prob": round(p, 3), "anomaly": round(anomaly, 3)}

@app.post("/scan-url")
def scan_url(u: Url):
    score, reasons = scan(u.url)
    return {"score": score, "reasons": reasons}