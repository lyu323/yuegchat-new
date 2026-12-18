# YUegChat 全新源码工程

**不是重打包，不是 dex 补丁**：用反编译取回的 37 个自有 Java 源码（核心 + UI 全部）
重新搭建的 Gradle 工程，从源码编译出全新 APK。

## 组成
- `app/src/main/java/`：37 个业务源码（IM / 朋友圈 / 插件 / Shizuku 终端 / 数据库 / 工具）
  - `activities/HomeActivity.java` 63KB 是全部 UI 构建代码，界面由 Java 代码绘制
- `app/src/main/res/`：从原包取回的自有资源（主题、颜色、图标、动画、菜单、插件列表布局）
- 依赖由 Gradle 引入 AndroidX / Material，不再携带 1275 个第三方反编译文件

## 与旧版的关系
- 包名 `com.yuegchat.app`、签名密钥与历版一致 → 可直接覆盖安装
- 功能与界面与原版一致；邮箱注册/验证码/远程后端/域名注册关闭，本地访客身份
- 启动异常改为显示堆栈而非静默退出

## 构建
`gradle assembleRelease`（AGP 8.1.4 / Gradle 8.2 / JDK17 / compileSdk 34）
CI 自动编译并提交 `YUegChat-全新版.apk`。


## 1.0.2-ui（UI 全面优化版）
- 新增统一设计系统 `ui/UiKit.java` 与中文设置中心 `ui/SettingsActivity.java`
- 字号四档、动效/沉浸式开关、通知权限申请、诊断页与崩溃日志查看
- 主界面/聊天页视觉精修、渐变强调线、选中态、双击返回、回车发送
- `App` 全局崩溃捕获写 `yueg_crash.txt`
- 底线不变：不联网、本地免注册、同证书覆盖安装
- 详见 `docs/UI优化说明.md`（交付包内）
