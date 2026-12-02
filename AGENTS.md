# Dimple · 开发约定

Dimple 是一个纯本地的安卓手账应用：每天一句鼓励、一张照片、一条时间轴、一捧愿望。
没有账号，没有服务器，照片只存在这台手机里。

这份文件写给以后接手的人（也包括未来的我）。参考项目是隔壁的「时间管理软件」，
能复用的经验已经搬过来了，但 Dimple 的形态和它不同，不要照抄它的界面。

---

## 1. 工程速览

```
android/                        唯一的应用工程（Kotlin + Compose）
  app/src/main/java/com/dimple/journal/
    AppContainer.kt             手动依赖容器（数据库、照片、设置、备份、提醒）
    DimpleApp.kt                Application
    MainActivity.kt             单 Activity，edge-to-edge
    data/                       Room 实体 / DAO / 数据库 / 仓库 / 设置 / 备份
    domain/                     Clock、Quotes、WishWeight（纯逻辑，不依赖 Android）
    media/                      PhotoStore（落盘）、PhotoLoader（解码缓存）
    ui/
      DimpleRoot.kt             四页 + 浮动导航
      theme/                    Color / Type / Theme / Backdrop
      components/Chrome.kt      纸张、胶带、虚线框、按钮、弹窗
      screens/                  Today / Timeline / Wishes / Settings / PhotoViewer
    work/                       通知渠道 + WorkManager 每日提醒
  app/schemas/                  Room 导出的 schema（构建产物，不进 Git）
devtools/                       JDK 17、Gradle 8.9、Android SDK（不进 Git）
.gradle-home/                   Gradle 依赖缓存（不进 Git）
```

包名 `com.dimple.journal`，debug 构建带 `.debug` 后缀，可与正式版共存。

## 2. 构建

不要在中文路径下用 `GRADLE_OPTS=-Dfile.encoding=UTF-8`，Gradle 会在启动阶段崩掉。
`local.properties` 的 `sdk.dir` 用 `\uXXXX` 转义写中文路径。

```bash
export JAVA_HOME="$PWD/devtools/jdk-17"
export ANDROID_HOME="$PWD/devtools/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
cd android
../devtools/gradle-8.9/bin/gradle --gradle-user-home ../.gradle-home assembleDebug
```

产物：`android/app/build/outputs/apk/debug/app-debug.apk`。
安装：`devtools/android-sdk/platform-tools/adb install -r <apk>`。

## 3. 四条铁律（和参考项目一致）

1. **包名、签名、versionCode、数据库迁移**，任何一项断了都会让用户覆盖安装时丢数据。
   `version.properties` 只增不减；`app/debug.keystore` 固定提交，换机器也用同一把。
2. **禁止 `fallbackToDestructiveMigration()`**。改表必须写 `Migration` 并加进
   `DimpleDatabase`。照片和留言没有云端，清库就是永久丢失。
3. **日期只用 `Clock.todayEpochDay()` 的民用日序**（`LocalDate.toEpochDay()`）。
   不要拿 `System.currentTimeMillis()/86400000` 算「今天」——时区一变就错一天。
4. **备份 JSON 的字段名是冻结格式**（`dimple.json`，schema=1）。改字段必须升 schema
   并保证旧备份还能读。

## 4. 数据

- `DimpleRepository` 是唯一数据入口，UI 不直接碰 DAO。
- 照片文件存在 `filesDir/photos/`，数据库只存文件名；导入时统一 EXIF 转正、长边 2000、
  JPEG 90。删除照片先删它的留言，再删文件。
- 同一个愿望重复输入不新建，`count + 1` 并刷新 `lastWishedAt`——这是愿望页「越大越常想」的来源。
- 每日提醒用 WorkManager 周期任务，只在「今天还没有照片」时发通知。

## 5. 界面

- 视觉语言：米白纸张 `#F5EEDF`、墨色 `#201C18`、珊瑚 `#D85F3C`；圆角克制（2–4dp），
  硬投影错位而非柔和阴影，胶带和虚线框是主要装饰。深色模式是同一套语言的夜间版本。
- 首页先「折叠」：只露一句鼓励的话；点句子才展开记录框。这是刻意的仪式感，不要默认展开。
- 时间轴要「活」：正弦点线缓慢流动、左右交替、照片轻微旋转、留言像贴纸。
- 愿望页的五个大圆永远可点；其余小圆是氛围，不做交互。
- 弹窗遵守「固定标题 / 可滚动内容 / 固定按钮」三段式；键盘弹起时内容不跳。
- 触控目标不小于 44dp；正文对比度至少 4.5:1。

## 6. 更新与发版

- 发版三件事：`version.properties` 里 `APP_VERSION_CODE` +1、打 tag `v<版本名>-<code>`、
  把 APK 以 `dimple-<版本名>-<code>.apk` 传到该 Release；说明里写变更，并附
  `sha256: <64位>`（应用会校验）。
- 更新包必须同包名、同签名、versionCode 递增；覆盖安装不得清库。当前分发的是 debug 包
  （`com.dimple.journal.debug`，固定 `app/debug.keystore`），换签名 = 换应用，要先备份再恢复。
- 应用启动 1.8 秒后静默查一次 GitHub；设置页也能手动查。网络只用于
  `api.github.com` 与 release 资产下载，不上传任何本地内容。

## 7. 隐私与合规

- 不申请相机权限（用系统相机 Activity 拍照），不申请存储权限（用系统照片选择器）。
- 不引入任何统计、广告、推送 SDK。
- 应用内「设置 → 关于」必须能读到完整许可与免责声明；`assets/LICENSE.txt` 与根目录
  `LICENSE` 保持同步。
- 开源许可为 PolyForm Noncommercial 1.0.0：禁止商用。改许可要同步 README 与关于页。

## 8. 提交前检查

- [ ] `assembleDebug` 通过，无新增警告（尤其是未使用 import 与 Compose 重组问题）。
- [ ] 装机后走一遍：点句子 → 拍照/相册 → 首页拼贴 → 时间轴 → 留言 → 愿望增删置顶完成 →
      导出/恢复 → 清空 → 提醒开关。
- [ ] 深色模式、字体放大、窄屏（360dp）没有截断或重叠。
- [ ] 数据库 schema 有变更时，`app/schemas/` 里的新版本随代码一起提交（本地保留）。
- [ ] 不把 `devtools/`、`.gradle-home/`、`.gradle/`、`build/`、`local.properties` 提交上去。
