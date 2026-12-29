# Security Policy

## Security Model

這些模組只處理 transit domain logic 與 UI。資料傳輸、認證、重試、快取與 secrets management 屬於宿主應用的 `DataProvider` implementation。

## Vulnerability Reporting

#### 繁體中文

如發現懷疑安全漏洞、外洩憑證、私人端點、身分驗證弱點或其他技術安全風險，請只私下電郵至 [security@onedirect.com](mailto:security@onedirect.com)。不要在任何公開 GitHub Issue、Discussion、Pull Request 或留言張貼漏洞、憑證或可利用細節。

報告請包括受影響模組、版本或日期、簡明描述、重現步驟（只使用測試資料或已遮蓋數值）及私人回覆方式。請勿附上第三方個人資料、身分證明文件或不必要的有效密鑰。如報告涉及不慎披露個人資料，請改為私下聯絡 [privacy@onedirect.com](mailto:privacy@onedirect.com)；正式法律、版權或許可事宜請聯絡 [legal@onedirect.com](mailto:legal@onedirect.com)。

#### English

If you discover a suspected security vulnerability, exposed credential, private endpoint, authentication weakness, or other technical security risk, report it privately to [security@onedirect.com](mailto:security@onedirect.com) only. Do not post vulnerabilities, credentials, or exploitable details in any public GitHub Issue, Discussion, pull request, or comment.

Include the affected module, version or date, a concise description, reproduction steps using only test data or redacted values, and a private reply channel. Do not attach third-party personal data, identity documents, or unnecessary live secrets. Report accidental personal-data disclosures to [privacy@onedirect.com](mailto:privacy@onedirect.com), and formal legal, copyright, or licensing matters to [legal@onedirect.com](mailto:legal@onedirect.com).

## Hard Rules

- 不得在 source、test、fixture、comment 或 documentation 中加入真實 endpoint、token、cookie、private domain、IP 或簽名流程。
- 不得加入 User-Agent 偽裝、瀏覽器指紋繞過、反機器人規避、session 竊取或政府網站 response 攔截。
- 所有 runtime data 必須來自注入的 `DataProvider`。
- `.env` 與 `.env.*` 不得提交；只提交空白 `.env.example`。
- 不得提交 keystore、`.jks`、`.p12`、`.pem`、`.key`、簽名描述檔、`local.properties`、service-account JSON、APK、AAB 或 IPA；`npm run sanitize` 會拒絕呢類檔案。
- 不得把供應商名稱、請求簽章、帳戶流程、商業交易識別碼、推廣／回饋、分析事件、使用者位置、真實班次 payload、生產坐標、內部資產路徑或專有模型帶入公開樹。
- Log 不得記錄 credentials、authorization values、cookies 或完整 upstream payload。
- Mock data 必須使用虛構名稱、虛構站點代碼與與正式資料無關的座標。
- `COMMUNITY.md` 的 WhatsApp 與 Telegram links 是唯一 allowlisted 社群 URLs；不得加入其他 operational URLs。
- Community channels 屬公開空間，不得張貼 credentials 或 unsanitized payload。
- 同步私人實作前，先按 [公開來源分類](./docs/architecture/PUBLIC_CLASSIFICATION.md) 逐項分流及去敏；未分類內容一律當作不可公開。
- `npm run sanitize` 會掃描 Kotlin、Kotlin DSL、properties、XML、shell、PowerShell、Python 及配置檔，但通過掃描唔代表可以豁免人手 diff 審查。

## Incident Response

若發現憑證或私有 endpoint 曾進入 repository：

1. 立即撤銷或輪替憑證。
2. 清除 Git history 與任何 build artifact 中的副本。
3. 檢查 CI logs、cache、release bundle 與 container image。
4. 以 `npm run sanitize` 重新驗證所有產品 source 與文件。

不要在公開 issue 中貼出完整 secret。立即私下電郵 [security@onedirect.com](mailto:security@onedirect.com)，並依上述 Vulnerability Reporting 流程處理。
