# Away Agent — personal WhatsApp reply assistant
Android prototype for a personal away-reply assistant. Uses Android's notification listener and the **existing** WhatsApp notification Reply action. It does not log in to WhatsApp, replace it, pair a device, read chat history, bypass authentication-required actions, or use Accessibility. No Business account is required for this experimental method.

**Read first:** WhatsApp's personal account automation is not officially supported and can violate its terms. Automated messaging may cause restrictions or a ban. There is no guarantee that this implementation is permitted or works on your version of WhatsApp. If preserving your number matters, prefer manual review or the official WhatsApp Business tools; don't activate automatic sending. The supported personal Agents feature allows you to chat with an agent, rather than grant it access to other conversations. See the links below.

## What you received
- Android source for Android 9+ (API 28), Java, notification access, built-in dashboard.
- Local smart-reply mode (small offline Naive Bayes intent classifier; no backend or external data transmission).
- AI mode: Python HTTPS backend classifies the latest eligible message's intent and language with OpenAI; chooses a short, predetermined appropriate reply in English, Hindi, or Hinglish. This is intentionally not an unrestricted AI impersonator.
- Separate manual-review and automatic sessions, duration 1/4/8 hours, exact-name allowlist, verify chat in review first, explicit auto risk confirmation, stop button, in-memory drafts, sensitive-message screening, attempt caps.
- GitHub Actions APK build workflow, Render example blueprint, nine backend unit tests.

**Build/validation status:** The Python backend's nine unit tests passed with mocked model calls. The Android source and local classifier are not compiled and not tested on a phone or live WhatsApp. No APK or live backend is included. The build workflow is provided so you can produce an APK; it has not been executed here. This installation is a prototype, not a production-ready release.

## 1. Create the APK on GitHub (no Android Studio required)
1. Extract the ZIP on your computer.
2. Sign in at https://github.com/new and create a **private**, empty repo named `away-agent` (do not initialise with README if using the commands below).
3. Open a terminal in the extracted `agent-project` folder (where README.md is).
4. Run these commands, replacing the repo URL with your actual private repository URL. Include the hidden `.github` folder, otherwise the Actions workflow will be missing.

```sh
git init
git add .
git commit -m "Add Away Agent"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/away-agent.git
git push -u origin main
```

Use GitHub's normal authentication flow if asked. Never commit an API key or backend token. Alternatively use your Git GUI and include all hidden files.
5. Open your repo's **Actions** tab. Select **Build Away Agent APK**, then **Run workflow** (branch main). Wait until the build completes. GitHub Actions availability/minutes depend on your account.
6. Open the successful run and download its `away-agent-debug` artifact. Extract the artifact ZIP; it contains `app-debug.apk`. Transfer it to your Android phone over USB or a private file transfer.
7. Only install this APK if you recognise the repo and build result. This is a debug build for personal testing only. Android may show the usual installation security prompt. Keep the existing official WhatsApp installed.

Alternative: install Android Studio from https://developer.android.com/studio, open the `android` directory, choose JDK 17 and Android SDK 35, sync with Gradle 8.9/Android Gradle plugin 8.7.3, then Build > Build APK(s), or use a connected device. If Studio prompts for Gradle setup, use a compatible Gradle 8.9 installation. A pre-generated Gradle wrapper is not included.

## 2. Test privately on your Android phone
1. Open Away Agent. Tap **Open notification access settings**. Find Away Agent and grant notification access **only if you understand the broad access you're granting**. Android allows a notification listener to see other apps' notifications; this source checks that the package is the official personal WhatsApp (`com.whatsapp`) before parsing new notices. If your device blocks the permission, review Google's official restricted-settings guidance and decide whether to proceed; don't defeat security controls or install untrusted APKs.
2. Return to Away Agent. Confirm **Connected**.
3. Save a consenting friend's contact with a unique display name in WhatsApp (avoid duplicate names). Add their exact WhatsApp notification display name to the allowed list, one contact per line.
4. Leave cloud AI backend unchecked to use the offline context-aware classifier. Select 1 hour and **Start review session**.
5. Close WhatsApp and ask that friend to send a *new* ordinary text message (e.g. "Hello, are you free?"). Leave the notification present, not swiped away. Check Away Agent. It should show a draft if the exact matching message notification is supported. **Verify the sender and reply action in the notification and the original chat after testing.** Do not open/read the chat before sending the draft because that may remove the notification.
6. If confident this is the correct unique individual chat, tap **Verify this chat for future automatic replies**. Tap **Send this draft** only if you want to submit it, then check the original WhatsApp conversation to confirm delivery. Agent status only confirms it invoked the notification action, not actual WhatsApp delivery.
7. To test controls: stop the session; try a message from an unlisted contact and a group chat; neither should receive replies. Test a message containing a fake sensitive keyword, e.g. "My OTP is 123456"; no reply should be generated or uploaded.
8. If notifications are not supported, leave the app in review/off mode. Do not change the parser to ignore group or authentication checks. Check exact display name, notification text visibility, individual chat, and availability of WhatsApp's Reply button. Android/WhatsApp versions and power management can still prevent operation.

## 3. Deploy the AI backend
The offline classifier works without a server if your notification format is compatible. For optional cloud AI, host the Python backend with HTTPS and a separate private backend token. This avoids storing your OpenAI API key on your Android phone. API use is separately billed; create a project key and set an appropriate usage budget. Your ChatGPT subscription does not automatically provide API credits.

- Open https://platform.openai.com/api-keys and create a project API key. Keep it only in your server's private environment variables.
- Generate a separate token on your computer:
  ```sh
  python -c "import secrets; print(secrets.token_urlsafe(48))"
  ```
- Use https://dashboard.render.com/ (or your own secure HTTPS web host). Sign in and connect your private GitHub repository. In Render, create a new **Web Service** with the following values:

| Field | Value |
|---|---|
| Root Directory | backend |
| Runtime | Python 3 |
| Build Command | pip install -r requirements.txt |
| Start Command | gunicorn --workers 1 --threads 4 --timeout 30 --bind 0.0.0.0:$PORT app:application |
| Health Check Path | /health |
| Environment variable OPENAI_API_KEY | your real project API key (secret) |
| Environment variable AGENT_TOKEN | your generated backend token (secret) |
| Environment variable OPENAI_MODEL | gpt-4o-mini (configurable) |

You may instead use the included render.yaml blueprint and copy its generated AGENT_TOKEN from the service environment. Use one worker, since rate caps are process-local. Choose an appropriate host plan: free services may sleep or time out, and paid hosting and API calls may incur costs. Do not include message content in your host logs.

When deployment succeeds, visit your service's `https://YOUR-SERVICE.onrender.com/health`. It should show `{"ready":true}` (configuration check only, not proof of a successful AI request).

In Away Agent, stop the old session, then check **Use my AI backend**, enter the exact URL `https://YOUR-SERVICE.onrender.com/reply` and your separate backend token. Do not enter your OpenAI key in the app. Confirm that your selected contacts have been informed and agree to AI processing. Start another review session. Send a harmless new test message from your friend (respect the 20 minute per-contact cooldown). Inspect the draft and original chat. Network or model failures cause no reply, not a fallback send.

## 4. Activate and deactivate
**Recommended:** review mode. Review sessions never send without your explicit Send action.
**Experimental:** auto mode. After a successful review test and chat verification, stop the review session, confirm the names and settings, select a duration, tap **Start automatic session**, read the risk prompt and accept only if you understand it. With the phone on, online, and the listener running, new eligible notifications may be answered without a laptop. Previously verified exact chat identity is required. Wait at least 20 minutes after the last attempted reply to the same contact before testing auto.
Press **Stop session** to disable new replies and drafts. A network request already in progress may finish, but the result is discarded. Sessions expire and are not restored after process restart or reboot. To fully revoke access, turn off Away Agent's notification access in Android settings and uninstall it if no longer needed. Revoke the backend token/API key and delete the hosting service if done.

## Important limitations and privacy
- No official API for auto-replying across personal WhatsApp chats. WhatsApp policy explicitly warns against automated messaging: possible restrictions/bans, even at low volume.
- Notification access is sensitive and broad. The agent checks the package before inspecting messages, but Android grants the permission at the device level. A sideloaded debug APK carries additional trust risk.
- The phone must stay powered on, connected, and able to receive actionable notifications. Muted chats, dismissed notifications, hidden previews, foreground WhatsApp, media and voice notes, unsupported notification layouts and some device lock conditions may prevent replies. It does not turn notifications off, change security settings, or send first messages.
- Matching uses exact display name, MessagingStyle sender metadata, group markers and a hashed chat identity (shortcut/sender metadata or notification key fallback). Names/metadata can be ambiguous or change. Use unique names, verify chats yourself, and avoid critical conversations. Its group filter is best-effort, not a guarantee. If it cannot verify an action, nothing is sent.
- Sensitive screening is conservative and incomplete. Sensitive keywords and obvious numeric codes are rejected before upload, and model classification can select "hold". No system can reliably detect all private/urgent content. Use only consenting low-risk chats. Status appears in the app, not as an emergency paging system; never rely on it to handle an urgent situation.
- On a cloud session, eligible text travels from your phone to your host and OpenAI. No sender name/number, chat history or message IDs are deliberately sent; message text itself can contain identifying information. This leaves WhatsApp's end-to-end encrypted environment. The app does not persist message text or draft content and keeps the backend token only in app memory; backend source has no chat database and requests use store=false, but external hosting and AI provider policies still apply.
- AI classifies the latest text into limited categories. Replies are fixed English/Hindi/Hinglish templates to reduce misquoting, hallucinations and commitments. Explicit AI disclosure is always prefixed. No long-term conversational memory, media handling, calendar knowledge, or free-form imitation.
- At most 10 reply-generation attempts during a session, one per contact per 20 minutes, and one global attempt per 30 seconds. Skipped messages may not be queued or revisited. The backend has 5 calls/minute and 60 calls/24 hours per running process, not a durable quota; set an independent billing limit. Attempt state may reset on restart.
- A notification that changed while generating the reply is discarded. An app status saying "submitted" is not a delivery receipt. Stop cannot retract an already submitted message.
- Review is safer, not a guarantee of compliance with WhatsApp's rules. For a reliable sanctioned unattended solution, check eligibility for WhatsApp Business away messages/Meta Business Agent, or official Business Platform support.

## Developer testing
```sh
cd backend
python -m unittest -v
```
Tests mock OpenAI and cover authentication, sensitive message blocking, language/intent selection, ignoring model-generated reply text, invalid data, upstream failures and rate caps. For local development only, set environment variables and run `python app.py`; it binds to loopback. Phone integration requires HTTPS; never disable TLS validation or use an insecure public tunnel.

## Official references
- WhatsApp responsible use and automation: https://faq.whatsapp.com/361005896189245/
- Account restrictions: https://faq.whatsapp.com/717472490411581/
- About AI experiences on WhatsApp: https://faq.whatsapp.com/1002544104126998/
- Android notification listener: https://developer.android.com/reference/android/service/notification/NotificationListenerService
- Android notification direct reply: https://developer.android.com/develop/ui/views/notifications/build-notification#reply-action
- Android restricted settings: https://support.google.com/android/answer/12623953
- OpenAI key safety: https://help.openai.com/en/articles/5112595-best-practices-for-api-key-safety
