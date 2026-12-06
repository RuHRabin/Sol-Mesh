# sol-mesh

Decentralized, serverless peer-to-peer messaging and direct file transfer for Android.
No central server: peers find each other on the local network (UDP multicast) or over the
internet (Kademlia DHT), authenticate with Ed25519 identities, and talk over end-to-end
encrypted (X25519 + Double Ratchet + AES-256-GCM) connections.

## Features

- **No server.** Peers find each other on the same Wi-Fi with zero-config UDP multicast, or across the internet through a Kademlia DHT.
- **Your identity is a key pair.** Each device has an Ed25519 identity, stored encrypted with an Android Keystore key. There are no accounts.
- **End-to-end encrypted chat.** Peers authenticate with a Noise-style triple Diffie-Hellman handshake, then talk through a Signal-style Double Ratchet (X25519, HKDF, AES-256-GCM) with forward secrecy and replay protection.
- **Direct file transfer.** Files are sent in encrypted chunks straight from one phone to the other.
- **Local storage only.** Messages are stored on the device in a Room (SQLite) database and never sent to a remote server.
- **Jetpack Compose UI** with Home, Peers, Chat, Transfers and Identity screens. Android 8.0 (API 26) and newer.

## Design documents

See [ARCHITECTURE.md](ARCHITECTURE.md), [NETWORK_PROTOCOL.md](NETWORK_PROTOCOL.md),
[CRYPTOGRAPHY.md](CRYPTOGRAPHY.md), [SECURITY.md](SECURITY.md) and [TESTING.md](TESTING.md).

## Build

- Locally: open the project in Android Studio and run the `app` configuration, or run
  `gradle :app:assembleDebug` (JDK 17, Gradle 9.3.1, Android SDK 36).
- Debug builds expect a `debug.keystore` in the project root (git-ignored). Create one with:
  `keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug"`
- On GitHub: the workflow in `.github/workflows/android.yml` builds the debug APK and
  publishes it as a build artifact.

## Tests

`gradle :app:testDebugUnitTest`

## Author

Made by **Rakib Ul Hasan Rabin** ([ruhrbin.site](https://ruhrbin.site), [GitHub](https://github.com/RuHRabin), [X](https://x.com/RuHRabin)).

## License

[Apache License 2.0](LICENSE).
