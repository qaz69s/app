# 天色天气（原生版）2.0.0

天色天气 `com.tianse.weather` 的 **纯原生 Android 重写版**：Kotlin + Jetpack Compose（Material3），
不再使用 WebView / Capacitor。功能与界面以旧版 Capacitor/React 源码为规格逐项移植。

- applicationId：`com.tianse.weather`
- versionName / versionCode：`2.0.0` / `19`
- minSdk 24，targetSdk / compileSdk 34
- 依赖：Compose BOM 2024.02.00、activity-compose 1.8.2、lifecycle 2.7.0、kotlinx-coroutines 1.7.3（无第三方网络/图片库）

## 目录结构

```
app/src/main/java/com/tianse/weather/
├── MainActivity.kt          唯一 Activity；edge-to-edge、前后台标记、离开前台时切换动态图标
├── WeatherFetcher.kt        后台轻量快照（小组件 / 通知 / 降雨提醒 / 动态图标共用），偏好文件 tianse_native 与旧版一致
├── WeatherWidget.kt         三个桌面小组件：2×2、4×1 横条（WeatherWidgetWide）、4×2 带 12 小时曲线（WeatherWidgetLarge）
├── DailyReceiver.kt         每日天气推送（非精确闹钟，开机/升级后自动重新排期）
├── RainReceiver.kt          降雨提醒（约 30 分钟检查一次，23:00~7:00 免打扰）
├── IconSwitcher.kt          桌面图标随天气切换（6 个 activity-alias + 默认图标）
├── NativeSync.kt            把主城市与设置同步给上面这些后台组件（原 TiansePlugin.sync）
├── Notifications.kt         通知渠道 / 打开 App 的 PendingIntent
├── data/
│   ├── WeatherParser.kt     Open-Meteo / 和风 JSON → 界面数据（逐行移植自 src/weather/api.js，全部字段容错）
│   ├── WeatherApi.kt        所有网络接口：预报、空气质量、和风预警/分钟降水、城市搜索、逆地理、批量简报
│   ├── Http.kt              HttpURLConnection 封装（只在 IO 线程调用）
│   ├── Store.kt             SharedPreferences：收藏城市、设置、每城市原始 JSON 缓存（离线显示上次数据）
│   ├── LocationHelper.kt    系统 LocationManager 定位（不依赖 Google 服务，国产 ROM 可用）
│   ├── Format.kt / Aqi.kt / Sky.kt / Astro.kt / LifeIndex.kt
│   │                        天气文案、国标 AQI、太阳高度/天色/黄金蓝调时刻/火烧云、月相/农历/节气、生活指数
│   └── Models.kt / Json.kt  数据类与容错 JSON 读取
├── ui/
│   ├── MainScreen.kt        主界面：顶栏、城市左右滑动（HorizontalPager）、下拉刷新、权限请求、覆盖层
│   ├── MainViewModel.kt     状态与业务逻辑（加载、缓存、定位、设置、测试推送）
│   ├── Cards.kt             所有卡片：主信息、预警、短时降水、逐小时曲线、15 日（列表/趋势）、空气质量、大风、
│   │                        生活指数、此刻详情、天色、日出日落·紫外线·月相
│   ├── CityPicker.kt        城市搜索 / 定位 / 收藏排序删除
│   ├── SettingsScreen.kt    设置页（键名与旧版 tianse-settings-v1 相同）
│   ├── RadarScreen.kt       降雨雷达：RainViewer 回放 + 高德底图（失败回退 ArcGIS 深色底图）
│   ├── Backdrop.kt          天气背景动画（雨/雪/风/星空流星/晴天光芒/雾霾）
│   ├── Icons.kt / Theme.kt / Common.kt  线条图标（同 SVG 路径）、六套主题配色与黄金/蓝调时刻配色、通用组件
└── share/ShareCard.kt       1080×1440 分享图 + 系统分享（FileProvider）
app/src/main/res/            小组件布局与图标、启动图标、6 套天气图标（沿用旧版资源）
app/src/test/                解析单元测试 + Robolectric 界面冒烟测试（含真实 Open-Meteo 响应样本）
```

## 构建

需要 JDK 17、Android SDK（platform 34、build-tools 34.0.0）。在 `local.properties` 写 `sdk.dir=...`。

```bash
./gradlew assembleDebug          # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # 单元测试 + 界面冒烟测试
```

在 arm64 Linux 上构建时需要用本机的 aapt2（不要写进 gradle.properties）：

```bash
./gradlew assembleDebug -Pandroid.aapt2FromMavenOverride=/path/to/build-tools/34.0.0/aapt2 --console=plain
```

内存较小的机器上，`gradle.properties` 已把 Gradle 堆限制为 1.25 GB、Kotlin 编译放在进程内。

## 数据与设置

- 天气 / 空气质量 / 城市搜索：Open-Meteo（免 Key）；定位地名：BigDataCloud；雷达：RainViewer；底图：高德。
- 和风天气（可选）：在设置里填 API Host + API KEY 后启用 **预警** 与 **5 分钟级降水**；短时降水数据源可在「和风 / Open-Meteo」间切换。
- 每个城市的原始响应缓存在本机，网络失败时显示上次数据并在底部注明“网络异常,显示上次数据”。
- 从旧版升级时，若本地没有城市列表，会从旧版原生偏好里取回主城市。

## 注意

- debug 包使用调试签名，与旧版正式签名不同，覆盖安装前需要先卸载旧版。
- 「桌面图标随天气」通过启用/禁用 activity-alias 实现，部分桌面切换时会短暂刷新图标位置。
