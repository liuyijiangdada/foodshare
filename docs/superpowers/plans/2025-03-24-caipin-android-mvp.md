# 菜品分享 Android MVP — 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use @superpowers:subagent-driven-development (recommended) or @superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 从零搭建单模块 Android 应用：本机 Room 存储菜品与标签、单图 JPEG、系统分享 + 剪贴口令、ShareCodec 编解码与导入；满足 `docs/superpowers/specs/2025-03-24-caipin-android-compose-design.md` 中的 MVP。

**Architecture:** Compose + Navigation；ViewModel 持有 UI 状态；`DishRepository` 封装 Room 与本地图片生命周期；`ShareCodec` 纯 Kotlin 负责版本化 payload（JSON → gzip → Base64）与 round-trip；不引入后端与微信 SDK。

**Tech Stack:** Kotlin、Jetpack Compose（Material3）、Navigation Compose、Room、Hilt、Kotlin Coroutines / Flow、Coil（列表/编辑区图片）、Activity Result API（Photo Picker + **相机拍照** `TakePicture`）、JUnit4 + 本地 JVM 单测（ShareCodec、Tag 规范化）。

**Spec 对照：** `docs/superpowers/specs/2025-03-24-caipin-android-compose-design.md`（§1.2「选择/拍摄」通过 **相册选图 + 相机拍照** 覆盖）。

---

## 前置条件

- 仓库已 **`git init`** 且可提交；若克隆后尚未初始化，先执行 `git init` 再跟做各 Task 的 commit。
- **每个 Task 的 Commit 步骤**：必须先 **`git add` 本 Task 新增/修改的文件**（或 `git add -A` 在确认无无关变更时使用），再 `git commit`；禁止在未暂存任何文件时执行裸 `git commit`。

---

## 工程与包约定

| 项 | 约定 |
|----|------|
| ApplicationId / namespace | `com.caipin`（若与上架包名冲突可再改，全工程一致替换） |
| minSdk | `26` |
| compileSdk / targetSdk | `35`（或当前 Android Studio 模板默认最新稳定版） |
| JDK | 17 |
| 根目录 | 仓库根即 Android 工程根（`settings.gradle.kts`、`app/` 并列） |

---

## 文件结构（创建时锁定职责）

以下为 **计划创建** 的主要路径（与 Android 标准 `app/src/main/java/com/caipin/` 对齐）。

| 路径 | 职责 |
|------|------|
| `app/build.gradle.kts` | 单模块依赖、Compose、Room、kapt/Hilt、测试依赖 |
| `build.gradle.kts` | 插件版本 |
| `settings.gradle.kts` | 工程名、插件管理 |
| `gradle/libs.versions.toml` | 版本目录（推荐，便于锁定 BOM） |
| `app/src/main/AndroidManifest.xml` | `INTERNET` 可不声明（MVP 无网络）；`FileProvider` 用于分享 `content://` URI；**相机**用 `CAMERA` 权限（`required=false` 的 camera feature 声明按需） |
| `app/src/main/res/xml/file_paths.xml` | **Task 9** 创建 FileProvider 路径；**Task 10** 可按需追加 `files-path` 供分享读图 |
| `com/caipin/CaipinApplication.kt` | `@HiltAndroidApplication` |
| `com/caipin/MainActivity.kt` | `ComponentActivity` + `setContent` + 导航宿主 |
| `com/caipin/ui/theme/Theme.kt`, `Type.kt`, `Color.kt` | Material3 主题 |
| `com/caipin/ui/navigation/AppNavGraph.kt` | `NavHost`：list / edit / import 路由 |
| `com/caipin/ui/list/DishListScreen.kt` | 列表 UI |
| `com/caipin/ui/list/DishListViewModel.kt` | 列表状态、删除、导航 |
| `com/caipin/ui/edit/DishEditScreen.kt` | 新建/编辑 UI |
| `com/caipin/ui/edit/DishEditViewModel.kt` | 表单、选图、保存、分享入口 |
| `com/caipin/ui/import/ImportScreen.kt` | 粘贴导入 UI |
| `com/caipin/ui/import/ImportViewModel.kt` | 调 Repository 导入 |
| `com/caipin/data/local/entity/*.kt` | Room 实体：`DishEntity`, `TagEntity`, `DishTagEntity` |
| `com/caipin/data/local/dao/*.kt` | `DishDao`, `TagDao`, `DishTagDao`（或合并为少量 DAO + `@Transaction`） |
| `com/caipin/data/local/CaipinDatabase.kt` | `@Database` + `Callback` 预置标签 |
| `com/caipin/data/local/Converters.kt` | 若需（如 `List` 不存则不用） |
| `com/caipin/data/repo/DishRepository.kt` | CRUD、删除文件、导入时标签解析、调用 ShareCodec |
| `com/caipin/data/share/SharePayload.kt` | `@Serializable` 或手写 JSON 字段的数据类（版本 `v`） |
| `com/caipin/data/share/ShareCodec.kt` | encode / decode、gzip、Base64 |
| `com/caipin/data/image/ImageStorage.kt` | 压缩 JPEG、写入 `filesDir`、删除、生成分享用临时文件 |
| `com/caipin/data/tag/TagNormalizer.kt` | `trim` + `lowercase(Locale.ROOT)`（与 spec 一致，写入单测） |
| `com/caipin/di/DatabaseModule.kt` | 提供 `CaipinDatabase` |
| `com/caipin/di/RepositoryModule.kt` | 绑定 `DishRepository` |
| `app/src/test/java/com/caipin/ShareCodecTest.kt` | round-trip |
| `app/src/test/java/com/caipin/TagNormalizerTest.kt` | 规范化与合并规则 |

---

## Payload 格式（实现期固定，写入 ShareCodec KDoc）

1. **逻辑对象** `SharePayload`：`v`（Int，当前仅 `1`）、`name`、`notes`、`place`、`tagNames: List<String>`、`imageJpeg: ByteArray`（解码后再持有）。
2. **线上字节**：`UTF-8` 的 JSON（图片字段为 **Base64 字符串** 嵌入 JSON）→ **gzip** → **Base64（NO_WRAP）** 得到 **口令字符串**。
3. **版本**：解码时若 `v` 高于 App 支持的最大版本 → 返回可区分错误（UI 提示升级），不崩溃。

---

## 预置标签（种子）

在 `Callback.onCreate` 插入若不存在（按 `TagNormalizer` 规范化名唯一）。示例（可调整，需与产品一致）：

`家常菜`、`川菜`、`粤菜`、`火锅`、`烧烤`、`甜品`、`外卖`、`到店`、`自己做`

---

### Task 1: Gradle 工程骨架与空壳界面

**Files:**
- Create: `settings.gradle.kts`, 根 `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`（占位）
- Create: `app/src/main/AndroidManifest.xml`
- Create: `com/caipin/CaipinApplication.kt`, `com/caipin/MainActivity.kt`
- Create: `com/caipin/ui/theme/*`

- [ ] **Step 1:** 使用 Android Studio「Empty Activity (Compose)」或等价模板在 **仓库根** 生成工程；按上表改 `applicationId`、`namespace`、`minSdk`。

- [ ] **Step 2:** 在 `MainActivity` 中显示占位 `Text("Caipin")` + Material3 `Theme`。

- [ ] **Step 3:** 构建验证

Run: `./gradlew :app:assembleDebug`

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4:** Commit

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle/libs.versions.toml app/
git commit -m "chore: bootstrap Android Compose project"
```

---

### Task 2: Room 实体、DAO、Database 与预置标签

**Files:**
- Modify: `app/build.gradle.kts`（**必须**：`room-runtime`、`room-ktx`、`room-compiler` 使用 **kapt** 或 **KSP** 二选一；与当前工程插件模板一致）
- Create: `data/local/entity/DishEntity.kt`, `TagEntity.kt`, `DishTagEntity.kt`
- Create: `data/local/dao/*.kt`, `CaipinDatabase.kt`

- [ ] **Step 0:** 在 `app/build.gradle.kts`（及根 `build.gradle.kts` 若需）加入 **Room** 依赖与注解处理器；`sync` 后空项目应能 `compile`（尚无实体时可暂时跳过，但 **本 Task 提交前**须能通过编译）。若使用 **kotlinx.serialization**（Task 5），可仅在 Task 5 加插件；本 Task 不强制。

**实体要点：**

- `DishEntity`：`id: Long`（`autoGenerate = true`）、`name`、`notes`、`place`、`photoRelativePath`（相对 `filesDir` 的子路径，避免存绝对路径）、`createdAt`、`updatedAt`（`Long` epoch ms）。
- `TagEntity`：`id`、`name`（唯一索引；**存规范化后的名称**，与 `TagNormalizer` 及 spec §4.4「按规范化名唯一匹配」一致；UI 展示同一字符串即可）、`isPreset`。
- `DishTagEntity`：复合主键 `dishId` + `tagId`，或自增 id + 唯一约束（二选一，实现期选一种并贯穿 DAO）。

- [ ] **Step 1:** 定义实体与 DAO：`insert/update/delete` 菜品；按 dishId 查标签；按规范化名查 Tag；`@Transaction` 插入菜品并绑定标签。

- [ ] **Step 2:** `Room.databaseBuilder(...).addCallback(object : Callback() { override fun onCreate(...) { ... } })` 写入预置标签（仅当表空或按名不存在时插入）。

- [ ] **Step 3:** 编译验证

Run: `./gradlew :app:compileDebugKotlin`

Expected: SUCCESS

- [ ] **Step 4:** Commit

```bash
git add app/src/main/java/com/caipin/data/local/ app/build.gradle.kts
git commit -m "feat: add Room schema and preset tags"
```

（路径以实际为准；**原则：本 Task 涉及文件全部 `git add` 后再 commit**。）

---

### Task 3: TagNormalizer（单测先行）

**Files:**
- Create: `data/tag/TagNormalizer.kt`
- Create: `app/src/test/java/com/caipin/TagNormalizerTest.kt`

**TDD 说明：** 须先添加 **可编译的空壳** `TagNormalizer`（方法体可 `TODO()` 或返回 `""`），否则 Gradle 会因「类不存在」在 **编译阶段** 失败，而不是「测试断言失败」。以下步骤中的 **FAIL** 指 **断言失败**（红测），不是 compile error。

- [ ] **Step 1:** 添加空壳 `TagNormalizer.kt`；编写失败单测：`" 川菜 "` 与 `"川菜"` 规范化后 **相等**；拉丁字母验证大小写合并，例如 `assertEquals(TagNormalizer.normalize("hot"), TagNormalizer.normalize("HOT"))`。规则：**`trim` + `Locale.ROOT` lowercase**（与 spec 一致）。

```kotlin
// TagNormalizerTest.kt — 示例断言
@Test
fun normalize_trimsAndLowercases() {
    assertEquals(TagNormalizer.normalize("川菜"), TagNormalizer.normalize(" 川菜 "))
    assertEquals(TagNormalizer.normalize("hot"), TagNormalizer.normalize(" HOT "))
}
```

- [ ] **Step 2:** Run（应 **断言** FAIL）

Run: `./gradlew :app:testDebugUnitTest --tests "com.caipin.TagNormalizerTest"`

Expected: 测试运行完成且 **至少一条断言失败**（若 compile error，先补空壳再重跑）

- [ ] **Step 3:** 实现 `TagNormalizer.normalize(String): String`。

- [ ] **Step 4:** Run（应 PASS）

Expected: `TagNormalizerTest` PASS

- [ ] **Step 5:** Commit

```bash
git add app/src/main/java/com/caipin/data/tag/ app/src/test/java/com/caipin/TagNormalizerTest.kt
git commit -m "feat: add TagNormalizer"
```

---

### Task 4: ImageStorage

**Files:**
- Create: `data/image/ImageStorage.kt`

**行为：** 从 `Uri` 读入（`ContentResolver.openInputStream`），按最大边长（如 **1280**）与质量（如 **0.82**）压缩为 JPEG，写入 `filesDir/photos/{uuid}.jpg`；返回 **相对路径**；`deleteByRelativePath`；`toFile(relativePath)` 解析。

- [ ] **Step 1:** 实现类 + 单元测试可选（若需 Robolectric；MVP 可仅用 instrumented 或手动测 — **本计划要求** 至少 `compileDebug` 通过）。

- [ ] **Step 2:** `./gradlew :app:compileDebugKotlin` SUCCESS

- [ ] **Step 3:** Commit

```bash
git add app/src/main/java/com/caipin/data/image/ImageStorage.kt
git commit -m "feat: add ImageStorage for JPEG copies"
```

---

### Task 5: ShareCodec（TDD）

**Files:**
- Create: `data/share/SharePayload.kt`, `ShareCodec.kt`
- Create: `app/src/test/java/com/caipin/ShareCodecTest.kt`

**TDD 说明：** 同 Task 3——先添加 **`SharePayload` 数据类** 与 **`ShareCodec` 空壳**（`encode`/`decode` 可 `throw` 或返回占位），保证 **测试类可编译**，再跑测试得到 **断言失败**。

- [ ] **Step 1:** 编写测试：构造极小 JPEG 字节数组（可从 `ClassLoader.getResource` 读 `test-image.jpg` 放在 `app/src/test/resources/`，或内联最小有效 JPEG 字节常量），`encode` → `decode`，断言字段全等、`imageJpeg` 字节相等。

```kotlin
@Test
fun roundTrip_preservesFields() {
    val payload = SharePayload(
        v = 1,
        name = "测试菜",
        notes = "备注",
        place = "某店",
        tagNames = listOf("川菜", "外卖"),
        imageJpeg = tinyJpegBytes
    )
    val token = ShareCodec.encode(payload)
    val decoded = ShareCodec.decode(token).getOrThrow()
    assertEquals(payload.copy(imageJpeg = payload.imageJpeg), decoded)
}
```

- [ ] **Step 2:** Run 测试，期望 **断言** FAIL（非 compile error）

- [ ] **Step 3:** 实现 `ShareCodec.encode` / `decode`（gzip + Base64 + JSON；使用 **kotlinx.serialization** 或 **Moshi**。若选 **kotlinx.serialization**，须在模块级应用 **Kotlin Serialization Gradle 插件** 并配置 `build.gradle.kts`，而非仅加 runtime 依赖。）

- [ ] **Step 4:** 增加测试：`v = 9999` 应返回 `Failure`，不抛异常。

- [ ] **Step 5:** `./gradlew :app:testDebugUnitTest --tests "com.caipin.ShareCodecTest"` PASS

- [ ] **Step 6:** Commit

```bash
git add app/src/main/java/com/caipin/data/share/ app/src/test/java/com/caipin/ShareCodecTest.kt app/src/test/resources/
git add app/build.gradle.kts
git commit -m "feat: add ShareCodec with round-trip tests"
```

---

### Task 6: Hilt 与 Application（先于 Repository，便于 `@Inject`）

**Files:**
- Create: `di/DatabaseModule.kt`（`@Singleton` 提供 `CaipinDatabase`）
- Modify: `CaipinApplication.kt`（`@HiltAndroidApplication`）
- Modify: `AndroidManifest.xml`（`android:name=".CaipinApplication"`）
- Modify: `app/build.gradle.kts`（Hilt 插件、kapt；**同时**加入 **Navigation Compose**、`io.coil-kt:coil-compose`、`androidx.hilt:hilt-navigation-compose`，避免 Task 8 才缺依赖编译失败）

**说明：** 本 Task **仅**接入 Hilt、`DatabaseModule` 与 `Application`；`RepositoryModule` 放在 **Task 7**（与 `DishRepository` 同批提交），避免空绑定。`ImageStorage`、`ShareCodec` 等无参单例可在 **Task 7** 用 `@Module` + `@Provides` 或 `@Inject` 构造器一并注册（实现期二选一，**须在 Task 7 前能编译通过**）。

- [ ] **Step 1:** 按 [Hilt 官方文档](https://developer.android.com/training/dependency-injection/hilt-android) 接入；`MainActivity` 加 `@AndroidEntryPoint`；`DatabaseModule` 提供 `Room.databaseBuilder(...).build()`。

- [ ] **Step 2:** `./gradlew :app:assembleDebug` SUCCESS

- [ ] **Step 3:** Commit

```bash
git add app/src/main/java/com/caipin/di/DatabaseModule.kt app/src/main/java/com/caipin/CaipinApplication.kt app/src/main/AndroidManifest.xml app/build.gradle.kts build.gradle.kts
git add app/src/main/java/com/caipin/MainActivity.kt
git commit -m "feat: add Hilt and DatabaseModule"
```

---

### Task 7: DishRepository

**Files:**
- Create: `data/repo/DishRepository.kt`
- Create: `di/RepositoryModule.kt`（`@Binds` 或 `@Provides` 绑定 `DishRepository`）

**公开 API（须与后续 UI 一致）：**

- `observeDishes(): Flow<List<DishWithTags>>`（或等价类型；实现期定义 `DishWithTags` data class）
- `observeAllTags(): Flow<List<TagEntity>>`（**编辑页 chips 依赖**；按 `name` 排序或 `id` 排序，实现期固定一种）
- `getDish(id): Flow<...>` / suspend `getDishOnce`
- `saveDish(...)`：新建或更新；写图；维护 `DishTag`
- `deleteDish(id)`：删关联、删实体、删图片文件
- `exportSharePayload(dishId): Result<SharePayload>`：读图字节、组 payload
- `importFromToken(token: String): Result<Long>`：`ShareCodec.decode` → 新 `Dish`、新图片文件、`resolveTags(names)`（对每个规范化名：查表 → 复用 id；否则 `insert` 用户标签）

- [ ] **Step 1:** 实现 `DishRepository` + 错误类型密封类（解析失败、版本过高、IO）；`RepositoryModule` 提供绑定；对 **`ImageStorage`**、**`ShareCodec`**（若需单例）在 `RepositoryModule` 或独立 `@Module` 中 `@Provides` / `@BindsInstance`，保证 `@Inject DishRepository` 可解析。

- [ ] **Step 2:** `./gradlew :app:compileDebugKotlin` SUCCESS

- [ ] **Step 3:** Commit

```bash
git add app/src/main/java/com/caipin/data/repo/DishRepository.kt app/src/main/java/com/caipin/di/RepositoryModule.kt app/src/main/java/com/caipin/di/
git commit -m "feat: add DishRepository and RepositoryModule"
```

---

### Task 8: Navigation 与列表页

**Files:**
- Create: `ui/navigation/AppNavGraph.kt`, `Routes.kt`（sealed / object 字符串）
- Create: `ui/list/DishListScreen.kt`, `DishListViewModel.kt`

**行为：** 展示 LazyColumn：缩略图（Coil `AsyncImage`）、名称、标签 chips；FAB 或顶部按钮「新建」→ `edit/{id}` 用 `id=-1` 表示新建（或单独 route）；溢出菜单「导入」→ `import`；点击行 → `edit/{id}`。

- [ ] **Step 1:** ViewModel 从 Repository `collect` 列表。

- [ ] **Step 2:** 真机/模拟器启动验证列表为空时可进入新建。

- [ ] **Step 3:** Commit

```bash
git add app/src/main/java/com/caipin/ui/navigation/ app/src/main/java/com/caipin/ui/list/
git commit -m "feat: dish list screen and navigation shell"
```

---

### Task 9: 新建/编辑页（含选图、拍照与标签）

**Files:**
- Create: `res/xml/file_paths.xml`（**本 Task 先加**：`cache-path` 与/或 `files-path`，供 **相机临时文件** 与后续 Task 10 **分享** 复用同一 `FileProvider`）
- Modify: `AndroidManifest.xml`（`<provider android:name="androidx.core.content.FileProvider"`、`android:authorities="${applicationId}.fileprovider"`、`meta-data android:name="android.support.FILE_PROVIDER_PATHS"`）
- Create: `ui/edit/DishEditScreen.kt`, `DishEditViewModel.kt`

**行为：**

- **相册：** `rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia())` 选单图（`PickVisualMedia.SingleMimeType("image/*")` 或默认单选）。
- **相机（满足 spec §1.2「拍摄」）：** `rememberLauncherForActivityResult(ActivityResultContracts.TakePicture())`；目标 `Uri` 使用 **上列 FileProvider** 暴露的 `cacheDir` 下临时 `content://`；拍照成功后把该 `Uri` 交给 `ImageStorage` 读入并压缩保存（与相册路径一致）。**Task 10 不再新建 FileProvider**，仅在 `file_paths.xml` 中按需 **追加** `files-path`（若分享需读 `filesDir` 下照片）。
- **权限：** `AndroidManifest` 声明 `android.permission.CAMERA`；运行时请求（`rememberLauncherForActivityResult(RequestPermission())`）在 **首次点「拍照」** 时触发；若用户拒绝，提示无法拍照但仍可选相册。
- 保存时调用 `ImageStorage` + Repository。
- 名称 **必填**（`TextField` 校验，保存按钮 disabled 或 Snackbar）。
- 备注、地点可选。
- 标签：`collect` `observeAllTags()`；多选 FilterChip；`AlertDialog` + `TextField` 添加新标签（插入 `TagEntity(isPreset=false)` 并选中）。

- [ ] **Step 1:** 编辑页可保存并在列表显示；**相册与拍照**均可得到一张 JPEG。

- [ ] **Step 2:** Commit

```bash
git add app/src/main/java/com/caipin/ui/edit/ app/src/main/res/xml/file_paths.xml app/src/main/AndroidManifest.xml
git commit -m "feat: dish create/edit with gallery, camera, and tags"
```

---

### Task 10: 分享与剪贴板（复用 FileProvider）

**Files:**
- Modify: `res/xml/file_paths.xml`（若分享需读 `filesDir/photos/`，在此增加对应 `files-path` / `path`）
- Modify: `DishEditViewModel` 或 `ShareHelper`：`Intent.ACTION_SEND`，`setType("image/jpeg")`，`putExtra(Intent.EXTRA_STREAM, uri)`，`putExtra(Intent.EXTRA_TEXT, token)`，`FLAG_GRANT_READ_URI_PERMISSION`；`Intent.createChooser`。

**复制口令：** `ClipboardManager` 写入 token；Toast 或 Snackbar「已复制」。

- [ ] **Step 1:** 分享到备忘录可看到图+文；仅复制口令后可在导入页粘贴成功。

- [ ] **Step 2:** Commit

```bash
git add app/src/main/res/xml/file_paths.xml app/src/main/java/com/caipin/ui/edit/
git commit -m "feat: share JPEG and token via chooser and clipboard"
```

---

### Task 11: 导入页

**Files:**
- Create: `ui/import/ImportScreen.kt`, `ImportViewModel.kt`

**行为：** 多行 `OutlinedTextField`；按钮「导入」→ `repository.importFromToken`；成功则 Snackbar + 可选导航到编辑/列表；失败 `AlertDialog` 或 Snackbar 显示 `Throwable.message` / 用户可读文案（版本过高、解析失败）。

- [ ] **Step 1:** 端到端：编辑 → 分享 → 复制口令 → 导入 → 新菜品出现。

- [ ] **Step 2:** Commit

```bash
git add app/src/main/java/com/caipin/ui/import/
git commit -m "feat: import dish from clipboard token"
```

---

### Task 12: 删除与收尾

**Files:**
- Modify: `DishListScreen.kt` / ViewModel — 滑动删除或详情删除（择一，列表滑动删除即可）

- [ ] **Step 1:** 删除后图片文件不存在（用 Device File Explorer 或日志断言）。

- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest` 全通过；`assembleDebug` SUCCESS。

- [ ] **Step 3:** Commit

```bash
git add app/src/main/java/com/caipin/ui/list/
git commit -m "feat: delete dish and cleanup files"
```

---

## 验证清单（发布前自测）

| 场景 | 预期 |
|------|------|
| 新建菜品，仅名称+图 | 可保存 |
| 相册选图 / 相机拍照 | 均可保存为一张 JPEG |
| 名称空 | 不可保存或提示 |
| 分享后另一设备/同设备导入 | 新记录，标签与图一致 |
| 版本过高 token（手工改 `v`） | 明确错误，不崩溃 |
| 口令被截断/过长导致解析失败 | 与 spec §4.3 一致：**明确错误提示**（可与「解析失败」共用文案或区分） |
| 删除菜品 | DB 与文件均无残留 |

---

## 参考文档

- Spec：`docs/superpowers/specs/2025-03-24-caipin-android-compose-design.md`
- [Room](https://developer.android.com/training/data-storage/room)
- [Hilt](https://developer.android.com/training/dependency-injection/hilt-android)
- [Share with FileProvider](https://developer.android.com/training/secure-file-sharing/share-file)
