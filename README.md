# 微澜浏览器 · Luma Browser

**推荐给经常在 Android 手机上逛过客岛的 Gorkor 用户。** 微澜是一款独立开发的轻量浏览器，主要为[过客岛网页版](https://group.gorkor.com/)优化阅读体验。也可浏览其他 HTTPS 网站。

[下载 Android 安装包（预发布版）](https://github.com/qemlu/LumaBrowser/releases/download/v2.0.0-rc.17/Luma-2.0-RC.apk) · [版本记录](https://github.com/qemlu/LumaBrowser/releases) · [隐私政策与用户协议](PRIVACY.md) · [反馈问题](https://github.com/qemlu/LumaBrowser/issues)

## 逛过客岛时，微澜能帮上什么忙？

- **晚上看帖**　帖子、评论和引用内容使用深色配色。可跟随系统切换，也可手动选择日间或夜间模式。
- **看清最后一条评论**　在评论列表底部预留滚动空间，减少固定回复栏遮挡文字的情况。
- **打开就进岛**　默认首次启动显示浏览器首页。点过一次「过客岛」后，下次启动就会直接打开过客岛。

## 开始使用

需要 Android 8.0 及以上和系统 WebView。首次使用时，阅读用户协议和隐私政策，选择「同意并继续」，再点击首页的「过客岛」，按网站提示登录。点击导航栏标题可查看网址，点击齿轮可打开设置。

| 想做什么 | 操作 |
| --- | --- |
| 刷新网页 | 滚到顶部，下拉至圆形箭头完全出现后松手，或在菜单中点「刷新」 |
| 调整阅读体验 | 在「通用设置」中调整外观、网页字号和导航栏位置。可开启「自动隐藏导航栏」，默认关闭 |
| 每次从首页开始 | 在「启动时打开」中选择「首页」 |
| 回复评论 | 点「回复」进入编辑页，点输入区调出键盘，点「添加」提交。可在「过客岛设置」中关闭全屏回复 |

微澜与 Gorkor 没有隶属或官方合作关系。登录、内容发布和消息管理由网站提供。网页布局变化可能影响适配效果，请在刷新前保存未提交的内容。

## 从源码构建

当前版本为 **2.0.0-rc.17**。在 Windows 上安装 Python 3.10 或更高版本、JDK 17、Android SDK Platform 35 与 Build Tools 35.0.0。将 JDK 的 bin 目录加入 PATH，设置 ANDROID_HOME 指向 SDK 根目录。

在仓库根目录执行

```powershell
python build.py
```

脚本会在临时目录组装资源，首次构建在本机用户目录生成签名。自行构建的 APK 只能覆盖使用相同签名的安装包。请自行备份签名文件，勿将其提交到仓库。

输出文件为 `dist/Luma-2.0-RC.apk`，同目录提供 SHA-256 校验文件。

## 源码导览

- [应用代码](src/main/java/app/luma/browser) 管理网页导航、设置和回复编辑。
- [网页适配](src/main/assets) 处理阅读配色和手势操作。
- [应用声明](src/main/AndroidManifest.xml) 和 [图标资源](src/main/res/drawable) 位于同一源码目录。

反馈问题时请提供手机型号、Android 与 WebView 版本、复现步骤。请遮挡截图中的个人信息，勿上传登录凭证。
