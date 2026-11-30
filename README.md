# PiRemote

局域网远程电源控制 App（Android，Kotlin + Jetpack Compose + Material 3）。

打开即见控制台：一眼看到主机在线状态，一键 **唤醒**（WoL Magic Packet）或一键 **挂起**（SSH 执行 `systemctl suspend`）。

## 功能

- **在线状态探测**：每 3 秒 TCP 探测 `主机 IP:探测端口`（默认 SSH 22），绿点在线 / 红点离线
- **唤醒电脑**：发送 WoL Magic Packet（UDP 广播，可配 MAC / 广播地址 / 端口），自动每 2 秒轮询等待上线（最长 45 秒）
- **挂起电脑**：通过 SSH（密码或 OpenSSH 私钥）执行挂起命令，带二次确认
- **设置页**：主机、显示 / 挖孔屏适配、WoL、SSH（含连接测试）
- **挖孔屏适配**（OPPO Reno 7 等挖孔机验证）：
  - 沉浸真全屏 + 挖孔安全留白（默认）
  - 彻底无遮挡穿透全屏
  - 保留透明状态栏
- 保持屏幕常亮、深色 / 浅色跟随系统

## 构建（GitHub Actions 云端）

```bash
git push origin main
```

- Workflow：`.github/workflows/build-apk.yml`（JDK 17 + Gradle 8.9）
- 产物：Actions 工件 `PiRemote-debug` 中的 `app-debug.apk`
- 本地下载：`gh run download <run-id> --pattern PiRemote-debug --dir dist/`

## 技术栈

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9
- Jetpack Compose BOM 2024.12.01 + Material 3
- `com.github.mwiede:jsch:2.28.8`（SSH，支持 ed25519 / rsa-sha2）
- minSdk 26 / targetSdk 35

## 项目结构

```
app/src/main/java/com/kpa/piremote/
├── PiRemoteApp.kt            # Application：配置仓库
├── MainActivity.kt           # 全屏/挖孔/状态栏统一控制
├── config/
│   ├── AppConfig.kt          # 配置模型（主机/WoL/SSH/显示）
│   └── AppConfigRepository.kt
├── net/
│   ├── WakeOnLan.kt          # WoL Magic Packet 发送
│   ├── HostProbe.kt          # TCP 端口探测
│   └── SshSuspend.kt         # SSH 执行挂起命令
└── ui/
    ├── PiRemoteRoot.kt       # 主控制台页面
    ├── SettingsScreen.kt     # 设置页
    └── theme/Theme.kt
```

## 默认值

- 主机 IP `192.168.2.13`，探测端口 `22`
- WoL UDP 端口 `9`，广播地址留空自动按主机 IP 同网段 `.255` 推算
- 挂起命令 `systemctl suspend`
