# Skrity

**Skrity** is a modern Android social media platform built with Kotlin, Jetpack Compose, Material 3, Firebase Authentication (Google Sign-In), and Cloud Firestore.

## Features
- **Feed & 24h Moments**: For You & Following streams, hashtag filters, photo posts (EXIF-aware compression), and ephemeral status notes.
- **Explore**: Search people and posts, filter by Latest/Top, and browse trending tags.
- **Real-time Messaging**: 1-on-1 direct messages with message deletion and live inbox search.
- **Activity & Safety**: Real-time notifications (likes, comments, reposts, follows), block/unblock accounts, and content reporting.
- **Smart Aurora Theme**: Pink & Light Sky Blue Material 3 palette with Light, Dark, and System modes.

## Download & Install APK (GitHub থেকে ইনস্টল করার নিয়ম)

This repository includes an automated **GitHub Actions** workflow (`.github/workflows/build-apk.yml`) that builds an installable Android APK (`Skrity.apk`) on every push to `main`.

1. Open the **Actions** tab (or **Releases** on the repo homepage) in GitHub.
2. Wait for **Build Skrity APK** to finish with a green checkmark.
3. Download **`Skrity.apk`** from **Releases → Skrity Latest Build** (direct `.apk` download), or download **`Skrity-APK`** from **Actions → Artifacts** and unzip it.
4. Open `Skrity.apk` on your Android phone and tap **Install** (enable *Install unknown apps* if prompted).

## Local Build (Optional)
Open the project in Android Studio and run the `:app` module on an Android device or emulator (API 24+).
