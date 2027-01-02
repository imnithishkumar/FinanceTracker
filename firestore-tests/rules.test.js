const { test, before, after } = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc, updateDoc, getDoc, arrayUnion, Timestamp } = require('firebase/firestore');

let env, me, other;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-finance',
    firestore: { rules: fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8') },
  });
  me = env.authenticatedContext('me').firestore();
  other = env.authenticatedContext('other').firestore();
});
after(() => env.cleanup());

const habit = {
  name: 'Read', icon: 'star', color: -16742021, frequency: 'DAILY', daysMask: 0, timesPerWeek: 1,
  reminder: -1, createdOn: '2027-01-02', sortOrder: 0,
};
const rule = {
  title: 'SIP', amount: 500, type: 'EXPENSE', category: 'Investments', accountId: 'sbi', note: '', frequency: 'WEEKDAYS',
  startDate: '2027-01-04', endDate: '', lastGenerated: '', active: true, remind: false,
};

test('habits: save, tick, edit, and only for their owner', async () => {
  const ref = doc(me, 'users/me/habitList/h1');
  await assertSucceeds(setDoc(ref, { ...habit, days: arrayUnion(20820) }, { merge: true }));
  await assertSucceeds(updateDoc(ref, { days: arrayUnion(20821) }));
  await assertSucceeds(setDoc(ref, { ...habit, name: 'Read more' }, { merge: true }));
  await assertFails(getDoc(doc(other, 'users/me/habitList/h1')));
  await assertFails(setDoc(doc(me, 'users/me/habitList/h2'), { ...habit, name: '' }));
  await assertFails(setDoc(doc(me, 'users/me/habitList/h2'), { ...habit, extra: 1 }));
});

test('recurring: new schedules are accepted, old rules still are', async () => {
  const ref = doc(me, 'users/me/recurring/r1');
  await assertSucceeds(setDoc(ref, { ...rule, marketDays: true }));
  await assertSucceeds(setDoc(ref, { ...rule, frequency: 'CUSTOM_DAYS', daysMask: 9 }));
  await assertSucceeds(setDoc(ref, { ...rule, frequency: 'MONTHLY' }));
  await assertFails(setDoc(ref, { ...rule, frequency: 'CUSTOM_DAYS', daysMask: 0 }));
  await assertFails(setDoc(ref, { ...rule, frequency: 'HOURLY' }));
});

test('accounts: the credit limit is optional and positive', async () => {
  const card = { name: 'Card', type: 'CREDIT_CARD', openingBalance: -36350.39 };
  const ref = doc(me, 'users/me/accounts/c1');
  await assertSucceeds(setDoc(ref, card));
  await assertSucceeds(setDoc(ref, { ...card, creditLimit: 50000 }));
  await assertFails(setDoc(ref, { ...card, creditLimit: 0 }));
});

test('categories: hide a built-in one and move an entry', async () => {
  await assertSucceeds(setDoc(doc(me, 'users/me/categories/food'), { name: 'Food', hidden: true }));
  await assertSucceeds(setDoc(doc(me, 'users/me/categories/meals'), { name: 'Meals' }));
  await assertFails(setDoc(doc(me, 'users/me/categories/x'), { name: 'X', hidden: 'yes' }));
  const tx = doc(me, 'users/me/transactions/t1');
  await assertSucceeds(setDoc(tx, { amount: 16, type: 'EXPENSE', category: 'Food', date: Timestamp.now() }));
  await assertSucceeds(updateDoc(tx, { category: 'Meals' }));
});

test('card bill: names the card, and only a card bill does', async () => {
  const ref = doc(me, 'users/me/transactions/b1');
  const bill = { amount: 1000, type: 'TRANSFER', category: 'Card bill', date: Timestamp.now(), note: '', accountId: 'sbi', toAccountId: 'icici' };
  await assertSucceeds(setDoc(ref, bill));
  await assertSucceeds(updateDoc(ref, { toAccountId: 'default' }));          // the card was deleted
  await assertFails(setDoc(ref, { ...bill, toAccountId: '' }));
  const { toAccountId, ...noCard } = bill;
  await assertFails(setDoc(ref, noCard));
  await assertFails(setDoc(ref, { ...bill, type: 'EXPENSE' }));
});

test('people: owner only, and nothing about the phone contact list', async () => {
  const person = { name: 'Sabari', phone: '+919876543210', email: '', createdAt: 1, updatedAt: 2 };
  const ref = doc(me, 'users/me/people/p1');
  await assertSucceeds(setDoc(ref, person));
  await assertSucceeds(getDoc(ref));
  await assertFails(getDoc(doc(other, 'users/me/people/p1')));
  await assertFails(setDoc(doc(other, 'users/me/people/p2'), person));
  await assertFails(setDoc(ref, { ...person, name: '' }));
  await assertFails(setDoc(ref, { ...person, deviceLookupKey: 'abc' }));
});
