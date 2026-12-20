#!/usr/bin/env bash
# One-time setup. Needs: Node 18+, JDK 17, Android SDK (or just use the GitHub workflow).
set -e
npm i -g cordova@13
node patch-index.js
cordova platform add android@15 || true
cordova plugin add ./plugins-src/cordova-plugin-tripnative  || true
cordova build android --debug
echo
echo "APK: platforms/android/app/build/outputs/apk/debug/app-debug.apk"
