# PiRemote

局域网远程电源控制 App（Android，Kotlin + Jetpack Compose + Material 3）。

打开即见控制台：一眼看到主机在线状态，一键 **唤醒**（WoL Magic Packet）或一键 **挂起**（SSH 执行 `systemctl suspend`）。

## 功能

- **在线状态探测**：每 3 秒一次 —— 优先 ICMP ping（ROM 自带 ping 时），不可用则 TCP 端口探测（默认 22），绿点在线 / 红点离线
- **唤醒电脑**：发送 WoL Magic Packet（UDP 广播，可配 MAC / 广播地址 / 端口），自动每 2 秒轮询等待上线（最长 45 秒）
- **挂起电脑**：通过 SSH（密码或 OpenSSH 私钥）执行挂起命令，带二次确认
- **设置页**：主机、显示 / 挖孔屏适配、WoL、SSH（含连接测试）
- **崩溃自动上报**：App 闪退时把完整堆栈 POST 到 `http://<主机>:18321/crash`，并保存到应用目录 `pi_remote_crash.log`
- **挖孔屏适配**（OPPO Reno 7 等挖孔机验证）：
  - 沉浸真全屏 + 挖孔安全留白（默认）
  - 彻底无遮挡穿透全屏
  - 保留透明状态栏
- 保持屏幕常亮、深色 / 浅色跟随系统

## 默认值

- 主机 IP `192.168.2.13`，探测端口 `22`
- WoL MAC `F0:2F:74:DA:28:5C`，UDP 端口 `9`，广播地址留空自动按主机 IP 同网段 `.255` 推算
- SSH 用户 `kpa`（密码已预填），挂起命令 `systemctl suspend`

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
├── PiRemoteApp.kt            # Application：配置仓库 + 崩溃上报
├── MainActivity.kt           # 全屏/挖孔/状态栏统一控制
├── config/
│   ├── AppConfig.kt          # 配置模型（主机/WoL/SSH/显示）
│   └── AppConfigRepository.kt
├── net/
│   ├── WakeOnLan.kt          # WoL Magic Packet 发送
│   ├── HostProbe.kt          # ping / TCP 存活探测
│   └── SshSuspend.kt         # SSH 执行挂起命令
└── ui/
    ├── PiRemoteRoot.kt       # 主控制台页面
    ├── SettingsScreen.kt     # 设置页
    └── theme/Theme.kt
```

## 图标

App 图标为 Font Awesome Free 6.5.2 的 `desktop` 图标（CC BY 4.0，[fontawesome.com/icons/desktop](https://fontawesome.com/icons/desktop)），白色置于深蓝底自适应图标上。
