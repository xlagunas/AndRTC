# Google sign-in on the iPhone: tests by hand

No automatic test covers the real Google. Debug build with the production server.

| Test | Result |
|---|---|
| Simulator: the page opens with the client of `dev.xlagunas.viv.dev` ("to continue to Viv") | OK, 2026-12-30 |
| Simulator: closing the page, no message, and the button works again | OK, 2026-12-30 |
| 1. An account that already uses Google on Android: enters, with the same contacts | |
| 2. Closing Google's page: no message, and the button works again | |
| 3. Log out and tap Google again: another account can be chosen | |
| 4. A Google account new to Viv: "Choose your username", then contacts | |
| 5. A Google account whose email has a password account: linking mode, password, "Google linked" | |
| 6. Link from You | |
| 7. No network: a message, and the button works again | |
