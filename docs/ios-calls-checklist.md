# Real calls on the iPhone

What no automatic test can check: two real phones, on the production servers. In progress.

A Debug build with the production addresses is used, because only Debug opens `viv-debug` links. To call from Android to
the iPhone without pushes, both join a room chosen for the test, Android first.

The Android → iPhone column waits until the iPhone gets pushes (decided on 2026-12-25): the room link does not open the
Android app, because the server's `assetlinks.json` still names its old application id.

| Check | iPhone → Android | Android → iPhone |
|---|---|---|
| Same Wi-Fi: both see and hear each other | OK (2026-12-25) | |
| One phone on mobile data (TURN) | | |
| Mute, camera off, flip camera | Mute and camera off: OK. Flip: it crashed; fixed, to try again | |
| Each side hangs up | iPhone hangs up: OK. Android hangs up: | |
| Nobody answers: it closes after 45 s | | n/a |
| Wi-Fi lost for 10 s and back | | |
| iPhone in the background for 20 s: the sound goes on, the camera comes back | | |
| A normal phone call comes in on the iPhone, and ends | | |
| Bluetooth headphones connected in the middle | | |
| Second call right after the first | | |

| Other checks | Result |
|---|---|
| Call between two Android phones | |
| Three 20 s recordings of a connected call (under 5 ms/s, no hang over 250 ms) | |
| Opening and hanging up a call: no hang over 250 ms | |
