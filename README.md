# 鸡你太美 🏀

一个 Android 桌面音效按钮。内置 18 秒原曲片段，点图标就能播放，连点可叠加。支持 Android 10 及以上，使用 Java 和 Android 系统 API，无广告，无联网权限。

## 下载与安装

**[⬇ 直接下载 Android 安装包（APK）](https://github.com/rana1145141214-cmd/-jinitaimei/releases/latest/download/JiNiTaiMei.apk)** · [版本说明与校验值](https://github.com/rana1145141214-cmd/-jinitaimei/releases/latest)

支持 Android 10 及以上。用手机浏览器下载后，打开 `JiNiTaiMei.apk` 安装即可。若没有自动下载，请在版本页面展开 **Assets**，选择以 `.apk` 结尾的文件。

公开测试版使用篮球图标，首次打开直接播放，无需选歌或联网。安装包使用临时签名，若提示签名冲突，请先确认旧版设置可以清除，再卸载旧测试版重新安装。

## 怎么玩

1. 点击图标播放内置片段。长按图标进入「换歌与停止」，可自行选歌或切回内置片段。
2. 再点桌面图标，从头播放最多 18 秒。短音频播完即停。
3. 连点可叠加，最多同时播放 8 层。第 9 次会替换最早的一层。层数越多，每层音量越低。
4. 长按桌面图标，选择「换歌与停止」更换音乐或停止全部播放。允许通知后也能从通知栏停止。部分启动器不显示快捷方式，可在系统设置中开启通知。

应用在本机保存所选文件的 URI 和读取授权。移动、删除文件或撤销授权后，可能需要重新选择。使用系统文件选择器时，云端文件由对应的文件提供程序读取。

## 构建

公开版包名为 `app.jini.sound`。这是按原有交互重新编写的开源实现，使用自绘篮球图标。内置的 18 秒音乐片段不属于 MIT 授权范围，音乐权利归原权利人所有。

### Android Studio 或 Gradle

用 JDK 17 和 Android SDK 35 打开项目根目录，或在终端运行：

```sh
./gradlew :app:assembleDebug
```

Windows 使用 `gradlew.bat :app:assembleDebug`。产物在 `app/build/outputs/apk/debug/app-debug.apk`。首次构建需要下载 Gradle 和 Android Gradle Plugin。

### Linux 本地构建

安装 JDK 17、zip、Android SDK Platform 35 和 Build Tools 35.0.0，设置好 ANDROID_HOME，然后运行：

```sh
bash build-sdk.sh
```

脚本只构建公开版，输出 `out/JiNiTaiMei-debug.apk` 并验证签名。GitHub Actions 使用相同脚本，可在成功的 Android build 运行页下载调试包。每次全新 CI 构建使用临时调试签名，可能无法覆盖安装。正式发布时请自行管理稳定的签名密钥。

## 仅在本地打包自己的素材

使用 Gradle 构建时，可以添加以下任一文件。请使用自己有权使用的素材。

| 本地文件 | 用途 |
| --- | --- |
| `app/src/main/res/raw/clip.m4a` | 内置片段。首次点图标直接播放，建议预先裁切到 18 秒内并淡出。长按可切回内置片段。 |
| `app/local-res/drawable/photo.png` | 正方形桌面图标，建议主体居中。 |

音频文件已纳入版本控制，本地替换后请勿提交私人素材。不要把含私人素材的安装包提交到公共仓库。MIT 许可证适用于本项目代码和原创图标，Gradle Wrapper 沿用其 Apache 2.0 许可证。

## 手动验收

- 全新安装后点图标，应直接播放 18 秒，结尾淡出。
- 连点九次，检查通知最多显示八层。点击停止后，所有声音和通知应消失。
- 删除选中的文件，再次启动应提示重新选歌。长按图标可恢复设置。
- 不授予通知权限时，仍可通过桌面快捷方式停止。
