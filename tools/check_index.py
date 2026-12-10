"""索引自检：`python tools/check_index.py`

Mihon 解析 `index.min.json` 时，每个 `sources` 元素都必须有 `id` 和 `baseUrl`，
少一个字段整份仓库就会 `MissingFieldException`，界面上表现为「仓库里的源一个都不显示」。
2026-12-10 就是因为一次正则改动把整条 entry 塞进了 `sources`，坏了 30 个版本才被发现。
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REQUIRED = ("name", "pkg", "apk", "lang", "code", "version", "sources")


def check(path):
    errors = []
    with open(path, encoding="utf-8") as fh:
        data = json.load(fh)
    if not isinstance(data, list) or not data:
        return ["%s: 顶层必须是数组且非空" % path]
    seen = set()
    for i, entry in enumerate(data):
        where = "%s[%d] %s" % (os.path.basename(path), i, entry.get("pkg", "?"))
        for key in REQUIRED:
            if key not in entry:
                errors.append("%s: 缺字段 %s" % (where, key))
        if entry.get("pkg") in seen:
            errors.append("%s: pkg 重复" % where)
        seen.add(entry.get("pkg"))
        sources = entry.get("sources") or []
        if not sources:
            errors.append("%s: sources 为空" % where)
        for j, src in enumerate(sources):
            for key in ("id", "baseUrl", "name", "lang"):
                if key not in src:
                    errors.append("%s: sources[%d] 缺 %s" % (where, j, key))
            if set(src) - {"id", "lang", "name", "baseUrl"}:
                errors.append("%s: sources[%d] 有多余字段（可能是嵌套 entry）: %s"
                              % (where, j, sorted(set(src) - {"id", "lang", "name", "baseUrl"})))
        apk = os.path.join(ROOT, "apk", entry.get("apk", ""))
        if not os.path.exists(apk):
            errors.append("%s: apk 不存在 %s" % (where, entry.get("apk")))
    return errors


def main():
    problems = []
    for name in ("index.json", "index.min.json"):
        path = os.path.join(ROOT, name)
        if os.path.exists(path):
            problems += check(path)
    if problems:
        print("\n".join(problems))
        return 1
    print("index ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())