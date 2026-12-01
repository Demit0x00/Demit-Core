# BlackCore Remote — Android Phone Control

BlackCore Remote is intended exclusively for **remote control and support between Android phones**. One Android phone acts as the Controller and another as the Target. A relay server helps them connect across different networks.

## Scope
- Android phone-to-phone only (no PC, IoT, or general device management).
- Controller and Target roles, with explicit target-side pairing and session consent.
- QR / short-lived pairing code, authenticated relay, and device heartbeat.
- MVP relay commands: PING, STATUS, and RING.
- Visible connection/session indicator and Android foreground notification on the Target.
- Planned: consent-based screen sharing (MediaProjection), user-enabled accessibility actions for touch/navigation, and file transfer limited to user-selected content.

## Safety and permissions
- The Target user must initiate pairing and approve remote sessions.
- Screen capture and accessibility features require Android system/user permission.
- No stealth operation, hidden camera/microphone capture, arbitrary shell execution, clipboard harvesting, or private-file exfiltration.
- Users can end a session and revoke pairing at any time.

## Project structure
- `server/`: WebSocket relay prototype
- `android/`: native Android controller/target clients (planned)

## Run relay locally
1. `cd server && npm install`
2. Copy `.env.example` to `.env` and set a strong random `OWNER_TOKEN`.
3. `npm start`

The relay prototype uses volatile memory. Do not expose it publicly until TLS, persistence, rate limiting, and audit logging are configured.
