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

## 本地密钥位置（均在仓库之外）

- 主备份：`D:\AppData\DevEnv\android-keystore\HalcyonCar-release.jks`
- 第二备份：`D:\AppData\DevEnv\android-keystore\backup\HalcyonCar-release.jks`
- 凭据文件（仅本机）：`D:\AppData\DevEnv\android-keystore\HalcyonCar-release.credentials.txt`

## GitHub Secrets

| 变量 | 内容 |
|:--|:--|
| `KEYSTORE_BASE64` | 密钥文件的 base64 文本 |
| `KEYSTORE_PASSWORD` | 密钥库口令 |
| `KEY_ALIAS` | 密钥别名（`release`） |
| `KEY_PASSWORD` | 密钥口令 |

## 固化约束

1. **签名一经确定永久禁止更换**。签名变了，用户只能卸载重装，数据全部丢失。
2. 每次发布前 `.github/workflows/release.yml` 会校验证书 SHA-256 指纹，
   与上表不一致时立即中止发布。
3. `applicationId` 永久锁定，不允许变更。
4. `versionCode` 必须严格递增，否则系统拒绝覆盖安装。
5. 本地数据升级只允许加字段 / 加表，禁止删除或改写旧字段。
