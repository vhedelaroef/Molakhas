# إعداد تشغيل Gemini المدمج تلقائياً في نسخة Release APK

لا يحتاج المستخدم النهائي إلى نسخ أو إدخال أي **Debug Token** أو مفتاح API لتشغيل **Gemini المدمج** في نسخة **Release APK**.

## لماذا يظهر الرمز الطويل (Debug Token) حالياً؟
- الرمز الطويل (`App Check Debug Token`) يظهر **فقط في نسخ Debug APK** المخصّصة للتطوير.
- في نسخة **Release APK** يتم استبعاد كود `DebugAppCheckProviderFactory` تماماً من الحزمة (`src/debug` لا يدخل في Release)، ويعمل التطبيق تلقائياً عبر **reCAPTCHA Enterprise** (أو **Play Integrity** إذا نُشر على Google Play).

## خطوات التفعيل لمرة واحدة (للمطوّر فقط)

### 1. أسرار GitHub Actions (لتوليد Release APK موقّع)
أضف هذه الأسرار في `Settings → Secrets and variables → Actions`:
- `GOOGLE_SERVICES_JSON` (أو `GOOGLE_SERVICES_JSON_BASE64`): ملف `app/google-services.json` الخاص بالحزمة `com.aistudio.mulakhis.kqvtrm`.
- `RELEASE_KEYSTORE_BASE64`: نسخة Base64 من ملف التوقيع (`my-upload-key.jks` بـ alias `upload`).
- `RELEASE_STORE_PASSWORD`: كلمة مرور الـ Keystore.
- `RELEASE_KEY_PASSWORD`: كلمة مرور المفتاح.
- اختياري (للنشر على Google Play فقط): `USE_PLAY_INTEGRITY_APP_CHECK=true`.

> للتوزيع الخارجي المباشر (ملف APK خارج Google Play) اترك `USE_PLAY_INTEGRITY_APP_CHECK=false` حتى يعمل **reCAPTCHA Enterprise** تلقائياً.

### 2. إعداد Firebase Console
1. افتح مشروع Firebase (`core-result-386316`) → **Project Settings** → تطبيق Android `com.aistudio.mulakhis.kqvtrm`.
2. أضف بصمتَي **SHA-1** و **SHA-256** لمفتاح الـ Release (تُطبع تلقائياً في سجل GitHub Action عند بناء Release APK).
3. افتح **App Check** → تطبيق Android:
   - للتوزيع المباشر (APK): فعّل **reCAPTCHA Enterprise** وتأكد أن Site Key يطابق `recaptcha_site_key` في `app/src/main/res/values/firebase_applet_config.xml`.
   - للنشر على Google Play: فعّل **Play Integrity**.
4. تأكد من تفعيل **Firebase AI Logic (Gemini Developer API)** في لوحة Firebase.

### 3. بعد التفعيل
- نزّل ملف **`mulakhis-release-apk`** من تبويب **Actions** في GitHub.
- ثبّته على أي هاتف: سيعمل **Gemini المدمج تلقائياً** بدون تسجيل دخول وبدون أي Token يدوي.
