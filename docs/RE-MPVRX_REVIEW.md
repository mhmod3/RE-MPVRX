# مراجعة مشروع RE-MPVRX ومراجعة الـ PRs العشرين

> لقطة مراجعة (review snapshot) بتاريخ 2027-01-01، رأس `master` = `2e82773` (دمج PR #20).
> هذه الوثيقة **ليست** سجلاً للإزالات؛ السجل الرسمي هو [`RE-MPVRX_REMOVALS.md`](RE-MPVRX_REMOVALS.md).
> المراجع بالأرقام (سطر:ملف) تم التحقق منها آليًا على الشجرة الحالية.

---

## 1) حالة المشروع

| البند | القيمة |
|---|---|
| الهوية | تخفض/إزالة (reduction fork) من mpvRx: `applicationId = app.gyrolet.mpvrx.re`، حزمة الكود `app.gyrolet.mpvrx`، الاسم `RE-MPVRX`، مفتاح توقيع `forkRelease` عام. |
| الحجم الحالي | 764 ملف Kotlin ≈ **286,664 سطر** (بعد إزالة ~90 ألف سطر تراكميًا عبر 20 PR). |
| أضخم الملفات | `PlayerActivity.kt` 10,023 · `PlayerViewModel.kt` 6,612 · `PlaybackSession.kt` 5,309 · `MediaPlaybackService.kt` 3,288 — أي أن الجراحات نُفّذت داخل ملفات عملاقة، وهذا يفسّر سلسلة أخطاء الأقواس (PR #3 و#17). |
| النكهات | `standard` / `noVulkan` / `fongmi` / `playstore` + مجموعات مصدر `sideload` و`playstore` و`ytdlp`. |
| CI | وظيفة واحدة: `assembleStandardRelease -PtargetAbi=arm64-v8a` + تحقّق التوقيع + رفع الـAPK والـmapping. **لا اختبارات، لا lint، لا ktlint.** |
| قاعدة البيانات | Room `version = 36`، 15 كيانًا، مطابقة تمامًا لـ `36.json`، سلسلة ترحيلات `1→36` مكتملة. |
| حجم APK (قبل #20) | 59,402,820 بايت ≈ 56.6 MiB (تشغيل 53135533970). |
| حجم APK (بعد #20) | **64,154,780 بايت** ≈ 61.2 MiB (تشغيل 53154487087) — فرق **+4.75 MB (+8.0%)**. |
| حالة CI الحالية | تشغيل `master` بعد PR #20 **نجح** (APK موقّع + mapping مرفوع). ملاحظة `R8 config probe`: `rules-file read: YES (marker-rules=4 dontoptimize=1 …); MPVLib keep: identity; Latch keep: identity`. لكن نجاح البناء **لا يثبت** زوال `VerifyError` — ذلك يحتاج تشغيلًا على الجهاز المتأثر (Infinix X6525)، وهو ما يطلبه وصف PR #20 نفسه ولم يُسجَّل نتيجته بعد. |
| تحذير CI جديد | `Node.js 20 is deprecated … gradle/actions/setup-gradle@v4` — ترقية الإضافة مطلوبة. |

**الملاحظة البنائية الأولى:** بوابة الجودة الوحيدة هي "هل يترجم؟". مع هذا الحجم من الحذف، التصنيف الذي تليه (نفسية الاختبارات والموارد والتوثيق) غير مغطى إطلاقًا.

---

## 2) الـ PRs العشرين

الحكم: ✅ سليم · 🟡 سليم مع بقايا · ⚠️ مشكلة تستوجب عملًا

| # | الحالة | العنوان | الحكم |
|---|---|---|---|
| 1 | مدمج | هوية مستقلة + تعطيل فحص التحديثات | 🟡 أيقونة `IconBlackSolid` صارت هي الأيقونة الافتراضية (خيار مكرّر/مضلل في منتقي الأيقونات). |
| 2 | مدمج | إزالة Cast واللغات وضغّط الفيديو + arm64 في CI | 🟡 لغات `app/src/playstore/res/values-*` (10 مجلدات) لم تُحذف. |
| 3 | مدمج | إصلاح قوس `MediaInfoActivity` + إظهار أخطاء البناء | ✅ تشخيص دقيق، والإصلاح صغير وجذري (annotations بدل السجلات). |
| 4 | مدمج | إزالة Anime4K | ✅ متسق: `protectedNames` صار فاضيًا، والاختبارات حُدّثت. |
| 5 | مدمج | إزالة Ambient | ✅ نقل `ambientBoxBlur` إلى `ArtworkBlur.kt` بدل حذفه كان القرار الصحيح. |
| 6 | مدمج | توقيع الـAPK (مفتاح commit) | ⚠️ يحل المشكلة لكنه يفتح ملف توقيع عام في المستودع (تفصيل في §3.6). |
| 7 | مدمج | تحسين تقرير فشل التوقيع في CI | ✅ أصلح هشّة `set -e`/`pipefail` في #6. |
| 8 | مدمج | إزالة TinyASR | 🟡 إذن `RECORD_AUDIO` ما زال معلنًا مع أن الكود يقول إنه غير مطلوب. |
| 9 | مدمج | إزالة Lua والأزرار المخصصة | ✅ أنظف إزالة في السلسلة (`load-scripts=no`، حذف الجسور، حذف دليل الميزات). |
| 10 | مدمج | إزالة تحرير سكربتات Sora | ✅ الإبقاء على Sora لمحرر الإعدادات كان قرارًا مدروسًا. |
| 11 | مدمج | إزالة Syncplay | ✅ تتبّع نظيف: لم تُمس أسماء `syncPlaybackPosition`/`SyncPlaylist` بالخطأ. |
| 12 | مدمج | استعادة تنقّل الإطارات وتكبير الفيديو | ✅ تهجينة تحترم تخطيط المستخدم المخزّن (تُلحق فقط ما ناقص). |
| 13 | مدمج | استعادة تحميل الترجمة من المجلد نفسه + إيقاف إعادة التخطيط الزائدة | ✅ أفضل PR وظيفيًا؛ التعليل التقني صحيح. |
| 14 | مدمج | إزالة 29 ثيم من 32 | ✅ السقوط الآمن للثيم المخزّن مُثبت فعليًا (`getEnum` بالاسم + `try/catch`). |
| 15 | مدمج | إزالة التكامل مع الذكاء الاصطناعي | 🟡 11 نص `ai_*` و`ModelSearchDialog` المتروك: بقيت نصوص `ai_model_*` غير مستخدمة. |
| 16 | **مغلق** | إزالة Audiobookshelf (النسخة الأولى) | ⚠️ كسر البناء (أقواس زائدة) — أُغلق بديلًا بـ #17، والتوثيق قال الحقيقة. |
| 17 | مدمج | إزالة Audiobookshelf (نسخة سليمة) | 🟡 بنى سليمة، لكن بقايا: 56 نص `audiobook*` + رسومتا `ic_audiobookshelf*` + 3 نتائج بحث ميتة في الإعدادات. |
| 18 | مدمج | `MIGRATION_35_36` + تدقيق السجل | ✅ التحقق الصحيح: الترتيب سليم للمفاتيح الأجنبية، إعادة بناء `playback_bookmarks` تحفظ الصفوف، و`36.json` مطابق لقائمة الكيانات. |
| 19 | مدمج | إزالة واجهة مشغّل الموسيقى وكل كلمات الأغاني | ⚠️ **ترك ملف اختبار يتيمًا** (§3.1) + ~179 نصًا ميتًا. |
| 20 | مدمج | إصلاح `VerifyError` عند الإقلاع | ⚠️ العنوان/الوصف لا يطابقان ما دُمِّج فعلًا (§3.2) — الحل النهائي `-dontoptimize` عام كلّف +4.75 MB، وحذف `website/` مع ترك `vercel.json` مكسورًا (§3.5). البناء أخضر، لكن زوال الانهيار لم يُسجَّل على الجهاز. |

**ملاحظة على عملية المراجعة نفسها:** 20 PR، مؤلف واحد، دمج ذاتي بلا مراجعة ثانية، وبوابات التحقق لا تعمل على `pull_request` عند الفتح (`types: [synchronize]`)، و`cancel-in-progress: true` على `master` يلغي بناء أي رأس وسطي عند دمج PRين متتاليين. العمود الفقري للتحقق، عمليًا، هو "بناء الرأس الأخير فقط".

---

## 3) الملاحظات المفصّلة (مرتّبة بالخطورة)

### 3.1 🔴 مجموعة الاختبارات لا تُترجَم: بقايا PR #19

`app/src/test/java/app/gyrolet/mpvrx/ui/player/controls/components/LyricsViewportFocusTest.kt`
يستدعي `lyricsViewportFocusIndex(...)`، والملف الذي كان يعرّفه (`LyricsViewportFocus.kt`) **محذوف في PR #19 نفسه** (مذكور في قائمة الحذف). التحقق: الص symbol غير موجود في كل `app/src` (main + flavor source sets).

النتيجة: `./gradlew test` أو `check` يفشل منذ #19، ولا أحد يرى ذلك لأن CI يبني `assembleStandardRelease` فقط.
هذا ينقض جملة "Static checks remain in force" في سجل الإزالات (الاختبارات لم تُفحص).

**الحل:** احذف الملف (أو أعد `lyricsViewportFocusIndex` إلى وحدة قابلة للاختبار) **وأضف خطوة `./gradlew testStandardReleaseUnitTest ktlintCheck` إلى CI** — وإلا سیتکرر الصنف نفسه مع كل إزالة قادمة (Jellyfin/Navidrome على الأبواب).

### 3.2 🔴 PR #20: الوصف لا يطابق ما دُمِّج، والحل النهائي هو `-dontoptimize` عام

`app/proguard-rules.pro:82` يحتوي `-dontoptimize` (تعليقها يسمّيها "TEMPORARY kill-switch")، بينما:

- **وصف PR #20** يقول: «…no global `-dontoptimize`, per the existing Android-vitals constraint».
- **سجل الإزالات** يحتوي التناقضين في فقرة واحدة: «…global `-dontoptimize` stays off» ثم «the final fix is the AGP-9-sanctioned escape hatch: `-dontoptimize`».
- **CI نفسه** يعرف الحقيقة: تعليق خطوة الـ canary يقول «while `-dontoptimize` is active … renames cannot mean merges».

التبعات، بقدرٍ مقيس:
1. **تراجع أداء غير مُرحَّل** على جهاز الاستهداف (Unisoc T606/T616، Android 13) — وهو نفس السبب الذي ذكره الملف لرفض `-dontoptimize` سابقًا (0% Android vitals).
2. **تكلفة حجم**: قفز الـAPK من 59.40 MB إلى 64.15 MB (**+4.75 MB، +8.0%**) بين بناء #19 وبناء #20.
3. الـ keep rules الخمس المضافة (`** extends Lambda`, `** implements Function*`, `androidx.compose.runtime.internal.**`, وقواعد الأسماء) أصبحت **غير قابلة للقياس**: لا يمكن إثبات أنها تعمل طالما المُحسِّن مطفأ — والـ canary الذي أُضيف في نفس PR يطبع عدّادًا لا يمكن أن يُظهر شيئًا في هذه الحالة.
4. نجاح البناء **لا يعني زوال الانهيار**: الـ `VerifyError` ظهر عند التحميل على الجهاز، والدليل الوحيد المطلوب هو تشغيل الـAPK الجديد عليه (PR #20 طلب ذلك في "Verification" لكن لا نتيجة مسجّلة في السجل حتى الآن).

نقاط إضافية:
1. AGP مستخدم لإصدار release هو `9.6.0-alpha08` (نسخة تجريبية) — وهو السبب الجذري المشخَّص («the keep plumbing under this AGP is not behaving as documented»). حلّ هذه المشكلة أعلى قيمة من إطفاء المحسّن.
2. خطوة "Verify lambda keep rules took effect" في `build.yml` **ليس فيها** حارس `[ -n "$m" ]` الموجود في الخطوتين المجاورتين؛ عند غياب `mapping.txt` ينفّذ `awk '...' ""` على stdin وتتعلّق الخطوة حتى مهلة 60 دقيقة بدل أن تفشل بوضوح.

**الحل المقترح:** (أ) فتح issue واحد يتتبّع "إرجاع المُحسِّن" مع شرط نجاح مقاس (مثل: بناء `-optimize` يعمل على الجهاز المتأثر دون `VerifyError`)؛ (ب) تصحيح وصف الـ PR/السجل ليقول الحقيقة كما هي؛ (ج) تجربة `-if/-keep class @kotlin.jvm.internal.Lambda …` أو `-keep,allowoptimization,allowobfuscation class * { … }` وتضييق النطاق قبل اللجوء إلى `-dontoptimize`؛ (د) إضافة الحارس لـ `$m`.

### 3.3 🟠 لا توجد أي بوابة وظيفية

- `build.yml`: `assembleStandardRelease` فقط؛ `pull_request` بـ `types: [synchronize]` (PR مفتوح حديثًا بلا أي فحص)؛ `cancel-in-progress: true` على `master`.
- `app/build.gradle.kts`: `lint { checkReleaseBuilds = false; abortOnError = false }`.
- ktlint مُطبَّق كإضافة لكن لا أحد يستدعيه.
- لا Instrumented tests، ولا `androidTest` source set أصلًا.

**الحل المقترح:** خطوة CI واحدة رخيصة ترفع السقف كثيرًا: `./gradlew testStandardReleaseUnitTest ktlintCheck assembleStandardRelease -PtargetAbi=arm64-v8a` على `pull_request: types: [opened, synchronize, reopened]`، مع فصل وظيفة "test" عن "build" حتى لا يُقتل الاثنان معًا بالتراجع.

### 3.4 🟠 جراحات تترك "كودًا ميتًا" بدل الحذف الكامل

سجل الإزالات يفتتح بـ: «Every removal is a full deletion… Nothing is hidden behind flags.» الشجرة الحالية contradict ذلك:

| النوع | الدليل |
|---|---|
| فروع معطّلة بـ `if (false)` | `MediaPlaybackService.kt:1864`, `:1879` · `PlayerActivity.kt:6945` · `PlayerViewModel.kt:5940`, `:5991` |
| نتائج بحث ميتة في الإعدادات | `SearchablePreference.kt:2145-2151`, `:2436-2438` · `SettingsSearchNavigation.kt:266` (`pref_audiobookshelf_title`, `itemIndex = 7`) |
| نصوص بلا مرجع | **179 من 2,989**: `audiobook*` 56 · `music*` 17 · `ai_*` 11 · أزرار 5 · لغة 4 |
| رسومات بلا مرجع | `drawable/ic_audiobookshelf.xml`, `drawable/ic_audiobookshelf_header.xml` |
| شاشة غير قابلة للوصول | `ui/preferences/CustomThemeEditorScreen.kt` (لا شيء يدفعها على الـ back stack) |
| موارد نصية مضاعفة | `assets/mpv/stats.lua` يراقب `user-data/mpvrx/statistics-language` المحذوف (موثّق) |

معظمها موثّق كـ "known leftovers"، لكن لا أحد يستعمل ذلك لتوليد عمل. **الحل المقترح:** PR تنظيف واحد صغير (~600 سطر حذف + 5 أسطر إصلاح `if (false)`) قبل بدء إزالة Jellyfin/Navidrome، لأن تلك الإزالة ستضيف طبقة ثانية من البقايا فوق الأولى.

### 3.5 🟠 الهوية والتوثيق: README ما زال يسوّق لما حُذف

PR #20 حذف `website/` وحدّث `CITATION.md`/`SUPPORT.md`/`CODE_OF_CONDUCT.md`، وصرّح بترك `README.md` كما هو. النتيجة العملية:

- `README.md`: الـ hero نفسه يحمل علامة **mpvRx**، وأزرار Obtainium/Play تُحيل إلى `Riteshp2001/mpvRx` و`com.gyrolet.mpvrx`، وجداول كاملة لـ **Ambient Mode** (102، 147) و**Anime4K** (127، 135، 141) و**Google Cast** (192-200) و**Syncplay Rooms** (235) و**Lyrics** (254) و**Audiobook Text** (263)، ولقطة `fastlane/.../music-player.jpg` (سطر 58) لميزة محذوفة.
- `SUPPORT.md` (المحدَّث في #20 نفسه) يطلب من المستخدم «راجع سجل الإزالات قبل أن تبلّغ عن ميزة ناقصة» — بينما README، أول ما يقرؤه، يعدُه تلك الميزات. تناقض مباشر.
- `CITATION.cff` لم يُحدَّث: `title: "mpvRx"`، `repository-code: …/Riteshp2001/mpvRx`، وكلمات مفتاحية `Anime4K`, `Chromecast`, `Google Cast`. (GitHub يستخدمه لزر "Cite this repository".)
- `fastlane/metadata/android/en-US/*`: نص المتجر ما زال upstream، مع لقطة مشغّل الموسيقى.
- `vercel.json` في الجذر ما زال يأمر ببناء `website/` المحذوف: `installCommand: test -f website/package-lock.json || … exit 1` → أي ربط Vercel يفشل حتمًا. ملف ميت يجب حذفه.
- أصول يتيمة: `.github/readme/icons/{ai,ambient,cast,cinema,upscaling}-{dark,light}.svg`، و`scripts/preview-media-badges.mjs` (لا يشير إليه أي Markdown).
- `settings.gradle.kts`: `rootProject.name = "mpvRx"`، و`mpvlibAndroid` ما زال يُسحب من `Riteshp2001` (لا بأس به فنيًا، لكنه معلّق بهوية PR #1).

**الحل:** README بنسخة مختصرة (ماذا بقي فعلًا: مشغّل mpv، شبكات، Sora لمحرر الإعدادات، Jellyfin/Navidrome مؤقتًا) أو على الأقل يافطة أعلى الصفحة «RE-MPVRX fork: هذا المشروع حذف الميزات المدرجة أدناه — راجع سجل الإزالات»، وحذف `vercel.json` و`CITATION.cff`/`fastlane` القديم.

### 3.6 🟠 مفتاح توقيع عام + كلمة مرور مكشوفة + مسار تحديث معطّل

- `app/re-mpvrx-release.p12` مودّع في المستودع، واستثناء `.gitignore:95` مقصود، و`app/build.gradle.kts:107-115` يحمل `storePassword`/`keyPassword` بنصّها.
- `domain/update/` (5 ملفات، ~كامل منطق التحديث) باقٍ مع `ENABLE_UPDATE_FEATURE=false` في كل النكهات، و`UpdateManager.kt:456-458` يشير إلى مستودعات **upstream** (`Riteshp2001/mpvRx`, `mpvRx-updates`).
- `AndroidManifest.xml:30` يطلب `UPDATE_PACKAGES_WITHOUT_USER_ACTION` (تظليل النكهة `playstore` تحذفه).

الخطر ليس نظريًا: من يملك المستودع يستطيع إنتاج APK **موقّع بنفس مفتاح الـfork** يركّب فوق إصدارات CI عند أي إعادة تفعيل لمسار التحديث (أو عبر هندسة اجتماعية بسيطة: "حمّل آخر بناء"). أيضًا: CHANGELOG يقول "publishes signed CI builds" بينما لا يوجد أي workflow نشر (تم حذف `release.yml`) — البناء يُرفع كأثر (artifact) يتلاشى بعد 14 يومًا.

**الحل:** قبل أي "نشر": نقل المفتاح إلى repository secret + `keystore.properties` (المسار موجود أصلًا في `.gitignore`)، تدوير المفتاح الحالي، حذف `domain/update/` و`UPDATE_PACKAGES_WITHOUT_USER_ACTION` (كانا أصلًا في قائمة Pending)، وتصحيح جملة CHANGELOG إلى "CI artifacts, 14-day retention".

### 3.7 🟡 إذن `RECORD_AUDIO` وصلاحيات معلّقة

`AndroidManifest.xml:29` يطلب `RECORD_AUDIO`، والتعليق (سطر 33) يبرّره بـ "optional audio visualization" — بينما `ui/player/visualizer/MpvPcmCapture.kt:356` يقول نصًا: «visualizers in this build … **never need RECORD_AUDIO**». بقايا من إزالة TinyASR (#8)، ومهم لأنها إذن حساس يتعلق بسياسات المتجر وبتصريح المستخدم. `PermissionRecovery.kt:59,71` و`PermissionDeniedState.kt:207,619` ما زالا يطاردانه.

### 3.8 🟡 بقايا صغيرة أخرى

- **اللغات (#2):** `app/src/playstore/res/values-{ar,de,es,fr,hi,ja,pt-rBR,ru,uk,zh-rCN}/strings.xml` ما زالت موجودة (نصّان في كل واحد)، مع `generateLocaleConfig = true` في `build.gradle.kts:296` ينتج الآن قائمة أحادية اللغة.
- **الأيقونات (#1):** `activity-alias .IconBlackSolid` → `@mipmap/ic_launcher_re` (`AndroidManifest.xml:239-244`) و`LauncherIconManager.kt:86`، فصفّ "Black / Solid" في منتقي الأيقونات يعرض/يطبّق نفس أيقونة الافتراضي (خيار مكرّر وتسميته خاطئة).
- **اختبار الترجمة:** `AudioResumePolicy` و`SubtitleOps` مناطق لم تُغطَّ بأي اختبار رغم إصلاح #13 لسلوك حقيقي فيها — فرصة رخيصة لتثبيت الإصلاح.

---

## 4) ما يستحق الإشادة (بالتحقق)

1. **`MIGRATION_35_36` (#18)** — تحقق كامل: قائمة الكيانات (15) = طاولات `36.json` (15)؛ إسقاط بترتيب المفاتيح الأجنبية؛ إعادة بناء `playback_bookmarks` بعمود `bookTrackId` nullable وفهارس مطابقة؛ ولا حاجة لترحيل إضافي بعد #19/#20 (لم تلمس أي إزالة كيانات — تحقّقت من قائمة الملفات).
2. **أمان حذف enum (#14، #17، #19)** — `PreferenceStore.getEnum` (`preferences/preference/PreferenceStore.kt:75-90`) يسلسل بالاسم مع `try/catch`، فالقيم المخزّنة المحذوفة (`Songs`, `Audiobooks`, أسماء ثيمات) تسقط للافتراضي بدل الانهيار أو الانزلاق الترتيبي.
3. **PR #13** — تشخيص صحيح (`fd://`/`content://` كانا يُرجعان قبل الاكتشاف)، والحل محدد المخاطر (يبقى غير القابل للحل متخطيًا)، ومنع الكتابة المكررة يقرأ حالة mpv بدل cache محلي (صحيح عبر تبديل الملفات).
4. **PR #12** — التهجين يُلحق الأزرار الناقصة فقط، وحصريًا إذا كان التخطيط مخزّنًا، ويفحص كل صفوف الأفقي قبل الإلحاق.
5. **جودة الجراحة الإجمالية** — بعد كل هذا الحذف: كل `PlayerButton` له تسمية **وفرع رسم** في `PlayerControlsShared.kt`، وكل مدخلات enum `Sheets` (23) لها معالج، ولا `import` مكسورًا في أي ملف اختبار، ولا `R.string` معلّق (صفر مراجع مفقودة) — وهذا مستوى اتساق عالٍ لعملية بحذف ~90 ألف سطر.
6. **صدق التوثيق** — أقسام "Known leftovers" و"Build fixes recorded with this removal" تذكر أخطاء #16 و#17 بوضوح بدل إخفائها.

---

## 5) قائمة أعمال مقترحة (مرتّبة بالقيمة/الجهد)

| أولوية | مهمة | جهد |
|---|---|---|
| P0 | حذف/إصلاح `LyricsViewportFocusTest.kt` ثم إضافة `test` + `ktlintCheck` إلى CI و`types: [opened, synchronize]` | صغير |
| P0 | إغلاق حلقة `VerifyError`: issue يتتبّع إرجاع `-dontoptimize`، + حارس `[ -n "$m" ]` في خطوة الـ canary، + توحيد النص بين وصف PR #20 والسجل | صغير |
| P1 | PR تنظيف واحد: `if (false)`×5، نتائج البحث الميتة×4، ~179 نصًا، رسومتا `ic_audiobookshelf*`، `CustomThemeEditorScreen.kt` | صغير |
| P1 | README/CITATION.cff/fastlane/vercel.json + أيقونات README اليتيمة (حذف `vercel.json` فورًا) | متوسط |
| P2 | نقل مفتاح التوقيع إلى secrets وتدويره، وحذف `domain/update/` + إذن `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | متوسط |
| P2 | إسقاط `RECORD_AUDIO` بعد تأكيد أن `MpvPcmCapture.isSupported` لا يرجع `false` على أجهزة الاستهداف | صغير |
| P3 | تنظيف لغات نكهة `playstore`، وإصلاح alias أيقونة `IconBlackSolid` | صغير |
| P3 | ترقية AGP خارج `alpha`، ثم محاولة keep rules مضيّقة بديلًا عن `-dontoptimize` | كبير |

---

## 6) الخلاصة في ثلاث جمل

برنامج الإزالة **منفّذ بانضباط نادر على مستوى الكود** — اتساق الرموز وقاعدة البيانات وترحيلاتها وسقوط الإعدادات الآمن كلها سليمة وموثّقة. نقاط الضعف ليست في الجراحة بل في **ما لا يفحصه CI**: مجموعة اختبارات مكسورة صامتًا منذ #19، وقرار `-dontoptimize` الشامل في #20 الذي يناقض وصف الـPR نفسه، وبحر صغير من الكود/الموارد الميتة، وواجهة علنية (README/`CITATION.cff`/`vercel.json`/`fastlane`) ما زالت تسوّق mpvRx وتعد بميزات حُذفت. الإصلاح المطلوب ليس كودًا جديدًا بل **بوابات تحقق وتنظيف**: 4 مهام P0/P1 صغيرة تُغلق 90% من الملاحظات أعلاه.
