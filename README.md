# 弹幕伴侣 · 手机版（Android 手机 / 平板）

给 Android 手机、平板上的播放器加一层弹幕。**VidHub 精确适配**，其它播放器（Kodi / Plex / Emby / MX / 系统播放器…）走通用模式：从无障碍节点树里认片名和进度。

不注入播放器、不 hook、不改播放器的 APK —— 只读界面上已经显示的文字，把弹幕画在自己一层透明窗口上。

> 📺 **找电视版？** TV 版（遥控器上键唤控制栏）在另一个仓库：[Filey-Aaron/danmaku-tv](https://github.com/Filey-Aaron/danmaku-tv)。本仓库专为手机 / 平板适配。

## 手机版特有功能

- **下拉快捷开关**：通知栏下拉，点「弹幕」磁贴即时开/关；**长按磁贴**直达设置页
- **触屏唤控制栏**：读不到进度时自动点一下播放画面（需 root 授权）；无 root 手动点一下即可
- **弹幕层全宽 + 横竖屏自适应**：竖屏转横屏、分屏、折叠屏展开都会自动把弹幕层铺满
- 片名 ID 兼容手机版（`play_item_title`）与电视版（`play_item_title_top`）
- 最低 Android 8.0（API 26），覆盖所有在役设备

通用特性：

- 播放页正常出弹幕，顶部固定弹幕也支持
- 暂停弹幕一起停，拖动会重建当前窗口（不会把攒下的弹幕一口气倒出来）
- 退出播放页立即隐藏，列表页/详情页不会乱弹
- 数据源接自己搭的 [danmu_api](https://github.com/huangxd-/danmu_api)，不依赖别人的公共实例

**[⬇ 下载 APK（最新版）](https://github.com/Filey-Aaron/danmaku-phone/releases/latest)** · 需要 Android 8.0+

---

## 快速开始

1. 从 [Releases](https://github.com/Filey-Aaron/danmaku-phone/releases/latest) 下载最新版 APK 安装
2. 打开应用，按提示开启「无障碍服务」和「显示在其他应用上层」（悬浮窗）权限
3. 在设置页填上弹幕接口地址（填自建 danmu_api 根地址，开了 token 就填 TOKEN，否则留空），选「内置测试源」可先验证效果
4. 全屏播放 VidHub 视频即可看到弹幕

设置页入口：下拉通知栏，**长按「弹幕」磁贴**进入。

```bash
# 也可以 adb 安装
adb install -r danmu-tv-1.2.4-phone.apk
# 悬浮窗权限（一般界面里点授权即可，adb 兜底）
adb shell appops set tv.yaohui.danmu SYSTEM_ALERT_WINDOW allow
```

## 下拉开关怎么用

下拉通知栏 → 编辑磁贴，把「弹幕」拖进快捷面板。之后：

- **点一下**：切换弹幕显示/隐藏（副标题会显示当前状态）
- **长按**：进入设置页

## 为什么不用 Xposed

实测过，走不通：

| 方案 | 结果 |
|---|---|
| 读系统 MediaSession | VidHub 播放视频时根本不注册会话 |
| Xposed hook `libvlc.MediaPlayer.getTime()` | hook 能挂上，进程 0.2 秒后被杀 |
| 只注入模块、一条 hook 都不挂 | **照样被杀** |

结论：VidHub 有反注入检测。改成「读界面上已有的文字」这条路：没有注入、没有 hook、不碰播放器进程。

## 它怎么工作

```
播放器界面（控制栏可见时）
   ├─ 片名文本        → "黑帮领地 第1季 第5集 - 朋友的葬礼"
   ├─ 当前时间 / 总时长 → 02:07 / 38:25
              ↓  无障碍服务每 300ms 读一次（能读到就读）
        Timeline（锚点 + 推算 + 长窗口倍速估计）
              ↓
        OverlayView（透明窗，TYPE_APPLICATION_OVERLAY，全宽）
              ↓
        弹幕按媒体时间滚动；暂停/拖动自动跟随
```

关键设计：

- **锚点 + 推算**：控制栏出现时读真实进度重新锚定；控制栏收起后按 `位置 = 锚点 + 经过时间 × 倍速` 推算。
- **不抖的时间轴**：播放器只给到「秒」，推算值在合理区间内不动它；倍速用 ≥6 秒长窗口估计。
- **暂停判定**：读系统音频状态（`AudioManager.isMusicActive()`）。
- **屏幕尺寸全动态**：用 `getRealMetrics` 取当前方向真实尺寸，尺寸变化（转屏/分屏/折叠）时自动把弹幕层重新铺满。
- **性能**：悬浮窗只覆盖顶部弹幕区，字形位图后台预渲染并 LRU 缓存，节点/包名/音频查询全在后台线程。

### 通用播放器模式

VidHub 之外的播放器没有固定控件 id，只看节点树里"文本长什么样"：

```
窗口：取当前活动 / 最上层的全屏窗口
节点：整棵树扫一遍（最多 420 个节点）
  ├─ 成对时间 "12:34 / 45:00"  → 当前进度 / 总时长
  ├─ 两个独立的时间文本        → 小的当进度，大的当总时长
  └─ 顶部区域、不像按钮的文本  → 片名
```

判定「在放视频」要求：全屏 + 有声音，或读到时长 ≥ 1 分钟的进度条。认错了可在设置页「排除应用」里填包名。

### 断线自动恢复

| 场景 | 行为 |
|---|---|
| 会话重启 | 用记住的片名/季集立刻恢复，不等控制栏 |
| 同一集再进 | 命中内存缓存，不再请求服务器 |
| 进度 | 断线时位置存盘，回来按墙钟接上；暂停中则停在原位 |
| 完全没有进度可用 | 不乱放弹幕，清掉上一集残留内容；手动点一下屏幕即可（见下） |
| 拉取失败 | 15 秒后重试，最多两次，带指数退避 |
| 悬浮窗被系统回收 | 1.5 秒巡检 + DetachListener 自动重建 |

## 数据源

设置页「弹幕源」区：接口地址 / TOKEN / 切换数据源 / 保存并重载 / 测试连接。

- **内置测试源**：本地随机生成，用于验证渲染与同步（默认）。
- **弹幕API**：对接自建 danmu_api，兼容弹弹play v2 规范。流程：`/api/v2/search/episodes?anime=<片名>` → 按集号挑 episodeId → `/api/v2/comment/<id>?format=json&withRelated=true`。

自己搭一个（任意有 Docker 的机器）：

```bash
docker run -d --restart unless-stopped --name danmu-api -p 9321:9321 \
  -v /你的路径/danmu-api/config:/app/config \
  -e TOKEN=87654321 \
  --log-opt max-size=10m --log-opt max-file=3 \
  logvar/danmu-api:latest
```

把挂载出来的 `config/.env` 里 `RATE_LIMIT_MAX_REQUESTS` 改成 `0`（默认 3 次/分钟，切集稍快就 429），重启容器。设置页里接口地址填 `http://<那台机器的IP>:9321`，TOKEN 填上面 `-e TOKEN=` 的值。

## 无 Root 用法

**不需要 root 也能正常用弹幕。** 这个方案里 root 只负责一件事：自动点一下屏幕把播放器控制栏唤出来。其余功能（悬浮窗、读片名、读进度、画弹幕）都不依赖 root。

- **每集开播时手动点一下播放画面**，控制栏弹出、读到片名和真实进度，弹幕自动对上时间；随后控制栏收起也没关系，这一集不用再点。
- 控制栏本来就常驻、或播放器通过 MediaSession 直接给进度的，连点都不用。
- 给了 root 并授权本应用：全自动，不用手动点。
- **画面上不会显示任何提示文字**（"点一下屏幕"之类的说明只在设置页和本文档里）。

## 已知限制

1. **播放进度只在控制栏可见时才读得到**。没 root 时手动点一下屏幕即可；有 root 会自动点。画面上不显示提示文字。
2. 分屏/小窗下弹幕层按整屏铺，可能盖到旁边窗口；看片用全屏即可。
3. 判断播放/暂停依赖系统音频状态；无音轨的片源可能被误判成暂停。
4. 弹幕轨道从上往下填，条数少时会集中在画面上部。
5. 通用模式是猜的：片名是图片、或从头到尾不显示进度条的播放器会识别失败。
6. 部分系统开机会把第三方无障碍服务摘掉；给 root 后可用 `tools/95-danmu-a11y.sh` 做开机自恢复。
7. 仅在 Android 17（小米 17 Pro）和 Android 9 电视上验证过；其他机型请用设置页「识别记录」自查。

## 构建

不依赖 Gradle，手工链路（JDK 17 + Android SDK build-tools 34）：

```bash
# 若环境变量 ANDROID_HOME 指向了错误的 SDK，显式覆盖
ANDROID_SDK_ROOT=/path/to/sdk ANDROID_HOME= bash build.sh
```

依次跑 javac → d8 → aapt2 compile/link → 塞 classes.dex → zipalign → apksigner。第一次构建会自动生成 `keys/mod.jks`（密码 `android`，仅本地安装用，已 gitignore，不会进仓库）。

工程结构：

```
src/tv/yaohui/danmu/
├── DanmuA11yService.java   核心：盯播放器窗口、读节点、管悬浮层、触屏唤控制栏、屏幕自适应
├── DanmuTileService.java   下拉 Quick Settings 开关（点击切换 / 长按进设置）
├── PlayerProbe.java        通用播放器识别（扫节点树猜片名/进度）
├── Timeline.java           位置估计（锚点 + 推算 + 暂停/拖动判定）
├── OverlayView.java        弹幕渲染（轨道、速度、透明度、顶部弹幕、字形预渲染）
├── DanmuApiSource.java     弹弹play v2 接口客户端（缓存 / 负缓存 / 退避重试）
├── DanmakuSource.java      数据源接口
├── MockSource.java         内置测试源
├── TitleParser.java        标题 → 片名/季/集
├── DanmuConfig.java        配置读写
└── SettingsActivity.java   设置页
tools/95-danmu-a11y.sh      root 开机自恢复无障碍绑定
```

## 隐私

- 只读取播放器界面上的文字（片名、两个时间），不读其他应用、不读屏幕内容、不上传任何数据。
- 唯一的外发请求是「用片名去你自己填的弹幕接口查弹幕」，只发往设置里填的地址。

## 许可

MIT。弹幕内容来自第三方接口，版权归原作者，仅供个人观看使用。
