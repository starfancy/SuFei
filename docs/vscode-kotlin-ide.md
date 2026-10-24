# VS Code Kotlin 开发环境说明

本文记录在 VS Code 中开发本项目时 Kotlin 扩展的选择、"Kotlin by JetBrains" 扩展（`jetbrains.kotlin-server`）Gradle 同步失败的原因，以及 `app/build.gradle.kts` 中对应 workaround 的背景。

## 结论（TL;DR）

- 使用 **Kotlin by JetBrains**（扩展 ID：`jetbrains.kotlin-server`），不要使用 **Kotlin**（扩展 ID：`fwcd.kotlin`，fwcd 发布的社区版）。
- 后者不识别 Android 项目的 `test` / `androidTest` 源集，测试代码会大面积误报 `Unresolved reference`，且其内置编译器版本落后，会误报 `INCOMPATIBLE_CLASS`。
- 前者 0.0.27 版本在 Gradle 9 下导入本项目时会因一个时序问题同步失败；`app/build.gradle.kts` 中已加入仅对 IDE 导入生效的 workaround，**不影响命令行构建**。

## 问题一：fwcd 社区扩展不支持 Android 变体

### 现象

打开 `app/src/test/` 或 `app/src/androidTest/` 下的任何文件，全部测试依赖都报无法解析：

```
Unresolved reference: junit
Unresolved reference: InstrumentationRegistry
Unresolved reference: AndroidJUnit4
Unresolved reference: assertEquals
```

### 根因

fwcd 扩展的 Kotlin Language Server（1.3.13）通过 Gradle Tooling API 自行解析类路径，但只能识别 Android 项目的 main/debug 变体，不会把 `testImplementation` / `androidTestImplementation` 的依赖加入类路径。检查其缓存数据库（`workspaceStorage/<id>/fwcd.kotlin/kls_database.db` 的 `ClassPathCacheEntry` 表）可见：

- main 源集依赖（room-runtime、datastore、compose、opencc4j 等）齐全；
- junit、androidx.test.*、espresso、room-testing、coroutines-test 等测试依赖数量为 **0**。

注意：未在编辑器中打开的文件不会发布诊断，因此"问题面板是空的"不代表类路径正确。

此外，fwcd 1.3.13 内置的 Kotlin 编译器为 2.1.0，而本项目使用 Kotlin 2.3.0，会对标准库误报：

```
Class 'kotlin.Unit' was compiled with an incompatible version of Kotlin.
The actual metadata version is 2.3.0, but the compiler version 2.1.0 can read versions up to 2.2.0.
```

以上均为 IDE 误报，与项目配置无关——命令行 `./gradlew test connectedDebugAndroidTest` 全部通过。该扩展没有手动补充源集类路径的设置项，无法通过配置解决。

### 处理

卸载或全局禁用 fwcd.kotlin，改用 JetBrains 官方扩展。

## 问题二：Kotlin by JetBrains 0.0.27 Gradle 同步失败

### 现象

启用官方扩展后 Gradle 导入失败，项目失去全部依赖索引，日志（命令面板 → `Kotlin by JetBrains: Show Logs`，或 `workspaceStorage/<id>/JetBrains.kotlin-server/<version>/system/log/intellij-server.log`）中可见：

```
Caused by: org.gradle.api.InvalidUserCodeException:
Querying the mapped value of property(... task 'generateDebugAndroidTestBuildConfig' ...)
before task ':app:generateDebugAndroidTestBuildConfig' has completed is not supported
  at com.jetbrains.ls.imports.gradle.model.builder.android.AndroidSourceSets.resolveToModuleSourceSet(...)
```

### 根因

1. 本项目在 `buildFeatures` 中开启了 `buildConfig = true`，AGP 因此不仅为 main/debug 变体注册 `generateDebugBuildConfig`，也为 androidTest 组件注册 `generateDebugAndroidTestBuildConfig`。
2. 扩展导入项目时，其 Android 模型构建器（`AndroidSourceSets.resolveAndroidVariant`）会读取 androidTest 变体的**生成源码目录**（一个与该任务输出绑定的 Gradle Provider）。
3. Gradle 9 严格禁止在任务产出完成前读取映射后的 Provider 值；而扩展的同步动作只执行了 `prepareKotlinIdeaImport` 所聚合的任务，其中包含 `generateDebugBuildConfig`，却没有包含 androidTest 的对应任务，于是抛出上述异常，整个导入失败。

属于扩展（0.0.27，截至记录时的最新版）与 Gradle 9 / AGP 8.13 的兼容性缺陷，命令行构建不受影响。

### 修复：build.gradle.kts workaround

在 `app/build.gradle.kts` 中让 IDE 导入的聚合任务依赖 androidTest 的 BuildConfig 生成任务：

```kotlin
// The "Kotlin by JetBrains" VS Code extension (0.0.27) fetches the androidTest
// variant's generated source dirs during Gradle import without running
// generateDebugAndroidTestBuildConfig first, which fails under Gradle 9
// ("Querying the mapped value ... before task has completed is not supported").
// prepareKotlinIdeaImport only exists while an IDE init script is running, so
// this has no effect on command-line builds.
tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach {
    dependsOn(tasks.named("generateDebugAndroidTestBuildConfig"))
}
```

要点：

- `prepareKotlinIdeaImport` 是 Kotlin Gradle 插件在 IDE 同步（init 脚本）环境下才注册的任务，命令行执行 `./gradlew tasks` 时不存在，因此这段对命令行构建是空操作。
- 同步时该任务先执行，Provider 读取时输出已就绪，导入成功。

### 后续

升级 `jetbrains.kotlin-server` 后，建议重试一次同步：若官方修复了该时序问题，可删除上述 workaround 与本文对应段落。

## 切换扩展的操作步骤

1. 扩展面板中**禁用（或卸载）"Kotlin"**（fwcd 发布），保留 **"Kotlin by JetBrains"**。
2. 执行 `Ctrl+Shift+P` → `Developer: Reload Window`（仅在扩展面板点禁用不会立即结束已在运行的旧语言服务器进程）。
3. 等待输出面板 "Kotlin by JetBrains — Build" 显示导入完成；日志出现 `Successfully imported` 即成功。
4. 若同步失败，查看上述日志路径，按问题二排查。

## 验证记录

- 扩展日志：`Successfully imported /home/starfancy/code/SuFei`，`> Task :app:generateDebugAndroidTestBuildConfig UP-TO-DATE`。
- IDE 诊断：`src/test`、`src/androidTest`、`src/main` 文件均无错误。
- 命令行回归：`./gradlew test`（17 个单元测试）、`./gradlew connectedDebugAndroidTest`（3 个插桩测试）、`./gradlew assembleDebug` 全部通过。
