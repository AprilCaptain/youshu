# 隐私、安全与 APK 审计

## 发布检查
签名包为 cn.youshu.local 0.1.0（内部版本号 3）。检查覆盖 [Gradle 合并清单](../release/merged.xml)、[APK 二进制清单转储](../release/manifest.txt)、[权限](../release/permissions.txt)、[签名](../release/signature.txt) 和 [运行依赖](../release/dependencies.txt)。

- 系统权限仅 android.permission.USE_BIOMETRIC。AndroidX 声明的 cn.youshu.local.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION 是应用自身的签名权限，用于限制动态接收器。
- 合并清单与 APK 均无 INTERNET、全盘文件访问或外部存储读写权限。发布包无 debuggable 标志。无广告、账号、遥测、崩溃上传或远程服务客户端。AndroidX Startup 初始化 EmojiCompat、生命周期和配置文件安装器。ProfileInstallReceiver 受系统 DUMP 权限保护。
- allowBackup 与 fullBackupContent 均为 false。Android 12 以上通过 dataExtractionRules 排除云备份和设备迁移的根目录、数据库、文件、偏好和外部应用目录。厂商迁移工具可能有额外行为，不能保证任何系统都无法复制文件。参阅 [Android 备份说明](https://developer.android.com/identity/data/autobackup)。
- 生产代码未接入日志框架，未记录账单正文、金额或密码。测试仅记录批量读取耗时。应用不能保证第三方输入法、系统文件提供方和设备诊断工具的行为。

## 检查更新
用户确认后，通过 ACTION_VIEW 交由浏览器或系统注册的链接处理应用打开固定的 GitHub 最新发布页。不附加任何账单、设备标识或版本参数，不启用网络权限、安装权限、后台任务或自动下载。外部应用的网络请求受其隐私政策约束。用户自行下载并经系统安装器核验。

## 本地威胁边界
数据位于应用私有 SQLite。锁开启后使用系统强生物识别或设备凭据，冷启动和进入后台后返回均要求身份验证。启用时设置 FLAG_SECURE 限制截屏。取消后保留锁定页。应用锁不会加密数据库，也不能抵挡 root、已受控系统或物理取证。更换或移除锁屏等情况可能暂时无法验证，请先关闭应用锁并做好备份。

本版未使用 Keystore 加密数据库。设备密钥在卸载、重置或凭据变更后可能不可用，当前未验证密钥轮换、数据库迁移与灾难恢复全链路。未来单独评估。应用私有安全副本同样没有单独加密。

## 用户主动导出
- CSV 使用 UTF-8 BOM、CRLF、字段加引号、内嵌引号双写，并在可疑公式前加单引号。CSV 为明文，不能用作恢复文件。系统文件选择器可显示第三方云盘，请自行选择本地位置。
- 加密备份使用平台 PBKDF2-HMAC-SHA256，600000 次、随机 128 位盐、256 位密钥。AES-GCM 每次独立生成 96 位 nonce，认证标签 128 位，头部也参与认证。密码只在进程中用于派生，不写入偏好、文件或日志。密码控件掩码显示。JVM 内存不承诺物理擦除。参阅 [Android 密码学建议](https://developer.android.com/privacy-and-security/cryptography) 和 [OWASP 密码派生参数](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)。
- 先在内存校验文件和密码，再显示摘要。用户确认后，同一事务中生成前一账本快照、替换分类与账单并更新主题和默认填充设置。写入失败整体回滚。无明文临时文件。若外部提供方写文件失败，用户选择的目标可能是空文件或残缺文件，请新建文件并保留旧备份。
