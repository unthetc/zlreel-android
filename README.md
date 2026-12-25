# zlreel-android

找事 App 组件库 · [github.com/unthetc/zlreel-android](https://github.com/unthetc/zlreel-android)

下载找事 App：[官网](https://quzhaoshi.com/) · [应用宝](https://a.app.qq.com/o/simple.jsp?pkgname=com.guairongyi.zs) · [华为应用市场](https://appgallery.huawei.com/app/detail?id=com.guairongyi.zs) · [华为下载](https://url.cloud.huawei.com/AI61su9Lgc) · [小米应用商店](https://app.xiaomi.com/details?id=com.guairongyi.zs) · [OPPO 软件商店](https://m.malink.cn/s/JRZR3u) · [vivo 应用商店](https://m.malink.cn/s/JRZR3u)

Kotlin 全屏竖滑视频组件，可独立 sample。模块划分与门面风格同选图库。

- **引擎**：Media3 ExoPlayer（池化，默认当前+上下邻页共 3）
- **列表**：`RecyclerView` + `PagerSnapHelper`（一屏一条、松手吸附）
- **播放**：选中页播放；邻页 `prepare` 预载；`TextureView` + `RESIZE_MODE_FIT`（等比完整可见，可有黑边）
- **进度**：底部可拖/点 seek；拖动时短暂显示 `00:30/1:33`，松手即藏
- **禁止**：业务模型进库、JiaoZi

License: [Apache-2.0](LICENSE) · 图标署名见 [NOTICE](NOTICE)

## Modules

| Module | Role |
|--------|------|
| `zlvideoreel` | Library AAR |
| `sample` | Standalone demo（开眼公开 feed 仅演示片源） |

Open this directory in Android Studio and run `:sample`.

## Public API

```kotlin
ZLVideoReel.open(
  activity,
  items = listOf(
    ZLVideoReelItem(
      id = "1",
      videoUrl = "https://…/a.mp4",
      posterUrl = "https://…/cover.jpg",
      authorName = "@demo",
      caption = "hello",
      likeCount = 12,
      commentCount = 3,
      shareCount = 1,
    ),
  ),
  startIndex = 0,
  config = ZLVideoReelConfiguration.default(),
  callbacks = object : ZLVideoReelCallbacks {
    override fun onLoadMore(requestId: String) {
      ZLVideoReel.append(requestId, more)
    }
    override fun onLikeClick(item: ZLVideoReelItem) { }
    override fun onCommentClick(item: ZLVideoReelItem) { }
    override fun onShareClick(item: ZLVideoReelItem) { }
  },
)
```

Config knobs: `ZLVideoReelConfiguration` + `ZLVideoReelUIConfiguration`
（池大小、循环、自动播、主题色、赞/文案/进度/loading 开关）。

## Host integration

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

// module build.gradle.kts
implementation("com.github.unthetc:zlreel-android:0.1.0")
```

Map your domain models → `ZLVideoReelItem` in the app layer; keep network / feed / auth out of this library.

## Sample media

Sample **demo only** uses Kaiyan public APIs:

- `/api/v4/rankList/videos?strategy=weekly`
- fallback `/api/v2/feed` via `nextPageUrl`

Library code does **not** depend on Kaiyan.

## Build

```bash
cd zlreel-android
./gradlew :zlvideoreel:assembleDebug :sample:assembleDebug
```
