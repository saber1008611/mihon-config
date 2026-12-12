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
| 拷贝漫画 | 1.6.139 | 使用的是上游 copy20 的线路
| 禁漫天堂 | 1.6.66 | 接口与图片均自动换线|
| 漫小肆 | 1.6.4 | 启动时从发布页 mxs8.cc 自动获取最新域名并探活，默认直连 www.jjmhw13.one |
| 哔咔漫画 | 1.6.17 | 接口与图床都按实测耗时自动选线（谁快用谁），支持分流与图片质量设置 |
| 紳士漫畫 | 1.6.1007004 | APP 接口版；接口与图片域名自动换线、图床按实测吞吐排序；降質 WebP 先试一张，回 403 就整章退回原图（webp.* 镜像常被挡，否则每页要在六台镜头上各撞一次） |
| vomic漫+ | 1.6.5 | 修复首次打开必定崩溃（ArrayIndexOutOfBoundsException length=0; index=0） |
| 在漫画 | 1.6.2 | zaimanhua 网页版源 |
| Zerobyw | 1.6.1 | zerobyw 源 |
| Komiic | 1.6.11 | Komiic 源 |

所有 APK 使用同一密钥签名，`repo.json` 内含指纹，Mihon 0.21+ 会校验。如果之前装过官方同包名版本，需先卸载再安装。
