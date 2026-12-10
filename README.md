# 武工职院课表 · WgxyKb

> 一个为武汉工程职业技术学院定制的轻量安卓课表 App。
> 直接对接学校教务系统，一次登录，原生渲染，启动即看。

<p align="center">
  <img src="docs/screenshots/week15.png" width="240" alt="本周课表" />
  <img src="docs/screenshots/today.png" width="240" alt="当日课表" />
  <img src="docs/screenshots/profile.png" width="240" alt="个人信息" />
</p>

---

## 项目简介

学校现有的课表只能通过手机浏览器访问，每次都要重新登录校园 VPN、再点进教务系统，页面重、加载慢、没有提醒。

本项目把这条链路（**深信服 aTrust 网关 → 统一身份认证 CAS → 正方教务系统**）在 App 内一次性完成，之后直接读取教务系统的课表接口，用原生 UI 渲染，启动即可查看当天与本周课程。

工程为个人学习实践项目，代码量小、结构清晰，适合作为 Android 网络请求 / 自定义 View / 手势交互的参考案例。

### 项目信息

| 项目 | 内容 |
|---|---|
| 项目名称 | 武工职课程表（WgxyKb） |
| 适用学校 | 武汉工程职业技术学院 |
| 应用类型 | 工具类 · 课表查询 |
| 当前版本 | v1.9（versionCode 9） |
| 安装包大小 | 约 0.87 MB（Release，含混淆压缩） |
| 开发语言 | Kotlin |
| 开源协议 | MIT |
| 项目状态 | 维护中 |

---

## 下载安装

[![Release](https://img.shields.io/github/v/release/Yurizz/wugongzhi-kebiao?label=最新版本)](https://github.com/Yurizz/wugongzhi-kebiao/releases/latest)

👉 **直接下载**：[Releases 页面](https://github.com/Yurizz/wugongzhi-kebiao/releases/latest) → 下载 `wugongzhi-kebiao-v1.9.apk`

安装步骤：

1. 下载 APK 到手机
2. 系统会提示「未知来源应用」，允许安装
3. 打开 App，填入校园 VPN 账号密码 + 学号密码
4. 登录成功后即可查看课表

> 安装包已使用 R8 混淆与资源压缩，大小约 0.87 MB，无需联网下载额外组件。

---

## 功能介绍

### 三页结构

| 页面 | 说明 |
|---|---|
| **当日** | 以时间轴展示今天：上午 / 下午分段，连续空课合并显示（如「第 5-8 节 空闲」），每节课显示时间、节次、教室、教师，并标注「未开始 / 进行中 / 已结束」 |
| **本周** | 左侧固定 1–8 节课次列，右侧 7 天可横向滑动；第 4、5 节之间为午休分界；整屏刚好放下 8 节课，无需上下滚动；顶部可切换周次与刷新 |
| **我的** | 展示姓名、学号、班级、专业、学院、年级，以及退出登录 |

### 细节功能

- **底部液态玻璃导航**：悬浮胶囊 + 半透明渐变 + 描边；点按或**左右拖动**均可切换页面，高光跟随手指移动，松手吸附最近项
- **课程配色**：同一门课在任何周次都是同一颜色，同一周内不同课程颜色互不重复（16 色自动分配并本地持久化）
- **上课提醒**：每节课右侧可单独开启铃铛，默认课前 10 分钟推送通知；可在当日页右上角齿轮里改成 5/10/15/20/30 分钟，改完已开启的提醒会自动重排
- **直连优先**：启动时先探测网络，若已在校园网 / 校园卡环境下能直接访问教务系统，自动跳过 VPN 登录，少一层等待
- **每次打开自动更新**：强制联网拉一次本周课表，静默进行，不显示加载动画
- **整屏课表**：一周一屏不用横滑；当周六周日都没课时只显示周一到周五，列宽自动变宽
- **切周动画**：箭头切换周次带滑动过渡，也可直接左右滑动翻页
- **OLED 纯黑**：背景为 `#000000`，OLED 屏上不发光更省电
- **课名净化**：自动去掉课名里的括号内容与数字，例如「劳动素养（2）」显示为「劳动素养」
- **检查更新**：在「我的」页手动点击才检查，走 Gitee Releases；反馈邮箱写在「Bug 反馈」里
- **会话自动续期**：网关会话约 10 分钟过期，App 启动时自动检测并用保存的账号静默重登
- **离线可看**：课表按「学期 + 周次」缓存到本地，断网时仍可查看已加载过的周次
- **按周拉取**：课表接口按周返回，切到哪周拉哪周，避免教室 / 教师信息错位

### 界面截图

| 登录 | 本周课表 | 当日课表 |
|---|---|---|
| ![登录](docs/screenshots/login.png) | ![本周](docs/screenshots/week15.png) | ![当日](docs/screenshots/today.png) |

| 课程详情 | 不同周次同课同色 |
|---|---|
| ![详情](docs/screenshots/detail.png) | ![第16周](docs/screenshots/week16.png) |

> 截图中的人名与学号已做脱敏处理。

---

## 技术栈

| 类别 | 选型 |
|---|---|
| 语言 | Kotlin |
| 构建 | Gradle 8.7 + AGP 8.5.2 |
| 最低版本 | Android 7.0（API 24） |
| 目标版本 | Android 14（API 34） |
| 网络 | OkHttp 4.12（自定义 CookieJar 持久化） |
| 异步 | Kotlin Coroutines |
| UI | 原生 View + Canvas 自绘（无第三方 UI 框架） |
| 数据解析 | `org.json` |
| 打包 | R8 混淆 + 资源压缩，APK 约 0.87 MB |

---

## 运行环境

- **JDK** 17
- **Android SDK** Platform 34 / Build-Tools 34.0.0
- **Android Studio** Hedgehog (2023.1.1) 及以上，或命令行 Gradle 8.7

---

## 安装与运行

### 1. 克隆

```bash
git clone <your-repo-url>
cd wgxy-kb
```

### 2. 配置 SDK 路径

在项目根目录新建 `local.properties`（该文件已在 `.gitignore` 中）：

```properties
sdk.dir=/path/to/Android/Sdk
```

### 3. 构建

```bash
# Debug
./gradlew assembleDebug
# Release（需自备签名，见下）
./gradlew assembleRelease
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`

### 4. 安装

```bash
adb install -r app-debug.apk
```

也可将 APK 传输到手机手动安装（需允许「未知来源」）。

### 5. 关于 Release 签名

项目**不包含**签名文件。若要构建 Release，请在根目录创建 `keystore.properties`：

```properties
storeFile=your.jks
storePassword=******
keyAlias=your_alias
keyPassword=******
```

`keystore.properties` 与 `*.jks` 均已被 `.gitignore` 排除。

---

## 项目结构

```
.
├── app
│   ├── build.gradle.kts          # 模块构建脚本（R8 / 资源压缩 / 签名）
│   ├── proguard-rules.pro        # 混淆规则
│   └── src/main
│       ├── AndroidManifest.xml
│       ├── java/com/wgxy/kb
│       │   ├── Api.kt            # 三层认证 + 课表 / 个人信息接口
│       │   ├── Store.kt          # Cookie 持久化、账号存储、按周缓存
│       │   ├── Models.kt         # 数据模型
│       │   ├── TimetableSpec.kt  # 8 节课时间表与「时间→节次」映射
│       │   ├── CourseColors.kt   # 课程配色分配
│       │   ├── WeekGridView.kt   # 周课表网格（Canvas 自绘）
│       │   ├── PeriodColumnView.kt # 左侧节次列
│       │   ├── Reminders.kt      # 提醒存储 / AlarmManager / 通知
│       │   ├── LoginActivity.kt  # 登录页
│       │   ├── MainActivity.kt   # 三页容器 + 底栏手势
│       │   └── Signature.kt      # 构建信息
│       └── res                     # 布局、样式、图标
├── docs/screenshots              # 界面截图
├── build.gradle.kts              # 根构建脚本
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat         # Gradle Wrapper
├── LICENSE
└── README.md
```

---

## 开发计划

- [x] 三页结构（当日 / 本周 / 我的）
- [x] 按周拉取与本地缓存
- [x] 课程同色系、异课异色
- [x] 上课前 10 分钟提醒
- [x] 底栏点按 + 拖动交互
- [x] R8 混淆与资源压缩
- [ ] 桌面小部件（显示下一节课）
- [ ] 多学期课表切换
- [ ] 考试安排、成绩查询
- [ ] 深色 / 浅色主题切换

---

## 常见问题

**Q：为什么要填两套账号？**
学校的网络访问分成两层：第一层是校园 VPN（班级共用账号），负责让手机能访问校内系统；第二层是统一身份认证（自己的学号密码），用来确认「你是你」。两者缺一不可。

**Q：账号密码会被上传吗？**
不会。密码只保存在手机本地（应用私有目录），App 直接与学校服务器通信，中间没有经过任何第三方服务器。

**Q：登录失败怎么办？**
先确认账号密码能在浏览器里登录学校系统；如果浏览器能登而 App 不能，多半是学校系统改版了，可以在 Issues 里反馈。遇到登录失效时，App 会自动用保存的账号重新登录一次。

**Q：提醒没有响？**
请检查：① 系统通知权限是否给了；② Android 12 以上是否授予了「闹钟与提醒」权限；③ 手机省电策略是否限制了后台。提醒只对当天点击开启的那一节课有效。

**Q：支持其他学校吗？**
目前的登录流程与接口是绑定武汉工程职业技术学院的。如果其他学校也用正方教务系统，理论上改一下域名和认证方式即可，欢迎提交 PR。

---

## 反馈与建议

遇到问题或有改进想法，欢迎提 Issue：

| 入口 | 说明 |
|---|---|
| 🐞 [提交 Bug](https://github.com/Yurizz/wugongzhi-kebiao/issues/new?template=bug_report.yml) | 按模板填写，附上版本号、机型、复现步骤 |
| 💡 [功能建议](https://github.com/Yurizz/wugongzhi-kebiao/issues/new) | 想要什么功能、解决什么场景 |
| 📦 [下载最新版](https://github.com/Yurizz/wugongzhi-kebiao/releases/latest) | 安装包与更新记录 |

提交时请**不要截图你的姓名、学号、密码**，敏感信息记得打码。

---

## 免责声明

1. 本项目为**个人学习与技术实践**作品，与武汉工程职业技术学院官方无关，不代表学校立场。
2. App 仅作为客户端访问学校已对学生开放的系统，**不提供任何数据源**，也不存储、上传用户数据至第三方服务器。
3. 账号密码仅保存在用户设备本地（应用私有目录），不会外传；请勿在他人设备上勾选「记住账号密码」。
4. 请合理使用，遵守学校网络与信息系统管理规定，**不得用于爬取、批量导出或商业用途**。
5. 使用本软件产生的任何后果由使用者自行承担。

---

## License

[MIT](LICENSE)
