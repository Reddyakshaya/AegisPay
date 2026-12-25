"""Random Forest and Isolation Forest implemented with NumPy only (no scikit-learn)."""
import math
import numpy as np


# ---------------------------------------------------------------- Random Forest
class DecisionTree:
    def __init__(self, max_depth=6, min_leaf=20, n_feat=3, rng=None):
        self.max_depth, self.min_leaf, self.n_feat = max_depth, min_leaf, n_feat
        self.rng = rng or np.random.default_rng(0)
        self.root = None

    @staticmethod
    def _gini(y):
        p = y.mean()
        return 2 * p * (1 - p)

    def fit(self, X, y):
        self.root = self._build(X, y, 0)
        return self

    def _build(self, X, y, depth):
        n = len(y)
        if depth >= self.max_depth or n < 2 * self.min_leaf or y.min() == y.max():
            return float(y.mean())
        parent, best = self._gini(y), None
        for f in self.rng.choice(X.shape[1], self.n_feat, replace=False):
            col = X[:, f]
            for t in np.unique(np.quantile(col, np.linspace(0.1, 0.9, 9))):
                left = col <= t
                nl = int(left.sum())
                if nl < self.min_leaf or n - nl < self.min_leaf:
                    continue
                gain = parent - (nl * self._gini(y[left]) + (n - nl) * self._gini(y[~left])) / n
                if best is None or gain > best[0]:
                    best = (gain, int(f), float(t), left)
        if best is None or best[0] <= 1e-7:
            return float(y.mean())
        _, f, t, left = best
        return (f, t, self._build(X[left], y[left], depth + 1), self._build(X[~left], y[~left], depth + 1))

    def predict_one(self, x):
        node = self.root
        while isinstance(node, tuple):
            f, t, l, r = node
            node = l if x[f] <= t else r
        return node


class RandomForest:
    def __init__(self, n_trees=40, max_depth=6, seed=1):
        self.n_trees, self.max_depth, self.seed = n_trees, max_depth, seed
        self.trees = []

    def fit(self, X, y):
        rng = np.random.default_rng(self.seed)
        self.trees = []
        for _ in range(self.n_trees):
            idx = rng.integers(0, len(y), len(y))           # bootstrap sample
            tree = DecisionTree(self.max_depth, 20, 3, rng).fit(X[idx], y[idx])
            self.trees.append(tree)
        return self

    def proba_one(self, x):
        return float(np.mean([t.predict_one(x) for t in self.trees]))

    def predict_proba(self, X):
        return np.array([self.proba_one(x) for x in X])


# ---------------------------------------------------------------- Isolation Forest
def _c(n):
    if n <= 1:
        return 0.0
    return 2.0 * (math.log(n - 1) + 0.5772156649) - 2.0 * (n - 1) / n


class IsoTree:
    def __init__(self, limit, rng):
        self.limit, self.rng, self.root = limit, rng, None

    def fit(self, X):
        self.root = self._build(X, 0)
        return self

    def _build(self, X, depth):
        n = len(X)
        if depth >= self.limit or n <= 1:
            return n
        for f in self.rng.permutation(X.shape[1]):
            lo, hi = X[:, f].min(), X[:, f].max()
            if hi > lo:
                t = float(self.rng.uniform(lo, hi))
                left = X[:, f] < t
                return (int(f), t, self._build(X[left], depth + 1), self._build(X[~left], depth + 1))
        return n

    def path(self, x):
        node, depth = self.root, 0
        while isinstance(node, tuple):
            f, t, l, r = node
            node = l if x[f] < t else r
            depth += 1
        return depth + _c(node)


class IsolationForest:
    def __init__(self, n_trees=100, sample_size=256, seed=1):
        self.n_trees, self.sample_size, self.seed = n_trees, sample_size, seed
        self.trees, self.lo, self.hi = [], 0.5, 0.7

    def fit(self, X):
        rng = np.random.default_rng(self.seed)
        self.psi = min(self.sample_size, len(X))
        limit = int(math.ceil(math.log2(self.psi)))
        self.trees = []
        for _ in range(self.n_trees):
            idx = rng.choice(len(X), self.psi, replace=False)
            self.trees.append(IsoTree(limit, rng).fit(X[idx]))
        return self

    def score_one(self, x):
        avg = np.mean([t.path(x) for t in self.trees])
        return float(2 ** (-avg / _c(self.psi)))

    def calibrate(self, normal_X, fraud_X):
        """Map raw scores to 0..1: normal-ish -> 0, typical fraud -> 1."""
        s_n = np.array([self.score_one(x) for x in normal_X[:600]])
        s_f = np.array([self.score_one(x) for x in fraud_X[:300]])
        self.lo = float(np.percentile(s_n, 90))
        self.hi = float(np.median(s_f))
        if self.hi <= self.lo:
            self.hi = self.lo + 0.1

    def anomaly(self, x):
        s = self.score_one(x)
        return float(min(max((s - self.lo) / (self.hi - self.lo), 0.0), 1.0))