# Testing without touching live data

The `localtest` build installs next to the real app and uses Firebase emulators on this PC.

```powershell
npx firebase-tools emulators:start --project demo-baithak
node tools/seed-local.mjs <password>
./gradlew installLocaltest
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
```

Log in as `first.owner@baithak.test`, then open Team > Set up team logins.
