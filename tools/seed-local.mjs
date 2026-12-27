// Creates the first owner in the LOCAL Firebase emulators so the localtest build can be tried.
// Everything else (team logins, inventory) is then set up from the owner's own dashboard.
// Usage: node tools/seed-local.mjs <password>
const PROJECT = "demo-baithak"; // "demo-" projects can never reach real Firebase
const password = process.argv[2];
if (!password) throw new Error("Pass a password: node tools/seed-local.mjs <password>");

const auth = await fetch("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=local", {
  method: "POST",
  headers: { "content-type": "application/json" },
  body: JSON.stringify({ email: "first.owner@baithak.test", password, returnSecureToken: true }),
}).then((r) => r.json());
if (!auth.localId) throw new Error(JSON.stringify(auth));

const s = (stringValue) => ({ stringValue });
const res = await fetch(`http://127.0.0.1:8080/v1/projects/${PROJECT}/databases/(default)/documents/users/${auth.localId}`, {
  method: "PATCH",
  headers: { "content-type": "application/json", authorization: "Bearer owner" }, // emulator-only admin token
  body: JSON.stringify({ fields: { uid: s(auth.localId), name: s("First Owner"), email: s("first.owner@baithak.test"), role: s("owner"), accountStatus: s("active") } }),
});
if (!res.ok) throw new Error(await res.text());
console.log("Local owner ready: first.owner@baithak.test");
