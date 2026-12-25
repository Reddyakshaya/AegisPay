"""Generates synthetic transaction data and trains Random Forest + Isolation Forest (NumPy only)."""
import pickle
import numpy as np
from ml_models import RandomForest, IsolationForest

rng = np.random.default_rng(42)
# features: amount_ratio, hour, new_recipient, new_device, burst, geo_mismatch

def normal(n):
    return np.column_stack([
        rng.lognormal(0, 0.5, n), rng.integers(7, 23, n),
        rng.random(n) < 0.20, rng.random(n) < 0.03,
        rng.integers(0, 6, n), rng.random(n) < 0.03]).astype(float)

def fraud(n):
    return np.column_stack([
        rng.uniform(1.8, 15, n), rng.choice([0, 1, 2, 3, 4, 5, 23, 14, 15], n),
        rng.random(n) < 0.85, rng.random(n) < 0.60,
        rng.integers(4, 13, n), rng.random(n) < 0.50]).astype(float)

Xn, Xf = normal(8000), fraud(1200)
X = np.vstack([Xn, Xf]); y = np.array([0] * len(Xn) + [1] * len(Xf))

# 80/20 split
order = rng.permutation(len(y)); cut = int(0.8 * len(y))
tr, te = order[:cut], order[cut:]

rf = RandomForest(n_trees=40, max_depth=6, seed=1).fit(X[tr], y[tr])
pred = (rf.predict_proba(X[te]) >= 0.5).astype(int)
tp = int(((pred == 1) & (y[te] == 1)).sum()); fp = int(((pred == 1) & (y[te] == 0)).sum())
fn = int(((pred == 0) & (y[te] == 1)).sum()); tn = int(((pred == 0) & (y[te] == 0)).sum())
print("Random Forest on test data:")
print(f"  accuracy  {(tp + tn) / len(te):.3f}")
print(f"  precision {tp / max(tp + fp, 1):.3f}")
print(f"  recall    {tp / max(tp + fn, 1):.3f}")
print(f"  confusion: TP={tp} FP={fp} FN={fn} TN={tn}")

iso = IsolationForest(n_trees=100, sample_size=256, seed=1).fit(Xn)
iso.calibrate(Xn, Xf)

with open("models.pkl", "wb") as f:
    pickle.dump({"rf": rf, "iso": iso}, f)
print("Saved models.pkl")