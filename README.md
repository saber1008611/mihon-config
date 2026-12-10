# mihon-config

Mihon / Tachiyomi 自用中文漫画源仓库。

## 更新地址

```
https://gh-proxy.com/https://raw.githubusercontent.com/saber1008611/mihon-config/main/index.min.json
```

备用（两个镜像内容相同，任选其一）：

```
https://ghproxy.net/https://raw.githubusercontent.com/saber1008611/mihon-config/main/index.min.json
https://raw.githubusercontent.com/saber1008611/mihon-config/main/index.min.json
```

添加方式：Mihon → 浏览 → 扩展 → 右上角「⋮」→ 扩展仓库 → 添加仓库 → 粘贴上面任一地址 → 添加。

## 漫画源

| 源 | 版本 | 介绍 |
| --- | --- | --- |
| 拷贝漫画 | 1.6.130 | 上游 copy20 1.4.57 反编译重建。**1.6.130**：新增 `CmDnsCache`（Dns 结果缓存 10 分钟，省掉每张图的 DNS 查询）、停用无用的 `appVersion` 版本检查（服务端对该端点恒回 5 字节 `error`，还会刷错误日志）、题材筛选改为不请求已下线的 `/genres`（面板显示「接口已下线」），图片统一取 `.h800x.webp`；顺带修掉 1.6.126/1.6.127 的 `VerifyError` 崩溃（`GET$default` 第三个参数是 `CacheControl`，之前误传了 `Headers`）。**1.6.125**：线路/节点按 kira 复刻（`mapi.elfgjfghkk.club` / `mapi.fgjfghkkcenter.club` / `mapi.fgjfghkk.club` 三条热辣线 + 拷贝官方线兜底），补全 `region: 1` / `webp: 1` / `referer: com.copymanga.app-3.1.1` / `source: copyApp` 且全部用 `Headers.Builder.set`（`platform` 与 prefs 里的 `platform.one` 重复时服务端只回 5 字节 `error`）；新增 `CmPageFix` 拦截器把 `/chapter2/` 改写为热辣线可用的 `/chapter/`，并把 v1 的 `results.chapter.contents` 补成 DTO 需要的 `words`（整数数组）+ `show_app`，解决「能出列表但看不了图」：补回丢失的 `version` 请求头（缺它服务端只回 5 字节 `error`，这是之前「热门能出、看不了漫画」的根因）、`appVersion` 默认值提到 3.1.1、UA 改官方 `Dart/3.9`；域名走 `api.copy2000.online` / `api.copy4000.com` / `api.copy5000.com`，DNS 失败自动裸 UDP 兜底 + 换线重试；已无热辣线路；详情端点改用 `/api/v3/comic2/`（旧的 `comic` 路径服务端已返回 404）；未登录时不再发送内置的借用 token（官方未登录就不带 `authorization`，带上去反而被判定「破解版」限流） 1.6.110–1.6.117：**破解了官方客户端签名**——`X-Auth-Signature` = HMAC-SHA256(key, 秒级时间戳)，key 取官方 APK 签名证书 DER 的 MD5（`3af08590311032efe0660550a0563a53`，`umstring` 即该 key 的 MD5 `b4c89ca4104ea9a97750314d791520ac`）；`platform` 必须为 `3`（=iOS，`1` 会被判破解）、`versioncode: 85`、UA `COPY/3.1.1`、`referer: com.copymanga.app-3.1.1`；签名在 `CmNet$FailoverInterceptor` 里**逐请求**注入（旧的 `apiHeaders` 是初始化时缓存的，时间戳会过期）。同时修好丢资源的 `assets/pinyin.txt` 等中文转换数据、补回 `comic2` 详情端点与 210 限流的明确提示。| 1.6.108：`version` 头改为官方 3.1.1（旧值 `2026.08.21` 会被服务端认成「破解版客户端」，整站 API 直接 210 封一小时），并补发 `X-Auth-Timestamp`/`X-Auth-Signature`（HMAC-SHA256，key 取官方 `.env` 里 `APP_KEY_VALUE`）。1.6.109：热门改走 `/api/v3/comics?ordering=-popular`、最近更新改走 `/api/v3/comics?ordering=-datetime_updated`（旧的 `recs` / `update/newest` 现在把漫画包在 `comic` 子对象里，DTO 直接 NPE「null array」） |
| 熱辣漫畫 | 1.6.2 | 官方 keiyoushi 的 relamanhua 源，走 api.manga2026.xyz，與拷貝漫畫分開裝 |
| 禁漫天堂 | 1.6.66 | 接口与图片均自动换线|
| 漫小肆 | 1.6.4 | 启动时从发布页 mxs8.cc 自动获取最新域名并探活，默认直连 www.jjmhw13.one |
| 哔咔漫画 | 1.6.17 | 接口与图床都按实测耗时自动选线（谁快用谁），支持分流与图片质量设置 |
| 紳士漫畫 | 1.6.1007004 | APP 接口版；接口与图片域名自动换线、图床按实测吞吐排序；降質 WebP 先试一张，回 403 就整章退回原图（webp.* 镜像常被挡，否则每页要在六台镜头上各撞一次） |
| vomic漫+ | 1.6.5 | 修复首次打开必定崩溃（ArrayIndexOutOfBoundsException length=0; index=0） |
| 在漫画 | 1.6.2 | zaimanhua 网页版源 |
| Zerobyw | 1.6.1 | zerobyw 源 |
| Komiic | 1.6.11 | Komiic 源 |

所有 APK 使用同一密钥签名，`repo.json` 内含指纹，Mihon 0.21+ 会校验。如果之前装过官方同包名版本，需先卸载再安装。
