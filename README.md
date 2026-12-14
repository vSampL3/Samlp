# SA-MP Hub (Android)

An independent Android launcher project for a managed GTA San Andreas + SA-MP experience.

## Project goals

- Build an original Android launcher UI and application.
- Check a server-published manifest and verify managed files with SHA-256.
- Download only missing or changed *authorized mod files*.
- Stage updates safely, verify them, and apply them only inside the app-managed game directory.
- Provide server profiles and connection settings.
- Integrate a separately licensed/authorized SA-MP Android client component after compatibility is verified.

## Important technical boundaries

- This repository does not include proprietary GTA San Andreas game assets or third-party client binaries.
- The launcher cannot assume it can modify another app's private game files on modern Android.
- A working SA-MP Android client integration must be verified before promising in-app game launch or automatic mod loading.
- Server protocol compatibility (SA-MP 0.3.7 R2) and Android client compatibility are separate checks.

## Current status

Initial Android project scaffold. The first milestone is a buildable launcher shell; file synchronization and client integration will be implemented only after their Android storage and client compatibility paths are validated.

## Build

The GitHub Actions workflow builds a debug APK on pushes and pull requests.
