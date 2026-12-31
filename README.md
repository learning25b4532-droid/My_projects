# Away Agent 1.1 — offline personal WhatsApp assistant

A privacy-minimized revision of Away Agent for Android 9+. This is an independent, unofficial prototype, not affiliated with WhatsApp or Google. This build does not use any web API or have the Internet permission. The phone and WhatsApp still need internet connectivity to receive and deliver messages.

## Important installation limitation

Google Play Protect can block sideloaded apps declaring notification listener access in certain markets. This is the exact permission required for automatic notification-based background replies, and this release retains it. The revised permissions are a privacy improvement, not a workaround for Google's security checks. Keep Play Protect enabled. If blocked, do not install; request a developer review through Google's official app verification appeal:
https://support.google.com/googleplay/android-developer/answer/2992033

APK creation in GitHub Actions does not constitute Google approval. Physical-device operation and approval have not been verified.

## Permissions and behavior

- Notification access (Android may expose notifications from multiple apps; the listener filters for com.whatsapp before processing message text).
- No Internet, contact list, SMS, location, camera, microphone, Accessibility, storage or overlay access; no cloud service or API key.
- A local intent classifier chooses conservative fixed replies in English, Hindi and Hinglish; no generative chat model.
- Exact allowlisted contacts and individually verified notification identities only. Uses normal notification reply actions; skips ambiguous, group, sensitive, stale, unsupported or authentication-required notifications.
- Opt-in time-limited sessions, rate limits, stop control. Session expires or stops on process restart/permission loss. No message content saved to disk; contact names and hashed chat identities are stored locally. Automatic replies identify themselves as the assistant.
- Personal WhatsApp automation is unofficial and risks account restrictions. Do not use for mass messaging, important commitments or unknown contacts.

## Activation (only if Google permits installation)

1. Install the official build of this project after any necessary security review; if blocked, stop.
2. Open Away Agent, inspect its disclosure, and enable notification access if you accept the risks.
3. Enter 1–10 exact, unique display names of consenting individual contacts. Keep WhatsApp notifications enabled.
4. Start a review session and ask each contact to send a new ordinary message. Verify the correct draft and original conversation, then tap Verify this chat. Send or discard the draft.
5. Stop the review session, choose an away duration and start an automatic session. For the authorized duration the system notification listener can operate in the background with the screen locked where WhatsApp supplies a valid reply action and Android permits it.
6. Test one contact first. Stop the session at any time or revoke notification access in Android Settings.

The app is deliberately not a 24/7 always-on bot, and muted chats, missing notifications, device restrictions or process restarts can prevent replies. Official WhatsApp Business away messages are an alternative if custom AI replies are not essential.

## Build

GitHub Actions on branch away-agent-offline tests the classifier, assembles the debug APK with the preinstalled Android API 35 SDK and Java 17, checks its signature and audits the manifest permissions. Download the artifact from the successful workflow. A debug build is for development, not production distribution.
