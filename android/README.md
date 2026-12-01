# Android client (early MVP)

Native Kotlin client scaffold for a consent-based phone-to-phone relay.

## Build
Open `android/` in Android Studio, or use the GitHub Actions workflow. Requires Android SDK 35 and JDK 17.

## Current limitations
- Controller authentication uses the relay's shared owner token. Do not embed it in a public build.
- Target pairing is initiated by the Target app and uses a short-lived relay code. This is an early prototype, not production security UX.
- Target currently acknowledges PING/STATUS/RING. RING is a placeholder acknowledgement.
- No screen capture, accessibility control, file transfer, or remote input is implemented.
- Relay prototype uses in-memory state; production needs TLS/WSS, authorization hardening, rate limits, persistent pairing, revocation, and audit.
