import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    name = "WNACG"
    // 旧的紳士漫畫 APK 是 versionCode 900002（9.0.2），原地替换必须大于它才能覆盖升级。
    // 900003：换成 APP 接口版；900004：接口/图片改成「谁快用谁」的实测选线；1.7.0（versionCode 0）：
    // 图片默认走降質 WebP（单页约 200KB，原图 PNG 常 1–2MB），图床按实测吞吐量排序。
    // 1.7.4（1007004）：WebP 先试一张再决定整章用不用（webp.* 镜像会整片 403），
    // 403 直接放弃换镜像，避免每张图在六台镜子上各撞一次。
    versionCode = 1007004
    contentWarning = ContentWarning.NSFW
    libVersion = "1.6"

    source {
        name = "紳士漫畫"
        // 沿用 9.0.2 的 source id，Mihon 里表现为一次普通升级，书架与阅读进度不丢。
        id = 6551136894818591762L
        lang = "zh"
        baseUrl {
            mirrors(
                // 2026-11-30 無代理實測 app_config（毫秒）：wnapi3.cfd 1.4s、wnapi5.cfd 6.8s、
                // wnfun1.buzz 6.9s、wnfun1.site 6.6s、wnapi4.cfd 12s 超時 ⇒ 按可用性排序。
                "https://api.wnapi3.cfd",
                "https://api.wnapi5.cfd",
                "https://api.wnfun1.buzz",
                "https://api.wnfun1.site",
                "https://api.wnapi4.cfd",
            )
        }
    }
}
