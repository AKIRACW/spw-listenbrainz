# SPW ListenBrainz Scrobbler

Salt Player for Windows（椒盐音乐桌面版，SPW）Workshop 插件：读取当前播放曲目，向 ListenBrainz 提交 `playing_now` 状态和听歌记录（scrobble）。

## 功能

- 切歌后向 ListenBrainz 发送正在播放状态（可关闭）
- 播放达到门槛后提交完整听歌记录
- 支持在插件配置页填写、保存和测试 ListenBrainz User Token
- 所有网络请求在插件后台单线程执行，不阻塞播放线程
- 不引入第三方网络或 JSON 库，使用 JDK `HttpURLConnection` 和手写 JSON

## 目录结构

```text
spw-listenbrainz-plugin/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── src/main/kotlin/com/azzz/spw/listenbrainz/
│   ├── MainPlugin.kt              # 插件主类与生命周期
│   ├── PlaybackScrobbleExtension.kt # 播放状态扩展点
│   ├── ScrobbleController.kt       # 曲目跟踪、门槛判断、配置读取
│   └── ListenBrainzClient.kt       # ListenBrainz HTTP API 客户端
└── src/main/resources/
    └── preference_config.json      # SPW 插件配置界面定义
```

## 开发环境

- JDK 25 或更高版本（SPW Workshop API `0.1.0-dev22` 使用 Java 25 / Kotlin 2.4.20 编译）
- Kotlin 2.4.20（由 Gradle 插件版本管理）
- SPW v1.19 或更高版本

## 构建

在插件项目根目录执行：

Windows PowerShell：

```powershell
.\gradlew.bat plugin
```

Linux / macOS：

```sh
./gradlew plugin
```

构建产物位于：

```text
build/libs/plugin-com.azzz.spw.listenbrainz-1.0.1.spmod
```

## 安装与配置

1. 在 SPW 的创意工坊中选择本地导入，加载生成的 `.spmod` 文件。
2. 启用插件；授权 `library-read`（读取当前曲目元数据所必需）。
3. 打开插件配置页：
   - 在 ListenBrainz [Settings](https://listenbrainz.org/settings/) 获取 User Token。
   - 将 Token 粘贴到 **User Token** 输入框。
   - 点击 **测试 Token**，确认返回校验成功。
4. 开始播放音乐；达到记录门槛后，记录会出现在 ListenBrainz 的 Listening History 中。

## 同步规则

| 事件 | 提交类型 | 说明 |
|---|---|---|
| 曲目开始播放 | `playing_now` | 可在配置中关闭；不带 `listened_at` |
| 播放达到门槛 | `single` | 记录曲目开始时间 `listened_at` |
| 曲目自然结束 | `single` | 已播完的曲目按完整记录提交 |

默认门槛：播放到曲长 50%，或播放满 4 分钟，二者取较早者。门槛比例可在配置页调整。

提交的曲目元数据：

- `artist_name`：SPW 曲目艺术家字段
- `track_name`：曲目标题
- `release_name`：专辑名
- `additional_info.duration`：曲目时长（秒）
- `additional_info.music_service_name`：`Salt Player`
- `additional_info.submission_client`：`spw-listenbrainz`

## 配置项

| Key | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `enabled` | switch | `true` | 是否启用同步 |
| `token` | edittext | `""` | ListenBrainz User Token，仅保存在本机插件配置中 |
| `playing_now` | switch | `true` | 是否上报正在播放状态 |
| `threshold_percent` | seekbar | `50.0` | 播放进度阈值，范围 0–100 |

## 权限与网络

- 插件声明权限：`LIBRARY_READ`，用于调用 `WorkshopApi.playback.getCurrentMediaItem()` 获取标题、艺术家、专辑和时长。
- 网络请求只访问 `https://api.listenbrainz.org`。
- Token 不会上传到其他服务。

## 当前限制

- 提交失败的记录暂存在内存中；SPW 退出后未持久化重试。后续可在配置目录增加 `pending.json` 队列。
- SPW 的 `MediaItem` 未提供 MusicBrainz ID，因此当前不提交 track/release/artist MBID。
- 多艺术家沿用 SPW 的 `/` 分隔字符串，整体作为 `artist_name` 提交。
- SPW Workshop API 目前标记为 experimental；未来宿主 API 变更时，可能需要按新版 API 调整回调或配置接口。

## 参考资料

- SPW Workshop API：<https://github.com/Moriafly/spw-workshop-api>
- SPW 开发文档：<https://saltplayer.com/workshop/getting-started>
- ListenBrainz API：<https://listenbrainz.readthedocs.io/en/latest/users/api/core.html>
