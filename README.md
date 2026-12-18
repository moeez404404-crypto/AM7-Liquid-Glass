# AM7 Liquid Glass

An Android 8.0+ starter project for a glass-inspired control panel overlay.

## Build
Push to GitHub and open **Actions → Build Android APK**. The workflow builds a debug APK and uploads it as an artifact.

## Install
Download the artifact from a successful workflow run, extract the APK, and install it on your Android device. Android may ask you to allow installation from the browser or file manager.

## Permissions
- Overlay permission is required to show the floating panel.
- Notification access is optional and must be enabled by the user in Android Settings.

## Important Android limitations
Third-party apps cannot fully replace the protected Android System UI notification shade or Control Center. Some system toggles are restricted by Android/OEM policy. This starter provides an overlay and opens supported Android settings panels; it does not claim to replace SystemUI.

This is an early starter build, not the final polished Liquid Glass design.
