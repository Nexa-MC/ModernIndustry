"""生成 Ponder 演示场景用的结构文件（assets/mi/ponder/*.nbt，原版结构模板格式，gzip NBT）。

场景脚本在 mi-neoforge 的 compat/ponder/MiPonderScenes.java；这里只摆方块。
坐标：x 向东、y 向上、z 向南；第 0 层是底板。改了就重新运行：python tools/gen_ponder.py
"""
import gzip
import io
import json
import os
import struct

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "assets", "mi", "ponder")
STRUCTURES = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "data", "mi", "mi", "structure")
DATA_VERSION = 3955  # 1.21.1

# ---------------------------------------------------------------- 最小 NBT 编码器
TAG_END, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 8, 9, 10


def _str(b, s):
    data = s.encode("utf-8")
    b.write(struct.pack(">H", len(data)))
    b.write(data)


def _tag_type(v):
    if isinstance(v, bool) or isinstance(v, int):
        return TAG_INT
    if isinstance(v, str):
        return TAG_STRING
    if isinstance(v, list):
        return TAG_LIST
    if isinstance(v, dict):
        return TAG_COMPOUND
    raise TypeError(v)


def _payload(b, v):
    t = _tag_type(v)
    if t == TAG_INT:
        b.write(struct.pack(">i", int(v)))
    elif t == TAG_STRING:
        _str(b, v)
    elif t == TAG_LIST:
        et = _tag_type(v[0]) if v else TAG_END
        b.write(struct.pack(">bi", et, len(v)))
        for x in v:
            _payload(b, x)
    else:
        for k, x in v.items():
            b.write(struct.pack(">b", _tag_type(x)))
            _str(b, k)
            _payload(b, x)
        b.write(struct.pack(">b", TAG_END))


def write_nbt(path, root):
    b = io.BytesIO()
    b.write(struct.pack(">b", TAG_COMPOUND))
    _str(b, "")
    _payload(b, root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wb") as f:
        f.write(b.getvalue())


# ---------------------------------------------------------------- 场景
class Scene:
    def __init__(self, sx, sy, sz, floor="minecraft:snow_block"):
        self.size = (sx, sy, sz)
        self.blocks = {}
        for x in range(sx):
            for z in range(sz):
                self.set(x, 0, z, floor)

    def set(self, x, y, z, name, **props):
        self.blocks[(x, y, z)] = (name, {k: str(v).lower() for k, v in props.items()})

    def save(self, name):
        palette, index, blocks = [], {}, []
        for pos, (block, props) in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            key = (block, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"Name": block}
                if props:
                    entry["Properties"] = dict(props)
                palette.append(entry)
            blocks.append({"pos": list(pos), "state": index[key]})
        write_nbt(os.path.join(OUT, name + ".nbt"), {
            "DataVersion": DATA_VERSION, "size": list(self.size), "palette": palette, "blocks": blocks, "entities": []})


def transport():
    """机械臂从西边箱子取件放上朝东的传送带，传送带经漏斗送进东边箱子。"""
    s = Scene(8, 2, 5)
    s.set(1, 1, 2, "minecraft:chest", facing="south")
    s.set(2, 1, 2, "mi:robotic_arm", facing="east")
    for x in range(3, 5):
        s.set(x, 1, 2, "mi:conveyor", facing="east")
    s.set(5, 1, 2, "mi:item_funnel", facing="east")
    s.set(6, 1, 2, "minecraft:chest", facing="south")
    s.set(2, 1, 3, "mi:lv_cable")
    s.set(2, 1, 4, "mi:creative_generator")
    return s


def fluid_tank():
    """一段的流体储罐，控制器朝北（Ponder 默认镜头看西北两面）：按结构 JSON 摆放，头部在 z 最小处。"""
    d = json.load(open(os.path.join(STRUCTURES, "fluid_tank.json"), encoding="utf-8"))
    parts = [d["head"]] + [seg["layers"] for seg in d["segments"]] + [d["tail"]]
    depth = len(parts)
    height = len(parts[0])
    width = len(parts[0][0][0])
    s = Scene(width + 2, height + 1, depth + 2)
    # 头部：控制器两侧一进一出（低处出料口），控制器上方是高处出料口
    ports = {(0, 1): "mi:fluid_input_port", (2, 1): "mi:fluid_output_port", (1, 2): "mi:fluid_output_port"}
    keys = {"C": "mi:machine_casing", "G": "mi:industrial_glass", "H": "mi:heating_jacket", "P": "mi:machine_casing"}
    for i, layers in enumerate(parts):
        z = 1 + i
        for y, rows in enumerate(layers):
            for x, c in enumerate(rows[0]):
                wx, wy = x + 1, y + 1
                if c == "@":
                    s.set(wx, wy, z, "mi:fluid_tank_controller", facing="north")
                elif c == "P" and i == 0 and (x, y) in ports:
                    s.set(wx, wy, z, ports[(x, y)], facing="north")
                elif c in keys:
                    s.set(wx, wy, z, keys[c])
    return s


def pipes():
    """水泵贴着水源抽水，钢管送到储罐的进料口；中间一段换成保温钢管与电伴热钢管。"""
    s = Scene(9, 3, 5)
    s.set(0, 1, 2, "minecraft:water", level=0)
    s.set(1, 1, 2, "mi:water_pump")
    names = ["mi:steel_fluid_pipe", "mi:steel_fluid_pipe", "mi:insulated_steel_fluid_pipe",
             "mi:heat_traced_fluid_pipe", "mi:steel_fluid_pipe"]
    for i, n in enumerate(names):
        s.set(2 + i, 1, 2, n, east=True, west=True, north=False, south=False, up=False, down=False, corrosion=0)
    s.set(7, 1, 2, "mi:fluid_input_port", facing="west")
    s.set(8, 1, 2, "mi:machine_casing")
    s.set(5, 1, 3, "mi:lv_cable")
    s.set(5, 1, 4, "mi:creative_generator")
    return s


SCENES = {"transport": transport, "fluid_tank": fluid_tank, "pipes": pipes}

SCENE_JAVA = os.path.join(ROOT, "mi-neoforge", "src", "main", "java", "io", "github", "muxue1230", "mi", "neoforge",
                          "compat", "ponder", "MiPonderScenes.java")
ZH_LANG = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "assets", "mi", "lang", "zh_cn.json")
# 场景标题的中文（英文写在 scene.title 里）
ZH_TITLES = {"transport": "机械臂与传送带", "fluid_tank": "搭建多方块：流体储罐", "pipes": "水泵与管道"}


EN_LANG = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "assets", "mi", "lang", "en_us.json")


def _write_lang(path, entries):
    lang = json.load(open(path, encoding="utf-8"))
    lang = {k: v for k, v in lang.items() if not k.startswith("mi.ponder.")}
    lang.update(entries)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(lang, f, ensure_ascii=False, indent=2)
        f.write("\n")


def lang():
    """扫描场景脚本里的 scene.title("id", "英文") / say(..., "英文", "中文")，
    按顺序写 mi.ponder.<场景>.header / text_N 到 en_us 与 zh_cn（Ponder 运行时只读语言文件）。"""
    import re
    src = open(SCENE_JAVA, encoding="utf-8").read()
    q = r'"((?:[^"\\]|\\.)*)"'
    tokens = re.finditer(r'scene\.title\(' + q + r',\s*' + q + r'\)|say\(scene,\s*\d+,\s*' + q + r',\s*' + q + r'\)', src, re.S)
    en, zh, scene, n = {}, {}, None, 0
    for m in tokens:
        if m.group(1):
            scene, n = m.group(1), 0
            en[f"mi.ponder.{scene}.header"] = m.group(2)
            zh[f"mi.ponder.{scene}.header"] = ZH_TITLES[scene]
        else:
            n += 1
            en[f"mi.ponder.{scene}.text_{n}"] = m.group(3)
            zh[f"mi.ponder.{scene}.text_{n}"] = m.group(4)
    _write_lang(EN_LANG, en)
    _write_lang(ZH_LANG, zh)
    return len(zh)

if __name__ == "__main__":
    for name, fn in SCENES.items():
        fn().save(name)
    print(f"已生成 Ponder 场景 {len(SCENES)} 个 → {os.path.relpath(OUT, ROOT)}；文字 {lang()} 条（中英）")
