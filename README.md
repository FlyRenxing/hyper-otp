# HyperOTP · 灵动验证码

[English](README_EN.md) | **简体中文**

![Android](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Miuix%200.9.4-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/version-1.2.0-267BFF)
![License](https://img.shields.io/badge/license-Apache--2.0-blue)
[![Android CI](https://github.com/FlyRenxing/hyper-otp/actions/workflows/android-ci.yml/badge.svg)](https://github.com/FlyRenxing/hyper-otp/actions/workflows/android-ci.yml)

HyperOTP（灵动验证码）是一款轻量、开源的 Android 验证码提取与灵动岛 / 实时胶囊展示工具。它通过系统通知监听服务自动识别短信或即时通讯应用中的验证码，一键复制，并优先使用 Android 16/17 官方 Live Updates API 将验证码展示在状态栏实时胶囊中，兼容小米超级岛、OPPO 流体云、vivo 原子岛、三星 Now Bar 与 Pixel Live Updates。

## 功能特性

| 功能 | 说明 |
| --- | --- |
| 通知监听与多应用选择 | 基于 `NotificationListenerService`，默认监听 OpenBubbles（`com.openbubbles.messaging`），可在应用列表中搜索并勾选任意已安装应用 |
| 富文本通知解析 | 兼容 `MessagingStyle`、`BigTextStyle`、`InboxStyle`，自动合并标题、正文与消息行 |
| 智能去重 | 相同应用与验证码在 15 秒内只处理一次，避免重复弹岛 |
| 中英文验证码识别 | 支持中英文关键词、前置/后置验证码、分组数字与字母数字混合验证码，支持品牌签名（如 `【支付宝】`、`[Apple]`）识别 |
| 误报过滤 | 过滤金额、日期、年份、电话号码、订单号、客服热线等常见非验证码数字 |
| Android 16/17 Live Updates | 默认启用 `POST_PROMOTED_NOTIFICATIONS`、`setRequestPromotedOngoing`、`setShortCriticalText`，适配系统级实时胶囊 |
| 小米焦点协议 | 可选接入 `miui.focus.param`（通过 HyperIsland-ToolKit），支持小米焦点 / 双通道模式 |
| 一键复制 | 胶囊或通知上提供复制 / 关闭操作，支持可选自动复制，并同步最近 20 条验证码历史 |
| 应用内测试 | 首页可立即生成模拟验证码并触发上岛 / 通知效果，方便验证权限与样式 |
| 开机自启动 | `BootCompletedReceiver` 配合应用内开关，开机或应用更新后自动请求重连监听服务 |
| 全品牌保活辅助 | 内置自启动与后台保活引导，覆盖小米 / Redmi / POCO、华为、荣耀、OPPO / 一加 / 真我、vivo / iQOO、三星、魅族、联想 / 摩托罗拉、努比亚 / 红魔、华硕与通用 Android |
| 原生 HyperOS 风格界面 | Kotlin + Jetpack Compose + Miuix 0.9.4 + DataStore Preferences，支持深色模式 |

## 展示模式与兼容性

| 系统 / 设备 | 默认展示方式 | 说明 |
| --- | --- | --- |
| Android 16+（API 36+） | Live Updates 实时更新 | 使用官方 `POST_PROMOTED_NOTIFICATIONS` API，兼容小米超级岛、OPPO 流体云、vivo 原子岛、三星 Now Bar 与 Pixel Live Updates |
| 小米设备（HyperOS / MIUI） | Live Updates 优先，可切换小米焦点或双通道 | 小米焦点模式通过 HyperIsland-ToolKit 写入 `miui.focus.param` |
| Android 10–15 | 高优先级横幅通知 + 一键复制 | 标准通知渠道，自动附带复制与关闭按钮 |

### 小米 HyperOS 4 XMS 签名说明

在小米 HyperOS 4 上，系统会对第三方应用写入的 `miui.focus.param` 焦点通知进行 XMS 签名校验，未通过校验时可能返回 `-300` 错误，导致焦点胶囊无法展示。因此：

- **推荐在 Android 16+ 设备上使用「实时更新（Live Updates）」模式**，它依赖 Android 官方公开 API，不依赖小米私有白名单或 XMS 签名。
- 「小米焦点」与「双通道」模式更适合已获得系统放行或仍兼容旧版焦点协议的环境，可在应用设置中按需切换。

## 系统要求

- Android 10 及以上（`minSdk 29`，`targetSdk 36`，`compileSdk 37`）
- 需要授予「通知使用权」与「通知发送权限」
- Android 16+ 使用 Live Updates 时需额外授予实时更新权限（`POST_PROMOTED_NOTIFICATIONS`）
- 建议将应用加入电池优化白名单，并在系统自启动管理中放行

## 使用方法

1. 安装应用并打开「灵动验证码」。
2. 在首页按提示授予「通知使用权」与「通知发送权限」；Android 16+ 可继续开启「实时更新」权限。
3. 进入「应用」页，确认已勾选 OpenBubbles 或添加需要监听的应用。
4. 在「设置」页按需开启自动复制、开机自启动、自动展开胶囊、复制后收起及展示模式。
5. 使用首页的「发送测试验证码」验证效果，随后在目标应用收到验证码通知时即可自动提取并展示。

## 构建

项目使用 Gradle Wrapper、JDK 21 与 Android SDK Platform 37。

```bash
./gradlew testDebugUnitTest assembleRelease
```

Release APK 输出路径：

```text
app/build/outputs/apk/release/app-release.apk
```

> 当前仓库的 Release 构建默认使用 debug 签名以便直接侧载测试；如需正式分发，请配置自己的签名密钥。

## 致谢

- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)：提供 HyperOS 风格的 Compose UI 组件库（Miuix 0.9.4）。
- [D4vidDf/HyperIsland-ToolKit](https://github.com/D4vidDf/HyperIsland-ToolKit)：提供小米焦点通知协议构建支持（HyperIsland-ToolKit 0.4.5）。

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源，Copyright 2026 FlyRenxing。
