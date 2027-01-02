# 车机版固化签名信息

> 本文件只记录**非敏感**的签名元信息。
> 密钥文件与密码严禁进入仓库，密码只通过环境变量或 GitHub Secrets 传递。

| 项目 | 值 |
|:--|:--|
| 密钥库类型 | JKS |
| 密钥算法 | RSA 4096 / SHA384withRSA |
| 别名 | `release` |
| 有效期 | 10000 天（约 27 年） |
| 证书 SHA-256 指纹 | `70:12:80:CC:03:28:00:67:F3:FC:97:46:E0:55:E0:DD:94:77:C1:7C:F0:94:6D:C7:78:23:0B:D9:5B:40:9A:76` |

## 本地密钥位置（随项目迁移，目录已被 .gitignore 排除，严禁入库）

- 主密钥：`signing\HalcyonCar-release.jks`（相对仓库根）
- 第二备份：`signing\backup\HalcyonCar-release.jks`
- 凭据文件（仅本机）：`signing\HalcyonCar-release.credentials.txt`
- 备份目录中另存有 `signing\backup\LMPlayerCar-release.jks`（非本应用，随目录一并保留）

## GitHub Secrets

| 变量 | 内容 |
|:--|:--|
| `KEYSTORE_BASE64` | 密钥文件的 base64 文本 |
| `KEYSTORE_PASSWORD` | 密钥库口令 |
| `KEY_ALIAS` | 密钥别名（`release`） |
| `KEY_PASSWORD` | 密钥口令 |

## 构建时的签名环境变量

`app/build.gradle.kts` 只认下面四个变量名（GitHub Secrets 里的名字与此不同，
流水线必须自行转换后再导出，否则构建会静默退回 debug 签名）：

| 变量 | 对应的 Secrets / 凭据字段 |
|:--|:--|
| `RELEASE_STORE_FILE` | 密钥库文件路径 |
| `RELEASE_STORE_PASSWORD` | `KEYSTORE_PASSWORD` |
| `RELEASE_KEY_ALIAS` | `KEY_ALIAS` |
| `RELEASE_KEY_PASSWORD` | `KEY_PASSWORD` |

四个变量缺任意一个时 `hasReleaseSigning` 为 false；本地构建会由
`verifyReleaseSigning` 任务中止，而 CI 环境（`CI=true`）会改为 debug 签名。
因此发布流水线额外逐个校验产物本身的证书指纹，见下条。

## 固化约束

1. **签名一经确定永久禁止更换**。签名变了，用户只能卸载重装，数据全部丢失。
2. 每次发布前 `.github/workflows/release.yml` 会校验两处指纹：密钥库本身的
   SHA-256 指纹，以及**每个产物 APK** 实际使用的证书 SHA-256 指纹。
   两者都必须与上表一致，不一致立即中止发布——只校验密钥库无法发现
   「构建时改用 debug 签名」这类问题，而产物才是最终交付给用户的文件。
3. `applicationId` 永久锁定，不允许变更。
4. `versionCode` 必须严格递增，否则系统拒绝覆盖安装。
5. 本地数据升级只允许加字段 / 加表，禁止删除或改写旧字段。
