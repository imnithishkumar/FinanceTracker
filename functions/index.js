// functions/index.js
// Requires the Blaze (pay-as-you-go) plan to deploy.
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");
const crypto = require("crypto");

admin.initializeApp();
const db = admin.firestore();

// If you change the region, use FirebaseFunctions.getInstance("<region>") in AuthRepository/MainViewModel.
setGlobalOptions({ region: "us-central1", maxInstances: 10 });

// ---- Config (no secrets here; SMTP/SendGrid credentials live in the Trigger Email extension) ----
const OTP_TTL_MS = 10 * 60 * 1000;
const OTP_RESEND_COOLDOWN_MS = 60 * 1000;
const OTP_MAX_ATTEMPTS = 5;
const REPORT_TZ_OFFSET_MIN = 330;          // IST (UTC+5:30). Change for your time zone.
const REPORT_SCHEDULE_TZ = "Asia/Kolkata"; // Cloud Scheduler time zone
const CURRENCY = "INR";
const CURRENCY_LOCALE = "en-IN";

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const sha256 = (s) => crypto.createHash("sha256").update(s).digest("hex");
const escapeHtml = (s) =>
  String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const money = (n) => new Intl.NumberFormat(CURRENCY_LOCALE, { style: "currency", currency: CURRENCY }).format(n);

/** Queues an email through the "Trigger Email from Firestore" extension (reads the `mail` collection). */
async function queueMail(to, subject, text, html) {
  await db.collection("mail").add({ to, message: { subject, text, html } });
}

// =====================================================================
// 1) Password reset via OTP
// =====================================================================
exports.requestPasswordOtp = onCall(async (request) => {
  const email = String(request.data?.email || "").trim().toLowerCase();
  if (!EMAIL_RE.test(email)) throw new HttpsError("invalid-argument", "Enter a valid email address.");

  let user;
  try {
    user = await admin.auth().getUserByEmail(email);
  } catch (e) {
    if (e.code === "auth/user-not-found") return { ok: true }; // do not reveal whether the account exists
    throw new HttpsError("internal", "Could not process the request.");
  }

  const ref = db.collection("passwordOtps").doc(user.uid);
  const otp = crypto.randomInt(0, 1000000).toString().padStart(6, "0");
  const salt = crypto.randomBytes(16).toString("hex");
  // Check the cooldown and store the new code in one transaction, so parallel requests cannot both pass the check.
  const created = await db.runTransaction(async (tx) => {
    const existing = await tx.get(ref);
    if (existing.exists && Date.now() - existing.data().createdAt.toMillis() < OTP_RESEND_COOLDOWN_MS) return false;
    tx.set(ref, {
      codeHash: sha256(`${salt}:${otp}`),
      salt,
      attempts: 0,
      createdAt: admin.firestore.Timestamp.now(),
      expiresAt: admin.firestore.Timestamp.fromMillis(Date.now() + OTP_TTL_MS),
    });
    return true;
  });
  if (!created) return { ok: true }; // silently rate-limit

  await queueMail(
    email,
    "Your Finance Tracker password reset code",
    `Your code is ${otp}. It expires in 10 minutes. If you did not request this, ignore this email.`,
    `<p>Your password reset code is:</p><h2 style="letter-spacing:4px">${otp}</h2>` +
      `<p>It expires in 10 minutes. If you did not request this, you can ignore this email.</p>`
  );
  return { ok: true };
});

exports.resetPasswordWithOtp = onCall(async (request) => {
  const email = String(request.data?.email || "").trim().toLowerCase();
  const otp = String(request.data?.otp || "");
  const newPassword = String(request.data?.newPassword || "");
  const INVALID = new HttpsError("invalid-argument", "Invalid or expired code.");

  if (!EMAIL_RE.test(email) || !/^\d{6}$/.test(otp)) throw INVALID;
  if (newPassword.length < 6) throw new HttpsError("invalid-argument", "Password must be at least 6 characters.");

  let user;
  try { user = await admin.auth().getUserByEmail(email); } catch { throw INVALID; }

  const ref = db.collection("passwordOtps").doc(user.uid);

  // Count the attempt BEFORE comparing, inside a transaction, so parallel guesses cannot beat the limit.
  const record = await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return null;
    const d = snap.data();
    // Keep the used-up record: it carries createdAt, which the resend cooldown needs. The next code replaces it.
    if (d.expiresAt.toMillis() < Date.now() || d.attempts >= OTP_MAX_ATTEMPTS) return null;
    tx.update(ref, { attempts: admin.firestore.FieldValue.increment(1) });
    return d;
  });
  if (!record) throw INVALID;

  const a = Buffer.from(sha256(`${record.salt}:${otp}`), "hex");
  const b = Buffer.from(record.codeHash, "hex");
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) throw INVALID;

  await admin.auth().updateUser(user.uid, { password: newPassword });
  await admin.auth().revokeRefreshTokens(user.uid); // sign out other sessions
  await ref.delete();                               // one-time use
  return { ok: true };
});

// =====================================================================
// 2) Monthly report
// =====================================================================
/** [start, end) of a calendar month in the configured time zone, as JS Dates. year, month0 = 0..11 */
function monthRange(year, month0) {
  const off = REPORT_TZ_OFFSET_MIN * 60000;
  return { start: new Date(Date.UTC(year, month0, 1) - off), end: new Date(Date.UTC(year, month0 + 1, 1) - off) };
}
function localNowParts() {
  const d = new Date(Date.now() + REPORT_TZ_OFFSET_MIN * 60000);
  return { year: d.getUTCFullYear(), month0: d.getUTCMonth() };
}

async function summarize(uid, start, end) {
  const snap = await db.collection(`users/${uid}/transactions`)
    .where("date", ">=", admin.firestore.Timestamp.fromDate(start))
    .where("date", "<", admin.firestore.Timestamp.fromDate(end))
    .get();
  let income = 0, expense = 0, saved = 0;
  const byCat = {};
  snap.forEach((doc) => {
    const t = doc.data();
    if (t.goalId && (t.type === "INCOME" || t.type === "EXPENSE")) saved += t.type === "EXPENSE" ? t.amount : -t.amount;   // savings goal: neither income nor spending
    else if (t.type === "INCOME") income += t.amount;
    else if (t.type === "EXPENSE") { expense += t.amount; byCat[t.category] = (byCat[t.category] || 0) + t.amount; }
  });
  return { income, expense, saved, byCat, count: snap.size };
}

async function sendReport(uid, email, start, end, label) {
  const s = await summarize(uid, start, end);
  const cats = Object.entries(s.byCat).sort((a, b) => b[1] - a[1]);
  const rows = cats.map(([c, v]) => `<tr><td>${escapeHtml(c)}</td><td style="text-align:right">${money(v)}</td></tr>`).join("");
  const html =
    `<h2>Your report for ${escapeHtml(label)}</h2>` +
    `<p>Income: <b>${money(s.income)}</b><br>Expenses: <b>${money(s.expense)}</b><br>` +
    (s.saved ? `Saved in goals: <b>${money(s.saved)}</b><br>` : "") +
    `Net: <b>${money(s.income - s.expense)}</b><br>Transactions: ${s.count}</p>` +
    (cats.length ? `<h3>Spending by category</h3><table cellpadding="4">${rows}</table>` +
      `<p>Highest spending: <b>${escapeHtml(cats[0][0])}</b> (${money(cats[0][1])})</p>` : "<p>No expenses recorded.</p>");
  const text =
    `Report for ${label}\nIncome: ${money(s.income)}\nExpenses: ${money(s.expense)}\n${s.saved ? `Saved in goals: ${money(s.saved)}\n` : ""}Net: ${money(s.income - s.expense)}\n` +
    cats.map(([c, v]) => `${c}: ${money(v)}`).join("\n");
  await queueMail(email, `Finance Tracker report: ${label}`, text, html);
}

const MONTHS = ["January","February","March","April","May","June","July","August","September","October","November","December"];

/** Runs 08:00 on the 1st of every month. Cloud Scheduler: first 3 jobs per billing account are free. */
exports.sendMonthlyReports = onSchedule(
  { schedule: "0 8 1 * *", timeZone: REPORT_SCHEDULE_TZ, timeoutSeconds: 540, memory: "256MiB" },
  async () => {
    const { year, month0 } = localNowParts();
    const prev = month0 === 0 ? { y: year - 1, m: 11 } : { y: year, m: month0 - 1 };
    const { start, end } = monthRange(prev.y, prev.m);
    const label = `${MONTHS[prev.m]} ${prev.y}`;

    let pageToken;
    do {
      const page = await admin.auth().listUsers(1000, pageToken);
      for (const u of page.users) {
        if (!u.email || u.disabled) continue;
        try { await sendReport(u.uid, u.email, start, end, label); }
        catch (e) { console.error("report failed for", u.uid, e); }
      }
      pageToken = page.pageToken;
    } while (pageToken);
  }
);

/** Manual "Send monthly report" button. period: "current" (month-to-date) | "previous". */
exports.sendMonthlyReportNow = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Please sign in.");
  const uid = request.auth.uid;
  const email = request.auth.token.email;
  if (!email) throw new HttpsError("failed-precondition", "Your account has no email address.");

  const { year, month0 } = localNowParts();
  let y = year, m = month0, end;
  if (request.data?.period === "previous") {
    if (m === 0) { y -= 1; m = 11; } else { m -= 1; }
  }
  const r = monthRange(y, m);
  end = request.data?.period === "previous" ? r.end : new Date(); // month-to-date for "current"
  await sendReport(uid, email, r.start, end, `${MONTHS[m]} ${y}`);
  return { ok: true };
});
