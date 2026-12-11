"""从结构与配方数据生成手册的参考部分（docs/manual-reference.md）：每座设施的尺寸、端口、模块槽和全部配方。

用法（仓库根目录）：  PYTHONIOENCODING=utf-8 python tools/gen_manual.py
手册正文在 docs/manual.md（手写），这份参考表随数据重新生成，数值以它为准。
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "mi-machines", "src", "main", "resources")
DATA = os.path.join(RES, "data", "mi")
LANG = json.load(open(os.path.join(RES, "assets", "mi", "lang", "zh_cn.json"), encoding="utf-8"))
MAT_LANG = {}
p = os.path.join(ROOT, "mi-material", "src", "main", "resources", "assets", "mi", "lang", "zh_cn.json")
if os.path.exists(p):
    MAT_LANG = json.load(open(p, encoding="utf-8"))

ORDER = ["brick_furnace", "coke_oven", "blast_furnace", "hot_stove", "converter", "electric_arc_furnace",
         "jaw_crusher", "flotation_plant", "copper_zinc_plant", "acid_plant", "electrolysis_plant", "alumina_refinery",
         "aluminum_smelter", "caster", "rolling_stand", "flying_shear", "coiler", "machining_center", "assembly_station",
         "small_boiler", "large_boiler", "steam_turbine", "substation", "fluid_tank",
         "oil_pump", "petrochemical_plant", "chemical_reactor", "direct_reduction_furnace", "hv_substation",
         "crystal_puller", "wafer_fab", "battery_bank",
         "gas_turbine", "heat_recovery_boiler", "precision_casting", "flow_battery", "ehv_substation"]
PROCESS = {}  # process id → structure
PORT_ZH = {"item": "物品", "fluid": "流体", "energy": "能源", "shaft": "机械轴", "link": "产线连接", "data": "数据"}


def name(rid):
    ns, path = rid.split(":", 1) if ":" in rid else ("mi", rid)
    if ns == "minecraft":
        return {"coal": "煤炭", "charcoal": "木炭", "raw_iron": "粗铁", "raw_copper": "粗铜", "iron_ingot": "铁锭",
                "copper_ingot": "铜锭", "gravel": "沙砾", "sand": "沙子", "cobblestone": "圆石", "water": "水",
                "lava": "熔岩", "iron_ore": "铁矿石", "copper_ore": "铜矿石", "limestone": "石灰岩"}.get(path, rid)
    for k in (f"item.mi.{path}", f"block.mi.{path}", f"fluid_type.mi.{path}"):
        if k in LANG:
            return LANG[k]
    for k in (f"item.mi.{path}", f"fluid_type.mi.{path}"):
        if k in MAT_LANG:
            return MAT_LANG[k]
    # 材料物品：steel_plate → 钢板，molten_steel → 熔融钢
    for mat_first in (True, False):
        if "_" not in path:
            break
        if mat_first:
            mat, form = path.rsplit("_", 1)
        else:
            form, mat = path.split("_", 1)
        m = LANG.get(f"mi.material.mi.{mat}")
        f = LANG.get(f"mi.form.mi.{form}")
        if m and f:
            return f.replace("%s", m)
    return rid


def ing(i):
    if "tag" in i["ingredient"]:
        return "#" + i["ingredient"]["tag"]
    return name(i["ingredient"]["item"])


def fmt_recipe(r):
    ins = [f"{ing(i)} ×{i['count']}" for i in r.get("item_inputs", [])]
    ins += [f"{name(f['fluid'])} {f['amount']} mB" + (f"（≥{f['min_temperature']} °C）" if "min_temperature" in f else "")
            for f in r.get("fluid_inputs", [])]
    outs = []
    for o in r.get("item_outputs", []):
        s = f"{name(o['result']['id'])} ×{o['result']['count']}"
        if o.get("chance", 1) < 1:
            s += f"（{int(o['chance'] * 100)}%）"
        outs.append(s)
    for o in r.get("fluid_outputs", []):
        s = f"{name(o['fluid'])} {o['amount']} mB"
        if "pressure_bar" in o:
            s += f" @{o['pressure_bar']} bar"
        outs.append(s)
    cond = []
    c = r.get("conditions", {})
    if "min_temperature" in c:
        cond.append(f"≥{c['min_temperature']} °C")
    if "min_pressure" in c:
        cond.append(f"≥{c['min_pressure']} bar")
    for k, v in c.get("capabilities", {}).items():
        cond.append({"mi:segments": f"≥{v} 段", "mi:stirring": "搅拌器", "mi:cooling": "冷却盘管",
                     "mi:operation/heating": "加热套", "mi:operation/turning": "车床", "mi:operation/milling": "铣床",
                     "mi:operation/drilling": "钻床", "mi:operation/grinding": "磨床",
                     "mi:catalyst/vanadium_pentoxide": "催化床"}.get(k, k))
    e = r.get("energy")
    es = e if isinstance(e, list) else ([e] if e else [])
    energy = " + ".join(f"{x['power'] / 1000:g} kW {'电' if x['medium'] == 'mi:electric' else '机械'}" for x in es)
    return " + ".join(ins) or "—", " + ".join(outs) or "—", f"{r['duration'] / 20:g} s", energy or "—", "，".join(cond) or "—"


def size(s):
    if s["kind"] == "fixed":
        layers = s["layers"]
        return f"{len(layers[0]['rows'][0])}×{len(layers[0]['rows'])}×{len(layers)}（宽×深×高）"
    segs = "、".join(f"{g.get('name', '段')} {g.get('min', 1)}–{g.get('max', 1)} 段" for g in s["segments"])
    return f"模块化：头部 + {segs} + 尾部，截面 {len(s['head'][0][0])}×{len(s['head'])}"


out = ["# 设施参考（自动生成）", "",
       "由 `tools/gen_manual.py` 从结构定义和配方数据生成，数值以这里为准。玩法说明见 [manual.md](manual.md)。", ""]
recipes_by_process = {}
rdir = os.path.join(DATA, "recipe")
for proc in sorted(os.listdir(rdir)):
    if proc == "crafting":
        continue
    for fn in sorted(os.listdir(os.path.join(rdir, proc))):
        r = json.load(open(os.path.join(rdir, proc, fn), encoding="utf-8"))
        recipes_by_process.setdefault(r["process"], []).append(r)

for sid in ORDER:
    s = json.load(open(os.path.join(DATA, "mi", "structure", sid + ".json"), encoding="utf-8"))
    title = LANG.get(f"mi.structure.mi.{sid}", sid)
    out += [f"## {title}", "", f"- 结构：{size(s)}；控制器：{name(s['controller'])}"]
    ports = s.get("ports", {})
    if ports:
        out.append("- 端口：" + "，".join(f"{PORT_ZH.get(k, k)} {v.get('min', 0)}–{v.get('max', '?')}" for k, v in ports.items()))
    slots = s.get("slots", {})
    if slots:
        mods = sorted({m for v in slots.values() for m in v["modules"]})
        out.append(f"- 模块槽 {len(slots)} 个：" + "、".join(name(m) for m in mods))
    par = s.get("parameters", {})
    th = par.get("thermal")
    if th:
        heat = "电加热" if th.get("electric") else "燃料：" + "、".join(name(k) for k in th.get("fuels", {}))
        out.append(f"- 热工：目标 {th['target']} °C，最大加热 {th['max_heating'] / 1000:g} kW，{heat}")
    for w in par.get("wear", []):
        life = f"{w['life']} 批" if "life" in w else f"运行 {w.get('life_hours')} 小时"
        out.append(f"- 耗损件：{name(w['replace']['item'])} ×{w['replace']['count']}，寿命 {life}")
    proc = par.get("process") or {"mi:assembly_station": "mi:assembly"}.get(s.get("logic"))
    rs = recipes_by_process.get(proc, [])
    if rs:
        out += ["", "| 输入 | 产出 | 时长 | 能耗 | 条件 |", "|---|---|---|---|---|"]
        for r in rs:
            out.append("| " + " | ".join(fmt_recipe(r)) + " |")
    out.append("")

out += ["## 手摇破碎台（单方块）", "", "| 输入 | 产出 | 摇柄次数 | 能耗 | 条件 |", "|---|---|---|---|---|"]
for r in recipes_by_process.get("mi:hand_crusher", []):
    a, b, _, _, _ = fmt_recipe(r)
    out.append(f"| {a} | {b} | {r['duration']} | — | — |")
out.append("")
with open(os.path.join(ROOT, "docs", "manual-reference.md"), "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(out))
print(f"wrote docs/manual-reference.md ({len(out)} lines)")
