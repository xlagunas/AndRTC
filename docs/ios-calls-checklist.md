# Real calls on the iPhone

What no automatic test can check: two real phones, on the production servers. Not tried yet.

A Debug build with the production addresses is used, because only Debug opens `viv-debug` links. To call from Android to
the iPhone without pushes, both join a room chosen for the test, Android first.

| Check | iPhone → Android | Android → iPhone |
|---|---|---|
| Same Wi-Fi: both see and hear each other | | |
| One phone on mobile data (TURN) | | |
| Mute, camera off, flip camera | | |
| Each side hangs up | | |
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
