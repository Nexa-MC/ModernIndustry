"""往 mi-machines 的 en_us / zh_cn 语言文件追加（或覆盖）条目。

用法：python tools/add_lang.py <条目文件.json>，条目文件格式 {"key": ["English", "中文"], ...}。
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LANG = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "assets", "mi", "lang")


def add(entries):
    for i, code in enumerate(("en_us", "zh_cn")):
        path = os.path.join(LANG, f"{code}.json")
        with open(path, encoding="utf-8") as f:
            data = json.load(f)
        for k, v in entries.items():
            data[k] = v[i]
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
            f.write("\n")


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as f:
        add(json.load(f))
