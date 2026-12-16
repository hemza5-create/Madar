# مدار — Madar

منصة أندرويد عالمية (Kotlin + Jetpack Compose + Material 3) لعرض الفيديوهات والمقالات والصور عبر 13 لغة عالمية، مع مشغّل فيديو تفاعلي يدعم اختيار الدقة والتحكم في استهلاك البيانات، واستوديو تحسين ونشر مباشر على فيسبوك وتيك توك وإنستغرام وX، ومزامنة سحابية عبر Firebase وWorkManager.

---

## الميزات الرئيسية | Key Features

- **دعم 13 لغة عالمية** مع تبديل فوري لاتجاه الواجهة (RTL / LTR) وترجمة المحتوى والترجمات النصية للفيديو.
- **مشغل فيديو تفاعلي** يتضمن قائمة منسدلة لاختيار الدقة (`Auto`, `2160p 4K`, `1080p HD`, `720p`, `480p`, `360p`) مع عرض معدل استهلاك البيانات المتوقع لكل دقة والتحكم في سرعة التشغيل.
- **استوديو النشر الاحترافي (Share Studio)** لتحسين الصور، إضافة النصوص بمكتبة خطوط متنوعة، وتجهيز المنشورات للنشر المباشر.
- **تكامل Firebase وWorkManager**: تسجيل الدخول عبر Google (Credential Manager)، حفظ ومزامنة مساهمات المستخدمين في Cloud Firestore، وتحديث دوري بالخلفية كل 15 دقيقة مع دعم السحب للتحديث (Pull-to-Refresh).
- **بنية متكيفة (Adaptive UI)** تدعم الهواتف والأجهزة اللوحية والشاشات القابلة للطي.

---

## متطلبات البناء | Build Requirements

- **JDK**: Java 21 (Temurin / Eclipse Adoptium موصى به)
- **Gradle**: `9.3.1` (مُضمّن عبر `./gradlew` و `gradlew.bat`)
- **Android Gradle Plugin**: `9.1.1`
- **Android SDK**: `compileSdk 36`, `targetSdk 36`, `minSdk 24`

---

## التشغيل والبناء محلياً | Local Setup & Build

### 1. استنساخ المستودع | Clone the repository
```bash
git clone <your-github-repo-url>
cd Madar
```

### 2. إعداد ملف البيئة ومفتاح التصحيح | Environment & Debug Keystore
انسخ ملف `.env.example` إلى `.env` (تُقرأ المتغيرات عبر `Secrets Gradle Plugin`):
```bash
cp .env.example .env
```

إذا لم يكن ملف `debug.keystore` موجوداً على جهازك (مستبعد عبر `.gitignore`)، أنشئه لتمرير إعدادات التوقيع الافتراضية للتصحيح:
```bash
keytool -genkeypair -v -keystore debug.keystore \
  -storepass android -alias androiddebugkey -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

### 3. إعداد Firebase (اختياري عند التفرع) | Firebase Configuration
يعتمد المشروع على `app/google-services.json` لربط المصادقة وCloud Firestore. في حال إنشاء مشروع Firebase جديد:
1. انسخ `app/google-services.json.example` إلى `app/google-services.json` واملأ بيانات مشروعك، أو حمّل الملف من لوحة Firebase.
2. انشر قواعد الأمان المرفقة في `firestore.rules` على قاعدة البيانات المحددة في `firebase.json`.

### 4. أوامر البناء والاختبار | Build & Test Commands
```bash
# على Linux / macOS
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug

# على Windows
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:assembleDebug
```

---

## التكامل المستمر وبناء وتنزيل ملف الـ APK | CI & APK Download

يتضمن المستودع سير عمل في `.github/workflows/android-ci.yml` يعمل على Node 24 وJDK 21 ويقوم عند كل `push` أو تشغيل يدوي (`workflow_dispatch`) أو وسم (`v*`) بما يلي:
1. تشغيل اختبارات الوحدة وبناء ملف `app-debug.apk` (وملف `app-release.apk` عند ضبط أسرار التوقيع `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
2. فحص الحزمة تلقائياً بأدوات SDK (`aapt2` و`zipalign -P 16` و`apksigner verify`) للتأكد من سلامة `AndroidManifest.xml` والتوافق (`minSdk 24` / `targetSdk 36`) والتوقيع v2.
3. نشر ملف `.apk` خام ومباشر (`Madar-v1.0-debug.apk`) في **GitHub Releases (`latest-apk`)** بجانب رفعه كـ Artifact.

### لماذا يظهر خطأ `Parse error (There was a problem parsing the package)` وكيف تتجنبه؟
- **لا تحاول تثبيت ملف `.zip`:** زر **Export / Download ZIP** في AI Studio أو **Code → Download ZIP** في GitHub ينزّل **كود المشروع المصدري** وليس APK. كذلك أي تحميل من **GitHub Actions Artifacts** يأتي مغلفاً داخل `.zip` ويجب فك ضغطه أولاً لاستخراج ملف `.apk`.
- **للحصول على APK مباشر وجاهز للتثبيت فوراً على أندرويد (Android 7.0+):**
  - **من GitHub Releases (الأسهل للهاتف):** افتح تبويب **Releases ← `latest-apk`** واضغط على **`Madar-v1.0-debug.apk`** (تجنب `Source code (zip)`).
  - **من AI Studio:** افتح قائمة **الإعدادات (Settings)** واختر إنشاء/تصدير **APK** (وليس Download ZIP).
  - **محلياً:** نفّذ `./gradlew :app:assembleDebug` ثم ثبّت `app/build/outputs/apk/debug/app-debug.apk`.

يمكنك إضافة المتغيرات أو الأسرار التالية من **Settings → Secrets and variables → Actions** ليتم حقنها تلقائياً أثناء البناء على GitHub:
`META_APP_ID`, `META_CLIENT_TOKEN`, `FACEBOOK_PAGE_ID`, `FACEBOOK_PAGE_ACCESS_TOKEN`, `INSTAGRAM_BUSINESS_ACCOUNT_ID`, `INSTAGRAM_ACCESS_TOKEN`, `X_CLIENT_ID`, `X_USER_ACCESS_TOKEN`, `TIKTOK_CLIENT_KEY`, `TIKTOK_ACCESS_TOKEN` (وأسرار التوقيع الاختيارية للإصدار: `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).

---

## هيكل المشروع | Project Structure

- `app/src/main/java/com/example/` — كود التطبيق الرئيسي، الشاشات، المكونات، ViewModel، ومستودعات البيانات والمزامنة.
- `app/src/main/res/` — الموارد، الخطوط، الأيقونات التكيفية، والصور.
- `gradle/libs.versions.toml` — إدارة موحّدة لإصدارات المكتبات والإضافات.
- `firestore.rules` & `firestore.test.js` — قواعد أمان Firestore واختباراتها.
- `.github/workflows/android-ci.yml` — خط بناء واختبار تلقائي على GitHub.
