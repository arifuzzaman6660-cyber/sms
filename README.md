# Mango SMS Reader (Android)

bKash / Nagad / Rocket-এর SMS পড়ে অ্যাডমিন প্যানেলের `smsLogs`-এ পাঠায়।

## APK বানানো (সবচেয়ে সহজ: GitHub Actions)
1. github.com-এ একটা নতুন (Private) repository খুলুন।
2. এই ZIP-এর সব ফাইল (`.github` ফোল্ডার সহ) repository-তে আপলোড করুন।
3. Actions ট্যাব > "Build APK" > Run workflow। ৫-৮ মিনিট পর Artifacts থেকে `MangoSmsReader-debug-apk` ডাউনলোড করুন, ভেতরে `app-debug.apk`।

বিকল্প: Android Studio-তে এই ফোল্ডার Open করে Build > Build APK(s)।

## ফোনে সেটআপ
1. APK ইনস্টল করুন (Unknown sources অনুমতি দিন)।
2. Android 13+ হলে: Settings > Apps > Mango SMS Reader > ⋮ > **Allow restricted settings**।
3. অ্যাপ খুলে **SMS Permission দিন**।
4. অ্যাডমিন প্যানেল > SMS > Generate New Key — Key কপি করে অ্যাপে বসান, Save চাপুন।
5. "Method Settings Sync" চাপুন, তারপর "Test SMS পাঠান"। অ্যাডমিন প্যানেলের SMS লগে এন্ট্রি দেখা যাবে।
6. Battery Optimization বন্ধ করুন, নইলে কিছু ফোন ব্যাকগ্রাউন্ডে অ্যাপ বন্ধ করে দেয়।

## নিয়ম
- Firestore rules Publish করা থাকতে হবে।
- অ্যাডমিন প্যানেলে Key Disabled হলে অ্যাপ "Rejected (403)" দেখাবে।
- একই TrxID দুইবার গেলে দ্বিতীয়বার "Duplicate" দেখায়, কোনো সমস্যা নেই।
