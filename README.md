# 有数 YouShu

离线人民币记账应用。支持 Android 11 及以上版本，默认简体中文。

[GitHub 发布页](https://github.com/AprilCaptain/youshu/releases) · [下载 v0.1.0 APK](https://github.com/AprilCaptain/youshu/releases/download/v0.1.0/YouShu-0.1.0-build3.apk) · [校验文件](release/YouShu-0.1.0-build3.apk.sha256) · [安装和升级](docs/release-guide.md) · [验收记录](docs/testing.md)

| 记账 | 月度统计 | 深色 |
| --- | --- | --- |
| ![](screenshots/38-balance.png) | ![](screenshots/08-month.png) | ![](screenshots/40-night-balance.png) |

截图中的交易仅来自模拟器测试。新安装的正式包中只有默认分类。

## 使用
- 直接输入金额，选用途或来源，按需补记历史日期。提交成功后留在记账页，沿用本次打开期间选择的日期。点表单的「日期」切换或回到今天。
- 开启「设置 → 默认填充分类」后，新账单按支出或收入分别使用首个已启用分类。调整分类排序即可改变默认值，手动选择只用于当前一笔。
- 保存下方的累计结余汇总整个账本，不跟随统计筛选变化。轻触即可查看累计收入和支出。
- 在「统计」里按日、周、月、年查看收支。点日期标题跳转，点柱形查看当期数额，再点「查看」下钻。点分类限制明细。周、月、年默认收起分组，点分组行查看或收起该组账单。
- 两页右上角进入设置。支持分类排序和停用、CSV、密码加密备份、覆盖恢复、外观、系统应用锁。
- 文件均由用户主动选择位置。卸载前请先导出加密备份。CSV 仅用于阅读分析，不能恢复账本。

## 检查更新

设置 → 检查更新 → 打开 GitHub。使用浏览器核对最新 Release，下载 APK 并直接覆盖安装。应用本身没有网络权限，不在后台检查。安装前建议先做加密备份，切勿卸载旧版。

## 开发

使用 JDK 21、Android SDK Platform 35、Build Tools 34.0.0 和仓库内 Gradle 8.9 Wrapper。设置 ANDROID_HOME，或者在 local.properties 写入 sdk.dir。首次构建需要下载依赖。

```sh
./gradlew assembleDebug
./gradlew lintRelease assembleRelease
```

调试包为 cn.youshu.local.dev，与正式包隔离。测试仅使用专用模拟器。签名材料不在仓库，正式包的制作步骤见发布说明。

## 文档

[产品与交互](docs/product-design.md) · [视觉规范](docs/visual-design.md) · [架构](docs/architecture.md) · [隐私和 APK 审计](docs/privacy-security.md) · [测试](docs/testing.md) · [开发规范](AGENTS.md) · [变更](CHANGELOG.md)
