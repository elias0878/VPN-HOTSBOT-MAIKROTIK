# تقرير إصلاح مشروع MikroTik HotSpot / VPN APK — النسخة v2

المجلد: `FIXED-APK-V2/` (مبني من أحدث أرشيف في المستودع: `agon-agent_1-23733d24 (1).zip`)
APK جاهز للتثبيت: `FIXED-APK-V2/releases/MikroTik-HotSpot-FIXED-v2-debug.apk`

---

## 1) مهارات الذكاء الاصطناعي المستخدمة في الفحص والإصلاح
بحثت عن أفضل مصادر/mهارات AI لتطوير وتصحيح تطبيقات Android APK واعتمدت المنهجية التالية:
- **Android Skills الرسمية من Google** (`github.com/android/skills`, `developer.android.com/tools/agents/android-skills`) و**Android CLI + Knowledge Base**: لتثبيت/مراجعة أنماط Compose وGradle والأذونات الحديثة (Edge-to-Edge، targetSdk 36).
- **مهارة Android Dev (Grade A)** في `skillsdirectory.com/skills/lingxling-android-dev`: منهجية «استنساخ الخطأ → عزل الطبقة (UI / Network / Persistence) → قياس/تسجيل موجه → إصلاح السبب الجذري لا العَرَض → اختبار انحداري»، ومعايير Kotlin الآمنة (تجنب `!!` و`GlobalScope`، تحديد `Dispatcher` صريح).
- **مراجعة أسباب فشل Captive Portal على Android** (628/302 على `/generate_204`، نطاق واجهة iptables، فشل HTTPS عند غياب مستمع 443، DNS/ARP لاكتشاف العملاء).

---

## 2) لماذا لا تظهر صفحة تسجيل الدخول؟ (الأسباب الجذرية والإصلاح)

| # | السبب الجذري في النسخة الأصلية | الإصلاح في v2 |
|---|---|---|
| 1 | `IptablesController` يحوّل المنفذ **443 → 8443** بينما لا يوجد أي سيرفر يستمع على 8443. كل فحوصات Captive Portal عبر HTTPS (Android/Apple/Windows) تفشل ولا تُفتح صفحة الدخول. | أضيف **خادم HTTPS حقيقي على 8443** داخل `MikrotikHttpServer` باستخدام شهادة `debug.keystore` المضمّنة كأصل (`assets/mt_tls_keystore.jks`)، مع تراجع آمن إلى منفذ HTTP إذا تعذّر TLS. |
| 2 | قواعد `REDIRECT` في `PREROUTING` غير مقيدة بواجهة الـ Hotspot (`-i`)، فتختطف أيضاً حركة واي فاي/الخلية الخاصة بالهاتف وتسبب انقطاعاً/توجيهاً دائرياً. | تقييد كل قواعد REDIRECT بـ `-i <hotspotInterface>` المكتشف تلقائياً. |
| 3 | كشف البوابة يعتمد على 4 بادئات IP فقط ويعيد `192.168.43.1` افتراضياً؛ على أجهزة كثيرة يختار IP واجهة STA بدل AP، فتُرسل إعادة التوجيه إلى عنوان لا يمكن للعملاء الوصول إليه. | `TetheringController.detectGatewayInfo()` يكتشف **(IP البوابة + اسم واجهة AP الحقيقي)** مع تفضيل `ap*/softap*/swlan*/rndis*/tether*` ثم عناوين `*.1`، ويُحدَّث `PortalConfig` بهما تلقائياً. |
| 4 | السيرفر لا يبدأ إلا بعد الضغط على زر التشغيل، فإن `/login` و`/admin` غير متاحين عند فتح التطبيق. | `MikroTikPortalApp.onCreate()` يشغّل HTTP/HTTPS فور فتح التطبيق； و`CaptivePortalService` يدير القواعد عند التفعيل. |
| 5 | `sendRedirect` يرسل `Location: /login` نسبياً؛ عند طلب `connectivitycheck.gstatic.com/generate_204` يُحلّ الاسم إلى نطاق خارجي بدل بوابة Hotspot. | كل إعادة توجيه تصبح **مطلقة**: `http://<gatewayIp>:<serverPort>/login`. |
| 6 | فحوصات Captive Probe تُجاب بـ `200 Success` حتى لـ `/generate_204` الذي يتوقع `204` على Android، ومسارات Apple/Windows غير مميزة. | `sendCaptiveSuccess()`: `204` لـ `generate_204/gen_204`، HTML يحوي `Success` لـ `hotspot-detect.html`، `200 Success` لبقية الفحوصات. |
| 7 | `parseRequest` يخلط `BufferedReader.readLine()` مع `reader.read(char[])` لقراءة الجسم → تلف النص العربي في النماذج وتعليق محتمل عند غياب `Content-Length`. | محلّل **بايت-دقيق** للرأس والجسم مع دعم `Content-Length` و`Transfer-Encoding: chunked`، و`soTimeout` وحد أقصى لحجم الطلب. |
| 8 | تغيير `serverPort` أو `gatewayIp` من الإعدادات لا يُحدّث السيرفر ولا قواعد iptables (تبقى الصفحة على المنفذ القديم). | `CaptivePortalService` يراقب `configFlow` ويعيد تشغيل السيرفر وإعادة بناء القواعد فوراً؛ ومنع تعيين المنفذ 8443 المحجوز لـ HTTPS. |
| 9 | حقن HTML/JS غير مُهربّ في قوالب_login/الإدارة (اسم الشركة، رسائل الخطأ، أكواد القسائم) قد يكسر الصفحة. | دوال `esc()` و`jsString()` في `PortalTemplateEngine` و`AdminTemplateEngine` + ترويسات `Cache-Control: no-store`. |
| 10 | `AndroidManifest` يفتح `HotspotStateReceiver` للعالم (`exported=true`) وينقصه أذونات `NEARBY_WIFI_DEVICES` / `ACCESS_FINE_LOCATION` / `CHANGE_NETWORK_STATE` المطلوبة للـ Hotspot في Android 13+. | الأذونات الناقصة أُضيفت، الطلب عند التشغيل، وجعل المستقبل `exported=false` مع تسجيل ديناميكي آمن. |

---

## 3) لماذا تعذّر التحكم بالعملاء والمتصلين؟ (الأسباب والإصلاح)

| # | السبب الجذري | الإصلاح في v2 |
|---|---|---|
| 1 | `sessionMap` يمتلئ **فقط** عند تسجيل الدخول؛ العملاء غير المسجّلين لا يظهرون أبداً في شاشة Clients ولا في `/admin/clients`. | حلقة اكتشاف عبر `/proc/net/arp` (+ زر تحديث في التطبيق) تضيف كل جهاز في شبكة الـ Hotspot كجلسة `UNAUTHORIZED` وتمنح الإدارة **Disconnect / Block / Authorize / Unblock / Extend**. |
| 2 | `revokeAccess` يضيف قواعد `DROP` تراكمية؛ `grantAccess` يحذف **قاعدة واحدة فقط** (`-D`)، فتبقى DROP قديمة تمنع العميل من إعادة الاتصال حتى بعد إلغاء الحظر/الانتهاء. | إعادة بناء حتمية لسلاسل `MT_CAPTIVE_NAT` و`MT_CAPTIVE_FWD` عبر `syncClientRules()` من الحالة الرسمية (مصرّح به + محظور)، مع حلقات حذف لكل التكرارات وترتيب يضمن `DROP` قبل `RELATED,ESTABLISHED`. |
| 3 | زر «Disconnect» كان **يلغي القسيمة نهائياً** (`revokeVoucher`) بدل فصل الجهاز مؤقتاً. | أُضيف `pauseVoucher()`؛ الفصل يضع القسيمة في حالة `PAUSED` ويمكن للعميل إعادة تسجيل الدخول بالوقت/الحجم المتبقي. |
| 4 | `handleApiLogout` يستدعي `handleLogout` الذي يكتب استجابة HTTP 302 ثم يكتب استجابة JSON ثانية على نفس المقبس → استجابة تالفة. | توحيد مسار الفصل في `disconnectClient(ip)` واستجابة واحدة لكل مسار. |
| 5 | `TrafficControlManager.removeBandwidthLimit` يحذف **كل** فلاتر `prio 1` (يُعطّل تحديد السرعة لكل العملاء الآخرين)، و`allocatedClasses` تُفقد عند إعادة تشغيل العملية. | `classId` ثابت مشتق من آخر أوكتت IP، وحذف الفلتر الخاص بالعميل فقط، ومحاولة تشكيل الرفع عبر `ifb0`. |
| 6 | لا توجد قائمة حظر دائمة للعملاء، ولا إمكانية منح وصول يدوي من لوحة الإدارة. | `ConfigRepository.blockedClientsFlow` محفوظ في DataStore + مسارات `/admin/clients/block` و`/unblock` و`/authorize`، وصفحة حظر واضحة للعميل (403). |
| 7 | حساب الزمن في المراقبة يفترض أن الفاصل ثابت `sessionCheckIntervalSeconds` حتى لو تأخرت الحلقة. | قياس الزمن الفعلي `System.currentTimeMillis()` بين الدورات. |
| 8 | `gradle-wrapper.jar` غير موجود في الأرشيف الأصلي → `./gradlew` يفشل فوراً. | أُضيف `gradle-wrapper.jar` (Gradle 8.11.1) واستُبدلت مكتبة الأيقونات الضخمة `material-icons-extended` بمجموعة أيقونات محلية خفيفة (`AppIcons.kt`) لتسريع البناء وتقليل حجم APK. |

---

## 4) النسخة المبنية والتحقق
- تم **بناء APK بنجاح** (`BUILD SUCCESSFUL`, 35 مهمة) وتوقيعه بمفتاح التصحيح الموجود في المستودع؛ الحجم ~14 MB.
- المسار: `FIXED-APK-V2/releases/MikroTik-HotSpot-FIXED-v2-debug.apk`
- يتطلب **الانتحار الجذري (Root / su)** لتفعيل قواعد `iptables` و`tc` وحظر العملاء؛ بدون Root تعمل صفحة الدخول ولوحة الإدارة لكن لا يُفرض حظر/تقييد على مستوى kernel (تظهر رسالة تحذير واضحة في لوحة التحكم).
- بيانات الدخول الافتراضية للوحة الإدارة: `admin` / `admin123` (يمكن تغييرها من Settings أو `/admin/settings`).

### روابط الوصول بعد تشغيل التطبيق
- صفحة تسجيل دخول العملاء: `http://<gatewayIp>:8080/login`
- لوحة الإدارة: `http://<gatewayIp>:8080/admin`
- معاينة محلية داخل التطبيق: تبويب **Portal**

### البناء من المصدر
```bash
cd FIXED-APK-V2
export ANDROID_HOME=/path/to/android-sdk   # أو افتح المشروع في Android Studio
./gradlew assembleDebug
```
أُضيف أيضاً `.github/workflows/build-apk.yml` لبناء APK تلقائياً على GitHub Actions ورفعه كـ Artifact.
