# ACHAK VPN PRO 2027 — Architecture (Phase 1)

Status: design + file manager core. Not yet compiled or tested on a device.

## Layers
- `core` (pure Kotlin, JVM-testable): file manager, later: profile model, config validation.
- `app` (Android): UI (Compose), ViewModels, `VpnService` subclass, engine adapter, Keystore storage.
- Engine adapter: wraps Xray-core via an official AAR, behind an interface so the UI never touches native code.

## Connection state rule
`CONNECTED` is emitted only after the engine reports a successful start and the TUN interface is up.
Any failure moves the state to `ERROR`, never to `CONNECTED`.

## File manager guarantees
- All paths are confined to the app root (traversal rejected).
- Writes are atomic (temp file + ATOMIC_MOVE).
- Backup/restore uses ZIP; restore rejects entries escaping the root.

## Not yet verified
- Kotlin compilation and JUnit tests (no Kotlin compiler available in the current environment).
- Android build, VpnService behaviour, Xray integration, DNS leak checks.

## Profiles (added)
- `core/.../profile/VlessProfile.kt`: parses `vless://` share links with validation (UUID, port, network, security, REALITY public key) and exports them back. Covered by `VlessProfileTest`.
- Tunnel engine is still not bundled, so the app does not connect yet.
