Abid Farooq CNC - Firebase connected PWA starter

Files:
- index.html: existing workshop billing app with Firebase Email/Password auth and Firestore sync hooks.
- FIRESTORE_RULES.txt: required Firestore security rules.

Setup:
1. Firebase Console > Firestore Database > Rules: paste FIRESTORE_RULES.txt rules and Publish.
2. Authentication > Sign-in method: Email/Password must be enabled.
3. Serve this folder from HTTPS (for example your existing Netlify site). ES module imports will not work reliably from file://.
4. Open the site, create an account with an email/password, and test with sample bills first.

Important:
- Existing bills remain in this browser's localStorage. The app merges cloud bills by bill ID.
- Test sync with a backup first. This starter sync stores a user's bills as one Firestore document; it is suitable for a small initial test, not a large multi-user production system.
- Do not publish permissive Firestore rules. Keep the supplied UID-based rules.
- This is a PWA/web app update, not a signed Android APK yet.


Version 2 change: Login, logout, email/password, and sync controls are now on a separate "آن لائن اکاؤنٹ / سنک" page opened from the navigation. They no longer appear on the New Bill screen. Existing billing and Firebase code are otherwise preserved. Deploy the contents of this ZIP as a new Netlify version/site. Keep a backup before replacing any existing site.
