# SnapFind Studio (Kotlin + Jetpack Compose + Material 3)

تطبيق أندرويد حديث مبني بـ **Kotlin** و**Jetpack Compose** و**Material 3** و**Coroutines / StateFlow** لفهرسة المعرض والبحث الذكي وإدارة الوسوم المحلية.

## أبرز المزايا
- **واجهة حديثة بـ Jetpack Compose & Material 3:** شرائط تصفية `FilterChip`، قوائم كسولة `LazyColumn`، شريط بحث مع زر مسح فوري، وحوارات تفاعلية.
- **معمارية منظمة:** فصل `GalleryModels` و`MediaStoreScanner` و`TagStore` و`GalleryViewModel` عن طبقة الواجهة `MainActivity`.
- **أداء غير متزامن:** فهرسة صور المعرض عبر `Dispatchers.IO` وتحميل المصغرات لكل عنصر عبر `produceState` دون تجميد واجهة المستخدم.
- **شعار وأيقونة تكيفية:** `ic_launcher` و`ic_launcher_round` متجهيان (`Adaptive Icon`) مع ظهور الشعار في رأس التطبيق.

## البناء التلقائي عبر GitHub Actions
يحتوي المستودع على `.github/workflows/android-studio-ci.yml` الذي يبني تلقائياً:
- حزمة `Debug APK`
- حزمة `Release APK` (مع تفعيل R8 وتقليص الموارد)
- حزمة المتجر `Release AAB` (`bundleRelease`)
