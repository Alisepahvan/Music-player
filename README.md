# Sonora Music Player

پخش‌کنندهٔ موسیقی آفلاین اندروید با کتابخانه، فهرست پخش، اکولایزر و پخش در پس‌زمینه.

## ساخت و نصب

- حداقل نسخهٔ اندروید: Android 7 (API 24)، شامل Android 10
- JDK 17 و Android SDK Platform 36.1 برای ساخت لازم است.
- برای ساخت APK قابل نصب:

```bash
./gradlew assembleDebug
```

APK امضاشدهٔ آزمایشی در `app/build/outputs/apk/debug/app-debug.apk` ساخته می‌شود. نصب با ADB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

نسخهٔ Debug با کلید آزمایشی اندروید امضا می‌شود. ساخت Release برای انتشار نیاز به keystore و متغیرهای `KEYSTORE_PATH`, `STORE_PASSWORD` و `KEY_PASSWORD` دارد.
