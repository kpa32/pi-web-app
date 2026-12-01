# PiRemote

局域网远程电源控制 App（Android，Kotlin + Jetpack Compose + Material 3）。

**单页面**：打开即见在线状态、[唤醒电脑]、[挂起电脑]，下方就是配置区（改动即时保存生效）。

## 功能

- **在线状态探测**：每 3 秒一次 —— 优先 ICMP ping（ROM 自带 ping 时），不可用则 TCP 端口探测（默认 22）
- **唤醒电脑**：WoL Magic Packet（UDP 9 端口），同一报文依次发往 `255.255.255.255`（受限广播）→ 子网广播（如 `192.168.2.255`）→ 目标主机 IP（单播兜底），每个地址 3 包，兼容不转发定向广播的 Wi-Fi 路由；自动每 2 秒轮询等待上线（最长 45 秒）
- **挂起电脑**：SSH 执行挂起命令，二次确认。默认命令 `sudo -S systemctl suspend`：polkit 禁止普通用户直接挂起，App 通过 SSH 通道把 SSH 密码写入命令 stdin 完成 sudo 认证（密码不出现在进程列表）
- **配置区**（页面底部，即时生效）：主机 IP / 探测端口 / 唤醒 MAC / WoL 广播地址 / SSH 用户 / SSH 密码 / 挂起命令
- **崩溃自动上报**：闪退时把完整堆栈 POST 到 `http://<主机>:18321/crash`，并保存到应用目录 `pi_remote_crash.log`
- 挖孔屏自适应（沉浸全屏 + 挖孔安全留白），深色/浅色跟随系统

## 预置默认值

- 主机 IP `192.168.2.13`，探测端口 `22`
- 唤醒 MAC `F0:2F:74:DA:28:5C`，WoL UDP 端口 `9`，广播留空自动同网段 `.255`
- SSH 用户 `kpa`（密码已预填），挂起命令 `sudo -S systemctl suspend`

## 构建（GitHub Actions 云端）

```bash
git push origin main
```

- Workflow：`.github/workflows/build-apk.yml`（JDK 17 + Gradle 8.9）
- 产物：Actions 工件 `PiRemote-debug` 中的 `app-debug.apk`
- Release：仓库 Releases 页面提供 `PiRemote-debug.apk` 直接下载

## 技术栈

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9
- Jetpack Compose BOM 2024.12.01 + Material 3
- `com.github.mwiede:jsch:2.28.8`（SSH）
- minSdk 26 / targetSdk 35

## 图标

Font Awesome Free 6.5.2 `desktop` 图标（CC BY 4.0，[fontawesome.com/icons/desktop](https://fontawesome.com/icons/desktop)）。
