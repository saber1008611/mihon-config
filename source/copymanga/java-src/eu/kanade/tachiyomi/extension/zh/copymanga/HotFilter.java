package eu.kanade.tachiyomi.extension.zh.copymanga;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 1.6.92：把偏好里「熱辣漫畫」的线路项过滤掉。
 *
 * <p>拷貝漫畫已把成人内容迁到熱辣，舊版擴展里 7 個 HOTMANGA 线路当前全部不可用
 * （mapi.hotmangasd.com 等連不上，elfgjfghkk/fgjfghkk 系列的 chapter2 返回
 * 「服務器升級中」），留着只会让用户选到坏线路。枚举本身保留，历史偏好值仍能解析。
 */
public final class HotFilter {

    private HotFilter() {}

    private static final String[] HOT_TOKENS = {
        "熱辣", "热辣", "hotmanga", "2024manga", "fgjfghkk", "elfgjfghkk",
    };

    /** 过滤线路显示名（含描述）或线路域名里的熱辣条目。 */
    public static String[] filter(String[] input) {
        if (input == null) {
            return null;
        }
        List<String> kept = new ArrayList<String>(input.length);
        for (String item : input) {
            if (item == null) {
                continue;
            }
            if (!isHot(item)) {
                kept.add(item);
            }
        }
        return kept.toArray(new String[0]);
    }

    private static boolean isHot(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        for (String token : HOT_TOKENS) {
            if (lower.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
