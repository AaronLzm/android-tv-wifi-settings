# Android TV Wi-Fi 设置（com.aaron.gwset）

Android TV 上的 Wi-Fi 小工具：**扫描 / 选择 / 输密码连接 Wi-Fi**，以及 **静态 IP ↔ DHCP** 切换。

为飞利浦 Screeneo U5 投影仪（长虹代工，Android 9 / API 28）写的——那台机器的系统设置里没有 Wi-Fi 界面，
于是做了这个 app。

## 功能

**主界面（Wi-Fi 连接）**
- 状态行：`Wi-Fi 开 | <SSID> | IP x.x.x.x 网关 y.y.y.y`
- 三个按钮：**扫描** · **IP 设置** · **Wi-Fi 开关**
- 扫描列表：SSID + 信号强度（1–5）+ 加密/开放；已保存网络标 `[已保存]`
- 点已保存网络 → 直接重连
- 点新的加密网络 → 弹出密码对话框（输入框 + 取消/连接）
- 点开放网络 → 直接连接
- 全程遥控器 D-pad 可用（输入框上按方向键在字段间跳转，确定键呼出数字/文字键盘）

**IP 设置（第二级页面）**
- 四个字段自动预填当前值：IP 地址 / 前缀长度 / 网关 / DNS
- **应用静态 IP 并重启** —— 写入 STATIC 配置
- **改用 DHCP 并重启** —— 写回 DHCP
- 生效方式：修改后自动 `reboot`

## 工作原理

- **Wi-Fi 扫描 / 连接**：标准 `WifiManager` API
  （`startScan()` / `getScanResults()` / `addNetwork()` / `enableNetwork()` / `reconnect()` …）。
- **静态 IP / DHCP**：Android 9 没有公开 API 能设静态 IP，所以 app 通过 root 执行 `gwset.sh`：
  重写 `/data/misc/wifi/WifiConfigStore.xml` 里的 `<IpConfiguration>` 块，
  然后 `reboot` 让系统重新读取。
  （`svc wifi` 开关会回写覆盖配置文件，所以必须重启，不能靠重开 Wi-Fi。）
  app 调用的命令：
  ```
  su -c "sh /data/local/tmp/gwset.sh static <ip> <prefix> <gateway> <dns>"
  su -c "sh /data/local/tmp/gwset.sh dhcp"
  ```
  `gwset.sh` 会校验输入（IP 格式、前缀是数字），并把原文件备份到
  `/data/local/tmp/WifiConfigStore.xml.bak`；写完把文件修正为 `system:system 600`。

## 权限

普通权限（安装时自动授予）：
`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE`

危险权限（需手动授予，Android 9 上 `getScanResults()` / `getConfiguredNetworks()` 必须有定位权限）：

```bash
adb shell pm grant com.aaron.gwset android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.aaron.gwset android.permission.ACCESS_COARSE_LOCATION
adb shell settings put secure location_mode 3
adb shell settings put global wifi_scan_always_enabled 1
```

root：`su` 必须可用（只要 `su -c <cmd>` 能跑就行，不限 su 实现）。

## 安装

```bash
adb install gwset.apk
# 或
adb push gwset.apk /data/local/tmp/ && adb shell pm install -r /data/local/tmp/gwset.apk

adb push gwset.sh /data/local/tmp/gwset.sh
adb shell chmod 755 /data/local/tmp/gwset.sh
```

然后按上面的「权限」一节授权。app 名「Wi-Fi 设置」，包名 `com.aaron.gwset`。

## 构建（无 Gradle，纯命令行）

需要：
- JDK 17+（`javac` / `keytool`）
- Android SDK build-tools 28.0.3（`aapt2` / `d8` / `zipalign` / `apksigner`）
- platform-28 的 `android.jar`

```bash
ANDROID_JAR=/path/to/platforms/android-28/android.jar \
BUILD_TOOLS=/path/to/build-tools/28.0.3 \
./build.sh
# 产物: build/gwset.apk
```

`build.sh` 做的事：`aapt2 link` → `javac --release 8` → `d8` → 把 classes.dex 塞进 apk
→ `zipalign` → 用自动生成的 debug keystore 签名（`apksigner`）。

## 目录结构

```
AndroidManifest.xml           两个 Activity，权限声明
src/com/aaron/gwset/
  MainActivity.java           Wi-Fi 连接主页（扫描/连接/开关）
  StaticIpActivity.java       IP 设置（静态 / DHCP）
gwset.sh                      改 WifiConfigStore.xml 的 root 脚本（static / dhcp 两种模式）
build.sh                      命令行打包脚本
```

## 注意事项

- 静态 IP 的写法只适用于 **Android 9（API 28）** 的 `WifiConfigStore.xml` 格式；
  Android 10+ 的 Wi-Fi 配置存储方式不同，不适用。
- 改 IP 配置后设备会**重启**。
- 需要 root 的只有「IP 设置」页面；Wi-Fi 扫描/连接部分不需要 root。
- 本仓库不包含任何签名密钥（build.sh 每次本地生成临时 debug keystore）。

## License

MIT
