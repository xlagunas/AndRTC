# Google login and notification permission

Status: approved on 2026-12-24.

## Intent

Let people enter Viv with their Google account, and make sure they can receive calls once they are in.
The backend part of Google login is merged (`andrtc_backend`, PR 80); the app has none of it. The app also never
asks for the notification permission, so on a new install on Android 13 or later incoming calls are not shown.

## Goals

- Log in or register with Google on Android, with the screens and logic in shared code.
- Link Google to an existing password account.
- Ask for notifications with an explanation, whatever the login method.

## Non-goals

- Apple and Facebook login: the backend does not support them.
- The iOS implementation of Google sign-in and of the notification request. Only the interfaces are prepared.
- Unlinking Google, or adding a password to a Google-only account.
- Showing the Google picture in avatars.
- Changing the camera and microphone screen, which is still shown on the first call.

## Constraints

- Work starts from `kmp-migration`, not `main`: `user`, `contact` and `push` are already multiplatform there.
- The application id there is `dev.xlagunas.viv`, so the Google clients must use the new ids.
- The backend creates a Google account only after the person confirms a username.
- The backend never joins accounts by email.
- A nonce lasts 30 minutes and can be spent once. A failed attempt does not spend it.

## Approaches

**How to get the Google token**

1. *Credential Manager with "Sign in with Google"* (proposed). The current Google API, with a native account sheet.
   It accepts our nonce. It needs Google Play services.
2. *Browser login (OAuth)*. Works without Play services, but needs a redirect, more code and a worse experience.
3. *Firebase Auth*. Adds a second session system, and its tokens are not the ones the backend verifies.

**When to ask for notifications**

1. *After entering, before contacts* (proposed). The person has just joined and the reason is clear.
2. *At first launch*. Asks before the person knows what the app does.
3. *A banner in contacts*. Less intrusive, but easy to ignore, and missed calls are the main failure of the app.

## Part 1: notifications (first PR)

- A full-screen page, in the style of the camera and microphone one: title "So people can call you", a line of
  explanation, "Allow" and "Not now".
- It is shown before contacts when the permission is missing and it has not been shown in this session. That covers a
  new login and a person who was already logged in when they updated the app.
- "Allow" opens the system request. Any answer continues to contacts. "Not now" also continues.
- It is not shown again until the next login. "You" gets a "Notifications are off" row, only while they are off, that
  opens the system settings.
- Below Android 13 there is no runtime permission: the page is never shown. The row still appears if the person
  turned notifications off.
- `POST_NOTIFICATIONS` is declared in our own manifest.
- Platform access goes behind a small interface, so the decision and the screen are shared.

## Part 2: Google login (second PR)

**Log in screen.** "Continue with Google" goes below the form, after a separator. Both ways of logging in are disabled
while one is in progress. Closing the Google sheet returns to the screen with no error.

**Flow**

1. Ask the backend for a nonce (`POST /auth/social/nonce`).
2. Get a Google ID token that carries it.
3. Send it (`POST /auth/social`).
4. `AUTHENTICATED`: save the session exactly as the password login does, including the push token, and enter.
5. `REGISTRATION_REQUIRED`: open the "Choose your username" screen.

**Choose your username.** Username, first name and last name are prefilled and editable; the email is read-only.
Username and first name are required. "Create account" calls `POST /auth/social/register` and enters the app.
The Google token stays in memory only. If the process dies, the person starts again from Log in.

**Errors**

| Backend answer | What the person sees |
|---|---|
| `USERNAME_TAKEN` | Error on the field, and the new suggestion filled in |
| `EMAIL_IN_USE` | "You already have an account with this email. Log in with your password to link Google." |
| `INVALID_TOKEN` | "Google sign-in expired. Try again.", back on Log in |
| `EMAIL_NOT_VERIFIED` | "Verify your email with Google first." |
| `UNSUPPORTED_PROVIDER`, `PROVIDER_UNAVAILABLE` | "Google sign-in is not available right now." |
| `IDENTITY_IN_USE` (linking) | "This Google account belongs to another Viv user." |
| `ALREADY_LINKED` (linking) | "Your account is already linked to another Google account." |
| Network or anything else | The generic error used today |

**Linking.** After `EMAIL_IN_USE`, the next password login shows a message in contacts with a "Link Google" action.
"You" also has a "Link Google" row. Both get a new nonce and token, then call `POST /user/identities`.
The API does not say whether an account is already linked, so the row is always shown; linking the same account twice
succeeds. Hiding it would need a small backend change, left out here.

**Shape of the code.** `GoogleTokenSource` is an interface in shared code: it takes a nonce and returns a token,
a cancellation or a failure. The Android implementation uses Credential Manager. The web client ID is injected from
`app`. If it is missing, or the platform has no implementation, the button and the row are hidden.

## Testing

- Core tests on the JVM with the real repositories and `FakeBackend`: each answer in the table, disconnects, malformed
  bodies, cancellation, and that no token is left behind after a failure.
- The decision to show the notifications page: missing, granted, already shown, Android 12 or earlier.
- Roborazzi baselines, light and dark: Log in (changed), Choose your username, notifications page, "You" (changed).
- Maestro: Google login of an existing user, Google registration, and "Not now" on notifications. The `e2e` build uses
  a fake `GoogleTokenSource`, and `e2e-backend` gets the new endpoints. Existing flows need the new page handled.
- By hand, before release: a real Google account on a real device. No automatic test covers it.

## Needed from the owner

1. In Google Cloud, create Android clients for `dev.xlagunas.viv` and its development id, with the SHA-1 of each
   signing key (including the Play signing key), and a web client if there is none.
2. Set `GOOGLE_CLIENT_IDS` on the server to the web client ID, which is the audience of the Android tokens.
3. Back up the database before the release, as backend PR 80 asks, if that release has not happened yet.

Both PRs can be built and tested without these. Google login only works for real once 1 and 2 are done.

## Left to the builder

Names, exact copy in the three languages, icon placement within Google's branding rules, and how the pending
"Link Google" message is stored.
