"""生成兼容配方与平衡包（主规格 7.7）。

- 互通配方（任何平衡档都有）：mi-neoforge/src/main/resources/data/mi/recipe/compat/<模组>/，带 mod_loaded 条件；
- MI 平衡包：mi-neoforge/src/main/resources/compat/<模组>_balanced/data/<模组>/recipe/...，按 id 覆盖对方的配方。
  只改数值，不改对方的文件；覆盖依据写在本文件的注释里，可追溯。

外部模组的原配方从 Gradle 缓存里的 jar 读（先用 -Pwith_compat 跑一次开发环境）。只读数据，不读代码。
用法：python tools/gen_compat.py
"""
import glob
import json
import os
import shutil
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import unify  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
NEO = os.path.join(ROOT, "mi-neoforge", "src", "main", "resources")
MI_RECIPES = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "data", "mi", "recipe")
GRADLE = os.path.expanduser("~/.gradle/caches")


def jar(pattern):
    hits = sorted(p for p in glob.glob(os.path.join(GRADLE, pattern)) if "sources" not in p and "-api" not in p)
    if not hits:
        sys.exit(f"找不到 {pattern}；先用 -Pwith_compat 跑一次开发环境")
    return zipfile.ZipFile(hits[-1])


def loaded(mod):
    return [{"type": "neoforge:mod_loaded", "modid": mod}]


class Out:
    """一个模组的输出：互通配方 + 平衡包。"""

    def __init__(self, mod):
        self.mod = mod
        self.interop = os.path.join(NEO, "data", "mi", "recipe", "compat", mod)
        self.balanced = os.path.join(NEO, "compat", f"{mod}_balanced", "data")
        for d in (self.interop, self.balanced):
            if os.path.isdir(d):
                shutil.rmtree(d)
        self.counts = [0, 0]

    def recipe(self, name, data):
        unify.write_json(os.path.join(self.interop, name + ".json"), {"neoforge:conditions": loaded(self.mod), **data})
        self.counts[0] += 1

    def override(self, rid, data):
        ns, path = rid.split(":")
        unify.write_json(os.path.join(self.balanced, ns, "recipe", path + ".json"), data)
        self.counts[1] += 1

    def report(self):
        print(f"{self.mod}：互通配方 {self.counts[0]} 个，MI 平衡覆盖 {self.counts[1]} 个")


def mi_recipe(path):
    return json.load(open(os.path.join(MI_RECIPES, path + ".json"), encoding="utf-8"))


def mi_outputs_as_results(r):
    """现代工业工艺配方的物品产物 → Create 的 results 列表。"""
    out = []
    for o in r.get("item_outputs", []):
        res = dict(id=o["result"]["id"])
        if o["result"].get("count", 1) != 1:
            res["count"] = o["result"]["count"]
        if o.get("chance", 1) < 1:
            res["chance"] = o["chance"]
        out.append(res)
    return out


# ============================== 机械动力 ==============================
def create():
    out = Out("create")
    z = jar("modules-2/files-2.1/com.simibubi.create/create-1.21.1/*/*/create-1.21.1-*.jar")

    # 互通 1：现代工业矿石方块（精准采集得到的）用粉碎轮粉碎 → 矿物 1 个 + 50% 再 1 个（= 现代工业 T0 手摇破碎的 1.5）
    for ore, mineral in unify.ORES.items():
        drop = {"sphalerite_ore": "mi:sphalerite", "bauxite_ore": "mi:bauxite", "pentlandite_ore": "mi:pentlandite",
                "chromite_ore": "mi:chromite", "fluorite_ore": "mi:fluorite", "rock_salt_ore": "mi:rock_salt"}[ore]
        out.recipe(f"crushing/{ore}", {"type": "create:crushing", "ingredients": [{"item": f"mi:{ore}"}], "processing_time": 250,
                                       "results": [{"id": drop}, {"id": drop, "chance": 0.5},
                                                   {"id": "create:experience_nugget", "chance": 0.75}]})
    # 互通 2：粉碎轮可以代替颚式破碎机处理矿物（产量同颚式破碎机）
    for name in ("sphalerite", "bauxite", "pentlandite", "chromite"):
        r = mi_recipe(f"jaw_crusher/{name}")
        out.recipe(f"crushing/{name}", {"type": "create:crushing", "ingredients": [r["item_inputs"][0]["ingredient"]],
                                        "processing_time": 200, "results": mi_outputs_as_results(r)})
    # 互通 3：辊压机把现代工业的金属锭压成现代工业的板（Create 自己没有这些板；1 锭 = 1 板，同现代工业手工 / 轧机）
    create_sheets = {"iron", "gold", "copper", "brass"}
    for mat, forms in unify._materials().items():
        if mat in create_sheets or "plate" not in forms or "ingot" not in forms:
            continue
        out.recipe(f"pressing/{mat}_plate", {"type": "create:pressing", "ingredients": [{"tag": f"c:ingots/{mat}"}],
                                             "results": [{"id": forms["plate"]}]})

    # MI 平衡 1：矿石方块粉碎的额外产量 75% → 50%（每块矿 1.75 → 1.5，对齐现代工业 T0 手摇破碎；粗矿粉碎本来就是 1:1 不动）
    for name in z.namelist():
        if not name.startswith("data/create/recipe/crushing/") or not name.endswith(".json"):
            continue
        data = json.loads(z.read(name))
        crushed = [r for r in data.get("results", []) if "crushed_raw_" in r.get("id", "")]
        extra = [r for r in crushed if r.get("chance") == 0.75]
        if not extra:
            continue
        for r in extra:
            r["chance"] = 0.5
        out.override("create:" + name[len("data/create/recipe/"):-5], data)
    # MI 平衡 2：黄铜按现代工业电弧炉的配比 铜:锌 = 2:1（6 铜 + 3 锌 = 9 黄铜），Create 原版是 1:1 出 2
    brass = json.loads(z.read("data/create/recipe/mixing/brass_ingot.json"))
    brass["ingredients"] = [{"tag": "c:ingots/copper"}, {"tag": "c:ingots/copper"}, {"tag": "c:ingots/zinc"}]
    brass["results"] = [{"id": "create:brass_ingot", "count": 3}]
    out.override("create:mixing/brass_ingot", brass)
    out.report()


# ============================== 通用机械 ==============================
# MI 平衡：Mekanism 的 2× / 3× / 4× / 5× 矿石处理压到 1.5× / 2× / 2.5× / 3×（每块矿石；粗矿按原比例的 2/3 左右），
# 让高级矿处理仍然值得，但不至于让现代工业有限矿床的产出曲线失去意义。
# 表：(配方目录, 来源) → (投入数量, 产出数量)；slurry 是流体量 mB（200 mB 结晶 1 个）
MEK_TIERS = {
    ("dust", "from_ore"): (2, 3), ("dust", "from_raw_ore"): (1, 1), ("dust", "from_raw_block"): (1, 9),
    ("clump", "from_ore"): (1, 2), ("clump", "from_raw_ore"): (3, 4), ("clump", "from_raw_block"): (1, 12),
    ("shard", "from_ore"): (2, 5), ("shard", "from_raw_ore"): (3, 5), ("shard", "from_raw_block"): (1, 15),
    ("slurry/dirty", "from_ore"): (1, 600), ("slurry/dirty", "from_raw_ore"): (3, 1200), ("slurry/dirty", "from_raw_block"): (1, 3600),
}


def mekanism():
    out = Out("mekanism")
    z = jar("modules-2/files-2.1/mekanism/Mekanism/*/*/Mekanism-*.jar")
    prefix = "data/mekanism/recipe/processing/"
    for name in z.namelist():
        if not name.startswith(prefix) or not name.endswith(".json"):
            continue
        rel = name[len(prefix):-5]          # iron/dust/from_ore
        metal, _, rest = rel.partition("/")
        step, _, source = rest.rpartition("/")
        if (step, source) not in MEK_TIERS:
            continue
        data = json.loads(z.read(name))
        n_in, n_out = MEK_TIERS[(step, source)]
        inp = data.get("item_input") or data.get("input")
        if not isinstance(inp, dict) or "count" not in inp or not isinstance(data.get("output"), dict):
            continue
        inp["count"] = n_in
        key = "amount" if "amount" in data["output"] else "count"
        data["output"][key] = n_out
        out.override("mekanism:processing/" + rel, data)
    # MI 平衡：Create 的鬼火把火把免费变成灵魂火把，Mekanism 再把 4 个灵魂火把锯回 4 个火把 + 1 灵魂土 → 灵魂土可以无中生有。
    # 去掉锯出的灵魂土（套利检测发现的跨模组循环，和现代工业无关，但两个都装时会出现）
    torch = json.loads(z.read("data/mekanism/recipe/sawing/soul_torch.json"))
    torch.pop("secondary_output", None)
    torch.pop("secondary_chance", None)
    out.override("mekanism:sawing/soul_torch", torch)
    # 互通：现代工业浮选闪锌矿的副产物方铅精矿 → Mekanism 的铅（富集 1 份铅粉，熔炉烧 1 锭）
    out.recipe("galena_to_lead_dust", {"type": "mekanism:enriching", "input": {"count": 1, "item": "mi:galena_concentrate"},
                                       "output": {"count": 1, "id": "mekanism:dust_lead"}})
    out.recipe("galena_to_lead_ingot", {"type": "minecraft:smelting", "category": "misc", "cookingtime": 200, "experience": 0.3,
                                        "ingredient": {"item": "mi:galena_concentrate"}, "result": {"id": "mekanism:ingot_lead"}})
    out.report()


if __name__ == "__main__":
    create()
    mekanism()
