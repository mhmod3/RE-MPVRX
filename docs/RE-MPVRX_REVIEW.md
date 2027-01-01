# مراجعة مشروع RE-MPVRX بعد جولة تنظيف البقايا

> لقطة مراجعة بتاريخ 2027-01-01، رأس `master` = `6440f19` (دمج PR #23)، وفرع التنظيف `arena/df656741-re-mpvrx`.
> هذه الوثيقة **ليست** سجلاً للإزالات؛ السجل الرسمي هو [`RE-MPVRX_REMOVALS.md`](RE-MPVRX_REMOVALS.md).
> بدّلت هذه النسخة لقطة 2027-01-01 عند `2e82773` (PR #20)، وقد تنبّأت تلك اللقطة بهذا التنظيف حرفياً:
> «PR تنظيف واحد صغير … لأن إزالة Jellyfin/Navidrome ستضيف طبقة ثانية من البقايا فوق الأولى».
> المراجع بالأرقام تحقّقت آلياً على الشجرة الحالية.

---

## 1) حالة المشروع

| البند | القيمة |
|---|---|
| الهوية | شوكة تخفيض من mpvRx: `applicationId = app.gyrolet.mpvrx.re`، حزمة الكود `app.gyrolet.mpvrx`، الاسم `RE-MPVRX`، `rootProject.name = "RE-MPVRX"` (من هذا PR)، مفتاح توقيع `forkRelease` عام. |
| الحجم الحالي | 681 ملف Kotlin ≈ **241,106 سطراً** (651 في `app/src/main/java`)، بعد أن كانت اللقطة السابقة 764 ملفاً ≈ 286,664 سطراً عند PR #20. |
| حجم هذا PR | 80 ملفاً تغيّر: **+353 / −7,764** سطر، منها **51 ملفاً محذوفاً** (28 ملف Kotlin — 21 منها حزمة المؤثرات الصوتية — و15 shader GLSL، و3 أيقونات، و4 ملفات جذر). |
| أضخم الملفات | `PlayerActivity.kt` 9,916 · `PlayerViewModel.kt` 6,559 · `PlaybackSession.kt` 5,300 · `MediaPlaybackService.kt` 3,288 · `Seekbar.kt` 2,787 — ما زالت الجراحات تُنفَّذ داخل ملفات عملاقة، وهذا يفسّر سلسلة أخطاء الأقواس (PR #3 و#17 و#23). |
| النكهات | `standard` / `playstore` / `noVulkan` / `fongmi` + مجموعات مصدر `sideload` و`playstore` و`ytdlp`. |
| CI | وظيفة واحدة `build.yml`: `testStandardDebugUnitTest` ثم `assembleStandardRelease -PtargetAbi=arm64-v8a` + تحقّق التوقيع + فحص إعداد R8 + رفع الـAPK والـmapping. **لا lint ولا ktlint ولا androidTest.** |
| قاعدة البيانات | Room `version = 37`، سلسلة ترحيلات مكتملة حتى `Migration(36, 37)` الذي يُسقط `jellyfin_servers` و`navidrome_servers`. `app/schemas` فيه 14 مخططاً آخرها `36.json`. |
| الإعدادات | 519 مفتاحاً مستخدماً الآن مقابل 686 عند أساس الشوكة؛ **175** مدخلاً في `RETIRED_PREFERENCE_KEYS`. |
| النصوص | 2,475 مدخلاً في `strings.xml` بعد حذف 292 عنصراً بلا مرجع (وأُعيد `entry_torrent_label` بعد أن كشف CI أنه مستعمل في مانيفست `sideload`). |
| حالة CI | هذا الفرع أخضر: تشغيل `53203133656` — `Run unit tests` ok، `Build release APK` ok، `Verify APK output` ok، فحوص R8 وتثبيت اللامبدا ok. الأثر `app-standard-arm64-v8a-release-…` (id 18427855427) و`mapping-…` (id 18427885327). حجم الـAPK 62,742,603 بايت مقابل 62,871,146 قبل التنظيف = **−128,543 بايت (−0.2%)**. تحذير لايزال ظاهراً: `Node.js 20 is deprecated … gradle/actions/setup-gradle@v4`. |
| تنزيل الـAPK | محظور من هذه البيئة؛ لا يمكن تشغيل التطبيق هنا، لذلك أي ادّعاء «الشكل سليم» يحتاج اختباراً على جهاز. |

**الملاحظة البنائية الأولى لم تتغيّر:** بوابة الجودة الوحيدة هي «هل يترجم؟». بوابة الصياغة المستخدمة في هذه الجولات لا ترى الأسماء غير المعرَّفة ولا أخطاء الموارد، والدليل أن PR #23 مرَّ بثلاثة أخطاء لم يكشفها إلا CI.

---

## 2) الـ PRs المدموجة بعد PR #20

الحكم: ✅ سليم · 🟡 سليم مع بقايا · ⚠️ مشكلة تستوجب عملًا

| PR | التاريخ | المحتوى | الحكم |
|---|---|---|---|
| #21 | 2027-01-01 | استرجاع مسار التحميل المعطّل بـ `return` زائد في `startMediaLoad` | ✅ |
| #22 | 2027-01-01 | حذف Jellyfin/Seerr/Navidrome وتبويب الموسيقى + `Migration(36, 37)` | 🟡 — ترك `SharedServerDialogs.kt` (659 سطراً) ونصوص الخوادم؛ نُظّف في PR #24 |
| #23 | 2027-01-01 | حذف الزجاج السائل والصور الخلفية وحركة الخلفية والريموت والمزامنة وقاعة المشاهير | 🟡 — ثلاثة أخطاء كشفها CI وصُحّحت داخل نفس الفرع؛ ترك بقايا `Liquid*`/`ui/player/visualizer`؛ نُظّف في PR #24 |

الـ PRs من #1 إلى #20 مقيّمة في سجل الإزالات؛ أهم ما تركه تراكمها وكان موضوع هذه الجولة: طبقة رسم المؤثرات الصوتية، صفوف إعدادات لا تقرأها شاشات، ومفاتيح ترحيل من AI/Ambient/Anime4K/Lua/Cast/الموسيقى.

---

## 3) ما كشفه المسح الآلي

### 3.1 ✅ نُظّف في PR #24

| الصنف | المقدار | أمثلة |
|---|---|---|
| ملفات كوتلين بلا مستهلك | 28 ملفاً (21 منها حزمة المؤثرات) | `SharedServerDialogs.kt`, `ServerUrlUtils.kt`, `ToggleDebouncer.kt`, `AudioFormatArtworkBadge.kt`, `SmbRpcDecodeException.kt`, `LiquidButton.kt`, `VisualizerStyleSheet.kt`, 17 ملف مؤثرات |
| تصريحات مفردة ميتة | 10 | `AudiobookSortDialog`, `InteractiveHighlight`, `portraitGlassShadowRoom`, `playerSheetWallpaper`, `drawAppWallpaper`, `YtdlpOptionsBuilder`, `RawYtdlpOption`, `WhitelistedFolderItem`, `hasV2OnlyMagnet`, `rememberSettingsSearchHighlight` |
| موارد `values` بلا مرجع | 292 | نصوص AI/Ambient/الكتب الصوتية/الخوادم/الموسيقى |
| ملفات صور | 3 | `ic_audiobookshelf.xml`, `ic_audiobookshelf_header.xml`, `mipmap-anydpi-v26/ic_launcher_black_solid.xml` |
| أصول | `assets/shaders/visualizer/` (15 ملف GLSL) | المعالجات المحذوفة |
| تغطية صوتية لشريط التقدم | 4 ملفات + 4 وسائط في `Seekbar.kt` | `waveFeatures`/`wavePalette` لم يمرّهما أي شاشة منذ PR #19، فكان `waveSeekbarActive` دائماً false — والشريط المموّج الإجرائي (`useWavySeekbar`) لم يُمس |
| واجهة ميتة | صفّان في الإعدادات + ورقة في المشغّل + مدخلا بحث | «نمط المؤثر الصوتي» و«إظهار المؤثر» كانا يكتبان في مفتاح لا يقرأه أحد، والبحث في الإعدادات كان يدلّ على صفّ محذوف |
| ملفات جذر | 4 | `SUPPORT.md` (بطلب صريح), `vercel.json`, `skills-lock.json` + `.agents/skills/gh-axi/`, `.ignore` |
| مفاتيح أُحيلت للتقاعد | 115 | AI 37 · Ambient 45 · Anime4K 7 · Lua/أزرار 3 · Cast 1 · موسيقى/كلمات/فنون 20 · كتب صوتية 1 · راية ترحيل 1 · مؤثر صوتي 2 |

### 3.2 🟠 بقايا معروفة تُركت عمداً (وموثّقة في سجل الإزالات)

| البقية | السبب | الثمن |
|---|---|---|
| `MpvPcmCapture` + `AudioCaptureSource` | `PermissionDeniedState` يسأل `isBuildSupported` قبل طلب إذن الميكروفون | لا شيء (حيّة) |
| `MpvSurfaceHost.videoBackdrop` وتبعية `com.kyant.backdrop` | تسجيل طبقة الفيديو يُبنى ويُفرَّغ لكن لا قارئ له؛ فصله يعني إعادة تمديد اختيار المُصيّر في ملف العرض | ~20 سطراً + تبعية |
| `PlayerSheetSlot.WALLPAPER` داخل تشوّه الورقة | `drawPlayerSheet` يرسمه؛ حُذف فقط نقطتا الدخول الميتتان | ~40 سطراً بلا مُنتِج |
| `Theme.mpvrx.Splash.*` (60 نمطاً) | `LauncherIconManager` يختارها عبر `R.style.Theme_mpvrx_Splash_*` — البحث النصي عن الأسماء المنقّطة يُظهرها زوراً كميتة | لا شيء (حيّة) |
| `object YtdlpSettingsScreen` و`data class CustomThemeEditorScreen` | مفاتيح تنقّل تحمي كومة تنقّل محفوظة من إصدار قديم | 34 سطراً |
| `scripts/preview-media-badges.mjs` | أداة QA يدوية لأصول `media_format_logos`، لا كود ميت | لا شيء |

### 3.3 🔴 التوثيق والهوية

- **README.md لم تُمس** (بطلب صريح). لذلك: الـ hero ما زال يرفع علامة mpvRx، وأزرار Obtainium/Play تحيل إلى `Riteshp2001/mpvRx` و`com.gyrolet.mpvrx`، وجداول كاملة لما حُذف (Cast، Ambient، Anime4K، Syncplay، Lyrics، الكتب الصوتية، الخوادم، تبويب الموسيقى)، ولقطتا `jellyfin.jpg` و`music-player.jpg`، وأيقونات `.github/readme/icons/{ai,ambient,cast,cinema,music,music-server,upscaling}-*`.
- نتيجة جانبية متوقّعة: **رابطان مكسوران** إلى `SUPPORT.md` المحذوف (سطرا 399 و515). مُوثّقان في `CHANGELOG.md` وفي سجل الإزالات بدل تعديل README.
- حُدّث بدل ذلك: `CITATION.cff` (هوية الفرع + مرجع لأعلى)، `CITATION.md`، `CODE_OF_CONDUCT.md` (رابط SUPPORT المستبدل)، `fastlane/metadata/*`، `CHANGELOG.md` (صفوف #22/#23 + قسم «Dead-code sweep»)، `settings.gradle.kts`.
- **أي حذف مستقبلي لأصول `.github/readme` أو لقطات `fastlane` يستلزم إذناً بلمس README**، وإلا كُسرت صور الصفحة.

### 3.4 🟠 الأمان والتوزيع (لم يتغيّر عن اللقطة السابقة)

- مفتاح التوقيع `app/re-mpvrx-release.p12` **مُدمج في المستودع** مع كلمة السر صريحة في `app/build.gradle.kts:111,113` (`re-mpvrx-fork-2026`). القصد أن تكون نسخ CI قابلة للتثبيت والتحديث فوق بعض، والثمن أن أي شخص يستطيع نشر نسخة تحمل هذا التوقيع. إن كان التحديث فوق الإصدارات القديمة مهماً، فالحل المعتاد: تخزين المفتاح في Actions secrets بدل المستودع.
- تحقّق التوقيع (v2/v3) و«فحص إعداد R8» و«تثبيت أصناف اللامبدا» تعمل في كل بناء، وهي البديل العملي عن الاختبارات في هذا الجانب.

### 3.5 🟡 منهجية أثبتت فشلها (ونجحت بعدها)

- **فشل ثانٍ كشفه CI (`compileStandardDebugKotlin`)**: ثلاثة رموز حُسبت ميتة لأنها تُستعمل في مجموعة مصدر أخرى — `YtdlpOptionsBuilder` و`RawYtdlpOption` و`hasV2OnlyMagnet` (كلها في `app/src/sideload/java`) — ورابع (`SmbRpcDecodeException.kt`) لأنه هدف إعادة توجيه بايتكود في `app/build.gradle.kts` (`ClassRemapper` يستبدل `java/rmi/UnmarshalException` به). أُعيدت الأربعة، وcorpus الفحص صار `app/src/**` + المانيفستات + سكربتات البناء + قواعد R8.
- **فشل حقيقي في أول تشغيل لتنظيف الموارد** (`53200714743`، `processStandardDebugResources`): حُذف `entry_torrent_label` لأنه غير مذكور في `app/src/main/AndroidManifest.xml`، وهو مستعمل في `app/src/sideload/AndroidManifest.xml`. أي فحص للموارد يجب أن يشمل مانيفستات كل مجموعات المصدر وملفات `sideload`/`playstore`/`ytdlp`/`test`.

- البحث النصي عن «اسم غير مستخدم» **يُبالغ في الإيجابيات الوهمية**: أسماء مشغّلات (`plusAssign`)، استيرادات باسم العائل، وأنماط بنقاط (`Theme.mpvrx.Splash.*` مقابل `R.style.Theme_mpvrx_Splash_*`). الفحص الموثوق: مقارنة استيرادات كل ملف معدَّل بالنسخة القديمة، ومطالبة الاسم المُحال إلى `.`/`_`، ثم تحقق يدوي لكل نتيجة.
- حذف كتلة بمطابقة `{` الأولى يفشل داخل قيم افتراضية تُوصف بدوال (`val position: (Size, Offset) -> Offset = { _, o -> o }`)؛ القاعدة الآمنة هنا: إغلاق عند أول `}` في العمود صفر (الملفات بمنسّق موحّد).

---

## 4) قبل الدمج/التوزيع: قائمة فحص على الجهاز

CI يثبت الترجمة والتوقيع فقط. المطلوب تشغيل نسخة `standard/arm64-v8a` والتأكد من:

1. **شاشة الصوت في الإعدادات**: لم يعد فيها «Visualizer style»، و«Audio orientation» ما زال في مكانه وبلا فراغ غريب فوقه.
2. **البحث في الإعدادات**: لا نتائج لـ visualizer/blob/galaxy، والبحث عن «audio orientation» يصل للسطر الصحيح.
3. **ورقة «More» في المشغّل**: لا مدخل لنمط المؤثر الصوتي، وبقية الأوراق (Scopes، Post-processing، Motion interpolation، Audio properties) تعمل.
4. **شريط التقدم**: أنماط الشريط (Rex/Wavy/…) تُرسم كما كانت، لا انهيار ارتفاع ولا اهتزاز عند السحب.
5. **قائمة التشغيل**: نص قائمة الصوت الفارغة الجديد يظهر مقبولاً.
6. **أيقونات المشغّل**: شاشة أيقونات المشغّل تختار أنماط splash/الخلفيات بلا تعطّل (هي المستهلك الوحيد لأنماط `Theme.mpvrx.Splash.*`).
7. **نسخة إعدادات قديمة** (من إصدار قبل الشوكة): الاستيراد لا ينهار، والمفاتيح المحالة للتقاعد لا تظهر مجدولة.
8. **قواعد البيانات**: ترقية من 36 إلى 37 بلا IntegrityError، والتشغيل من قائمة «المستمع مؤخراً» سليم.
