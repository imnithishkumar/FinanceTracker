// Runs the real index.js against an in-memory database. No Firebase project or npm install needed: npm test
const test = require("node:test");
const assert = require("node:assert");
const Module = require("node:module");

const store = new Map();
const mails = [];
let clock = 0;
Date.now = () => clock;

const stamp = (ms) => ({ toMillis: () => ms });
const docRef = (key) => ({ key, delete: async () => { store.delete(key); } });
const snap = (key) => ({ exists: store.has(key), data: () => store.get(key) });
const db = {
  collection: (name) => ({ doc: (id) => docRef(`${name}/${id}`), add: async (m) => { mails.push(m); } }),
  runTransaction: async (fn) => fn({
    get: async (r) => snap(r.key),
    set: (r, v) => { store.set(r.key, v); },
    delete: (r) => { store.delete(r.key); },
    update: (r) => { const d = store.get(r.key); store.set(r.key, { ...d, attempts: d.attempts + 1 }); },
  }),
};
const firestore = () => db;
firestore.Timestamp = { now: () => stamp(clock), fromMillis: stamp, fromDate: (d) => stamp(d.getTime()) };
firestore.FieldValue = { increment: (n) => n };

let passwordChanges = 0;
class HttpsError extends Error { constructor(code, message) { super(message); this.code = code; } }
const fakes = {
  "firebase-functions/v2/https": { onCall: (f) => f, HttpsError },
  "firebase-functions/v2/scheduler": { onSchedule: (_o, f) => f },
  "firebase-functions/v2": { setGlobalOptions() {} },
  "firebase-admin": {
    initializeApp() {}, firestore,
    auth: () => ({ getUserByEmail: async () => ({ uid: "u1" }), updateUser: async () => { passwordChanges++; }, revokeRefreshTokens: async () => {} }),
  },
};
const realLoad = Module._load;
Module._load = (name, ...rest) => fakes[name] || realLoad(name, ...rest);
const fn = require("../index.js");

const email = "qa@example.com";
const request = () => fn.requestPasswordOtp({ data: { email } });
const reset = (otp) => fn.resetPasswordWithOtp({ data: { email, otp, newPassword: "secret1" } });
const sentCode = () => mails.at(-1).message.text.match(/\d{6}/)[0];
const wrongCode = () => (sentCode() === "000000" ? "111111" : "000000");

test.beforeEach(() => { store.clear(); mails.length = 0; passwordChanges = 0; clock = 1_800_000_000_000; });

test("the right code resets the password once", async () => {
  await request();
  const code = sentCode();
  await reset(code);
  assert.equal(passwordChanges, 1);
  await assert.rejects(reset(code));
});

test("a second code within 60 seconds is not sent", async () => {
  await request();
  clock += 59_000;
  await request();
  assert.equal(mails.length, 1);
});

test("using up the attempts does not lift the 60 second wait", async () => {
  await request();
  for (let i = 0; i < 7; i++) await assert.rejects(reset(wrongCode()));
  await request();
  assert.equal(mails.length, 1);
  await assert.rejects(reset(sentCode()));          // the locked code stays locked
  assert.equal(passwordChanges, 0);
});

test("after the wait a new code is sent and works", async () => {
  await request();
  for (let i = 0; i < 6; i++) await assert.rejects(reset(wrongCode()));
  clock += 61_000;
  await request();
  assert.equal(mails.length, 2);
  await reset(sentCode());
  assert.equal(passwordChanges, 1);
});

test("an expired code is rejected", async () => {
  await request();
  clock += 11 * 60_000;
  await assert.rejects(reset(sentCode()));
});
