# PiRemote

个人内网远程办公 App：无地址栏全屏 WebView 容器 + 局域网 MAC 唤醒（WoL）+ SSH 远程挂起。
为 **OPPO Reno 7 5G（挖孔屏 / ColorOS）** 专门做了全屏与状态栏适配。

默认配置已预填：`http://192.168.2.13:30141`，改地址只需进 App 设置页。

## 功能

- **全屏 WebView**：无浏览器地址栏、无原生标题栏；支持 JS / WebSocket / DOM Storage / 文件上传 / 下载
- **智能离线页**：主机休眠时不再看到浏览器报错，毛玻璃卡片提供「一键唤醒电脑」
  （发 Magic Packet → 每 2 秒轮询端口，45 秒内上线自动进网页）
- **WoL 唤醒**：MAC 广播 Magic Packet，支持 `AA:BB:CC:DD:EE:FF` 等多种格式，广播地址可自动按 Web 主机同网段 `.255` 推算
- **SSH 挂起**：`com.github.mwiede:jsch`（支持 ed25519 / rsa-sha2），密码或私钥认证，
  默认命令 `systemctl suspend`，带二次确认与「测试 SSH 连接」
- **悬浮控制球**：可拖动、贴边吸附、记住位置、3 秒闲置淡化；点开底部抽屉
  （在线状态 / 唤醒 / 挂起 / 刷新 / 后退 / 前进 / 全屏模式 / 常亮 / 首页 / 设置）
- **3 种挖孔屏模式**（设置页即时生效）：
  - A 沉浸真全屏 + 顶部挖孔安全留白（默认）
  - B 彻底无遮挡穿透全屏
  - C 无地址栏 + 保留透明状态栏

## 构建（GitHub Actions）

推送 `main` / `master` 或手动触发 `Build APK` workflow，产物在
**Actions → Build APK → Artifacts → PiRemote-debug**，下载 `PiRemote-debug.apk` 直接安装（debug 包免签名配置）。

## 首次配置（手机 + 电脑两端）

### 手机端

1. 安装 APK，打开即进入预填的 Web 地址。
2. 点右侧悬浮球 → 「设置」：
   - **网页地址**：确认/修改 `http://IP:端口`，保存。
   - **显示与挖孔屏适配**：默认 A 模式即可；若顶部仍有黑边，切到 C 模式试试，
     或去手机 设置 → 显示与亮度 → 屏幕显示 → 前置摄像头显示区域 → 找到 PiRemote → 选「显示前置摄像头」。
   - **局域网唤醒 (WoL)**：填电脑网卡 MAC（`ip link` 查看），广播地址留空即自动 `同网段.255`。
   - **SSH 挂起设置**：填用户名 + 密码（或私钥），点「测试 SSH 连接」验证。

### 电脑端（Linux，SSH 免密挂起）

普通用户远程执行 `systemctl suspend` 常因缺少桌面 polkit 会话被拒，提前执行：

```bash
sudo visudo -f /etc/sudoers.d/remote-suspend
```

写入（替换成你的用户名）：

```
kpa ALL=(ALL) NOPASSWD: /usr/bin/systemctl suspend
```

然后在 App 的挂起命令里填 `sudo -n systemctl suspend`。

### WoL 前置条件

电脑 BIOS/UEFI 需开启 Wake-on-LAN / “来电开机 (ErP/EuP)”，网卡驱动需支持；
手机与电脑须在同一局域网（或手机连电脑所在 Wi-Fi）。

## 技术栈

Kotlin 2.0.21 · Compose BOM 2024.12.01 · Material 3 · AGP 8.7.3 · Gradle 8.9 · JDK 17
`minSdk 26` / `targetSdk 35` · `com.github.mwiede:jsch:2.28.8`

## 项目结构

```
app/src/main/java/com/kpa/piremote/
├── PiRemoteApp.kt                 # Application：持有配置仓库
├── MainActivity.kt                # Edge-to-Edge / 挖孔 / 状态栏 / IME insets 统一控制
├── config/
│   ├── AppConfig.kt               # 配置模型（含 URL 解析、生效广播地址推算）
│   └── AppConfigRepository.kt     # SharedPreferences + StateFlow
├── net/
│   ├── WakeOnLan.kt               # Magic Packet（UDP 广播，连发 3 次）
│   ├── HostProbe.kt               # TCP 端口探测
│   └── SshSuspend.kt              # jsch 执行 / 测试连接（容忍挂起导致的断连）
└── ui/
    ├── PiRemoteRoot.kt            # 根布局与状态编排
    ├── WebEngine.kt               # WebView 能力 + 文件上传/下载桥
    ├── FloatingPill.kt            # 可拖动边缘悬浮球
    ├── ControlSheet.kt            # 底部快捷控制抽屉
    ├── OfflineCard.kt             # 主机离线卡片 + 唤醒轮询展示
    ├── SettingsScreen.kt          # 分组卡片式设置页
    └── theme/Theme.kt             # Material 3 配色
```
