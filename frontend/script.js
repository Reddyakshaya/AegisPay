const API = "http://localhost:8080/api";
const USER = "user1";
const $ = id => document.getElementById(id);

const esc = s => String(s).replace(/[&<>"']/g, c =>
  ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

async function api(path, method = "GET", body) {
  const res = await fetch(API + path, {
    method,
    headers: { "Content-Type": "application/json" },
    body: body ? JSON.stringify(body) : undefined
  });
  if (!res.ok) throw new Error("Server error " + res.status);
  return res.json();
}

// Read a QR code from an image file and return its text (or null)
function readQr(file) {
  return new Promise((resolve, reject) => {
    if (typeof jsQR === "undefined") { reject(new Error("QR library (jsQR.js) not loaded")); return; }
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Could not read the file"));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error("Could not open the image"));
      img.onload = () => {
        try {
          const scale = Math.min(1, 1000 / Math.max(img.width, img.height));
          const canvas = document.createElement("canvas");
          canvas.width = Math.max(1, Math.round(img.width * scale));
          canvas.height = Math.max(1, Math.round(img.height * scale));
          const ctx = canvas.getContext("2d");
          ctx.fillStyle = "#ffffff";
          ctx.fillRect(0, 0, canvas.width, canvas.height);
          ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
          const data = ctx.getImageData(0, 0, canvas.width, canvas.height);
          const code = jsQR(data.data, data.width, data.height);
          resolve(code ? code.data : null);
        } catch (e) { reject(e); }
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(file);
  });
}

// Understand what the QR contains: upi://pay?pa=...&am=... , a plain UPI id, or a web link
function parseQr(text) {
  const out = { upi: "", link: "", amount: null };
  const t = (text || "").trim();
  if (t.toLowerCase().startsWith("upi://")) {
    try {
      const u = new URL(t);
      out.upi = u.searchParams.get("pa") || "";
      const am = parseFloat(u.searchParams.get("am"));
      if (!isNaN(am)) out.amount = am;
    } catch (e) {}
  } else if (/^https?:\/\//i.test(t)) {
    out.link = t;
  } else if (/^[\w.\-]+@[\w.\-]+$/.test(t)) {
    out.upi = t;
  }
  return out;
}

function show(html, color) {
  const el = $("result");
  el.innerHTML = html;
  el.style.borderLeft = "6px solid " + color;
  el.style.padding = "12px";
}

function resetResult() {
  $("result").innerHTML = "Your payment analysis will appear here.";
  $("result").style.borderLeft = "6px solid #94a3b8";
}

// empty the three boxes and show the "Account Blocked" banner
function showAccountBlocked() {
  ["transactions", "blocked", "protected"].forEach(id => $(id).textContent = "");
  $("accountBlocked").hidden = false;
}

async function refreshStats() {
  try {
    const user = await api("/user/" + USER);
    if (user.locked) { showAccountBlocked(); return; }
    $("accountBlocked").hidden = true;
    $("protected").textContent = "Active";
    const s = await api("/admin/stats");
    $("transactions").textContent = s.total;
    $("blocked").textContent = s.BLOCK;
  } catch (e) {}
}

// ---------- payment check ----------
async function scanPayment() {
  const file = $("qrFile").files[0];
  const manual = $("manualUpi").value.trim();
  let amount = parseFloat($("amount").value);
  let upi = "", link = "";

  try {
    if (manual) {
      upi = manual;                                  // a typed ID wins
    } else if (file) {
      show("Reading QR code...", "#888");
      const text = await readQr(file);
      if (!text) { show("❌ Could not read a QR code from this image. Try a clearer image or enter the UPI ID manually.", "#dc2626"); return; }
      const q = parseQr(text);
      upi = q.upi; link = q.link;
      if ((isNaN(amount) || amount <= 0) && q.amount) { amount = q.amount; $("amount").value = amount; }
    }
    if (!upi && !link) { show("Please upload a UPI QR code or enter a UPI ID.", "#d97706"); return; }
    if (!upi) upi = "unknown@upi";   // QR only contained a web link
    if (isNaN(amount) || amount <= 0) { show("Please enter a valid amount.", "#d97706"); return; }

    show("Analysing payment...", "#888");
    const r = await api("/pay", "POST", {
      userId: USER, recipientUpi: upi, amount: amount, link: link,
      deviceId: "device-abc-123", city: "Vijayawada", remoteAccess: false, simulatedHour: null
    });

    const label = r.decision === "BLOCK" ? "SCAMMER / FRAUD"
                : r.decision === "STEP_UP" ? "SUSPICIOUS" : "SAFE";
    const color = r.decision === "BLOCK" ? "#dc2626" : r.decision === "STEP_UP" ? "#d97706" : "#16a34a";
    const icon = r.decision === "BLOCK" ? "⛔" : r.decision === "STEP_UP" ? "⚠️" : "✅";

    show(`
      <h3>${icon} ${label} &mdash; Risk Score ${esc(r.riskScore)}/100</h3>
      <p><b>${esc(r.message)}</b></p>
      <p>Recipient: <b>${esc(upi)}</b> | Amount: <b>₹${esc(amount)}</b></p>
      <p>Recipient check: ${esc(r.recipientScore)} &nbsp;|&nbsp; Behaviour (ML): ${esc(r.behaviorScore)} &nbsp;|&nbsp; Link check: ${esc(r.urlScore)}</p>
      <ul>${r.reasons.map(x => `<li>${esc(x)}</li>`).join("")}</ul>`, color);
    if (r.accountLocked) showAccountBlocked();
    else refreshStats();
  } catch (e) {
    show("❌ Cannot reach the AegisPay backend. Make sure the Spring Boot server (port 8080) and ML service (port 8000) are running.<br><small>" + esc(e.message) + "</small>", "#dc2626");
  }
}

// ---------- your QR upload ----------
$("qrFile").addEventListener("change", async () => {
  const file = $("qrFile").files[0];
  const img = $("qrPreview");
  const info = $("qrInfo");
  $("manualUpi").value = "";
  $("amount").value = "";
  resetResult();
  if (!file) { img.style.display = "none"; info.textContent = ""; return; }

  img.src = URL.createObjectURL(file);
  img.style.display = "block";
  info.textContent = "Reading QR...";
  try {
    const text = await readQr(file);
    info.textContent = text ? "QR contains: " + text : "Could not read a QR code from this image.";
  } catch (e) {
    info.textContent = "Error: " + e.message;
  }
});

// typing a UPI ID removes the selected QR picture
$("manualUpi").addEventListener("input", () => {
  if ($("manualUpi").value.trim() === "") return;
  $("qrFile").value = "";
  $("qrPreview").style.display = "none";
  $("qrInfo").textContent = "";
});

refreshStats();