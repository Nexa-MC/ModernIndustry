"""生成 MVP 后半段设施的数据：结构定义、工艺配方、流体热物性。

用法（在仓库根目录）：  python tools/gen_mvp.py
有色冶金、加工装配、石化、控制等设施的结构与配方都在这里，改数值改这个脚本再重新生成。
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "mi-machines", "src", "main", "resources", "data", "mi")
written = []


def write(rel, data):
    path = os.path.join(DATA, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")
    written.append(rel)


def item(i):
    return {"tag": i[1:]} if i.startswith("#") else {"item": i}


def recipe(process, name, items_in=(), fluids_in=(), items_out=(), fluids_out=(), duration=200, energy=None,
           conditions=None, priority=0, heat=0, purity=None):
    """items_in: (id, n)；fluids_in: (id, mB[, min°C])；items_out: (id, n[, chance[, byproduct]])；
    fluids_out: (id, mB, °C[, byproduct[, bar]])；energy: (medium, W) 或其列表。"""
    r = {"type": "mi:process", "process": f"mi:{process}"}
    if priority:
        r["priority"] = priority
    if items_in:
        r["item_inputs"] = [{"ingredient": item(i), "count": n} for i, n in items_in]
    if fluids_in:
        r["fluid_inputs"] = []
        for f in fluids_in:
            d = {"fluid": f[0], "amount": f[1]}
            if len(f) > 2:
                d["min_temperature"] = f[2]
            r["fluid_inputs"].append(d)
    if items_out:
        r["item_outputs"] = []
        for o in items_out:
            d = {"result": {"id": o[0], "count": o[1]}, "byproduct": o[3] if len(o) > 3 else False}
            if len(o) > 2 and o[2] < 1:
                d["chance"] = o[2]
            r["item_outputs"].append(d)
    if fluids_out:
        r["fluid_outputs"] = []
        for o in fluids_out:
            d = {"fluid": o[0], "amount": o[1], "temperature": o[2], "byproduct": o[3] if len(o) > 3 else False}
            if len(o) > 4:
                d["pressure_bar"] = o[4]
            r["fluid_outputs"].append(d)
    if conditions:
        r["conditions"] = conditions
    r["duration"] = duration
    if energy:
        es = energy if isinstance(energy, list) else [energy]
        r["energy"] = [{"medium": f"mi:{m}", "power": w} for m, w in es]
        if len(r["energy"]) == 1:
            r["energy"] = r["energy"][0]
    if heat:
        r["heat"] = heat
    if purity:
        r["output_purity"] = purity
    write(f"recipe/{process}/{name}.json", r)


def structure(name, data):
    write(f"mi/structure/{name}.json", data)


def port(types, other="mi:machine_casing"):
    return {"port": types, "else": other}


# ======================== 有色冶金 ========================

# 铜锌冶炼炉：5×5×5 耐火砖，燃煤（每批 1 煤），熔炼铜精矿、焙烧锌精矿，烟气是二氧化硫
structure("copper_smelter", {
    "kind": "fixed", "controller": "mi:copper_smelter_controller",
    "keys": {"R": "mi:refractory_bricks", "C": "mi:machine_casing",
             "Q": port(["item", "fluid"], "mi:refractory_bricks"), "P": port(["item", "fluid"])},
    "layers": [{"rows": ["RRRRR"] * 5},
               {"rows": ["QQ@QQ", "R...R", "R...R", "R...R", "RRQRR"]},
               {"rows": ["RRRRR", "R...R", "R...R", "R...R", "RRRRR"]},
               {"rows": ["CCCCC", "C...C", "C...C", "C...C", "CCCCC"]},
               {"rows": ["CCCCC", "CPPPC", "CP.PC", "CPPPC", "CCCCC"]}],
    "ports": {"item": {"min": 2, "max": 4}, "fluid": {"min": 1, "max": 2}},
    "logic": "mi:process_machine",
    "parameters": {"process": "mi:copper_smelter", "tick_interval": 10}})
recipe("copper_smelter", "copper", [("mi:copper_concentrate", 4), ("mi:quartz_sand", 1), ("minecraft:coal", 1)], [],
       [("mi:copper_anode", 2), ("mi:slag", 1, 1, True)], [("mi:sulfur_dioxide", 500, 300, True)], duration=200)
recipe("copper_smelter", "copper_charcoal", [("mi:copper_concentrate", 4), ("mi:quartz_sand", 1), ("minecraft:charcoal", 1)], [],
       [("mi:copper_anode", 2), ("mi:slag", 1, 1, True)], [("mi:sulfur_dioxide", 500, 300, True)], duration=200, priority=-1)
recipe("copper_smelter", "zinc_roasting", [("mi:zinc_concentrate", 2), ("minecraft:coal", 1)], [],
       [("mi:zinc_calcine", 2)], [("mi:sulfur_dioxide", 500, 300, True)], duration=200, priority=-2)

# 制酸塔：3×3×5，中间一层是催化床模块槽（五氧化二钒）
structure("acid_plant", {
    "kind": "fixed", "controller": "mi:acid_plant_controller",
    "keys": {"C": "mi:machine_casing", "P": port(["fluid", "energy"]), "K": {"slot": "catalyst"}},
    "slots": {"catalyst": {"modules": ["mi:catalyst_bed"], "required": True}},
    "layers": [{"rows": ["CCC", "CCC", "CCC"]},
               {"rows": ["P@P", "C.C", "CPC"]},
               {"rows": ["CCC", "CKC", "CCC"]},
               {"rows": ["CCC", "C.C", "CCC"]},
               {"rows": ["CPC", "PCP", "CPC"]}],
    "ports": {"fluid": {"min": 3, "max": 4}, "energy": {"min": 1, "max": 1}},
    "logic": "mi:process_machine",
    "parameters": {"process": "mi:acid_plant", "tick_interval": 10}})
recipe("acid_plant", "sulfuric_acid", [], [("mi:sulfur_dioxide", 500), ("mi:compressed_air", 250)], [],
       [("mi:sulfuric_acid", 250, 60)], duration=200, energy=("electric", 2000),
       conditions={"capabilities": {"mi:catalyst/vanadium_pentoxide": 1}})

# 电解车间：模块化 1–8 个电解槽，每槽并行一批；铜电解精炼、锌浸出电积、氯碱电解
structure("electrolysis_plant", {
    "kind": "modular", "controller": "mi:electrolysis_plant_controller",
    "keys": {"C": "mi:machine_casing", "G": "mi:industrial_glass", "P": port(["item", "fluid", "energy"])},
    "head": [["CCCCC", "CCCCC"], ["PP@PP", "CCCCC"], ["CPCPC", "CCCCC"]],
    "segments": [{"name": "cell", "layers": [["CCCCC"], ["G...G"], ["CCCCC"]], "min": 1, "max": 8}],
    "tail": [["CCCCC"], ["CPPPC"], ["CCCCC"]],
    "ports": {"item": {"min": 1, "max": 4}, "fluid": {"min": 1, "max": 6}, "energy": {"min": 1, "max": 2}},
    "logic": "mi:process_machine",
    "parameters": {"process": "mi:electrolysis", "parallel_per_segment": True, "tick_interval": 10}})
recipe("electrolysis", "copper_refining", [("mi:copper_anode", 1)], [("mi:sulfuric_acid", 5)],
       [("minecraft:copper_ingot", 1)], [], duration=400, energy=("electric", 12000), purity="high")
recipe("electrolysis", "zinc_electrowinning", [("mi:zinc_calcine", 2)], [("mi:sulfuric_acid", 100)],
       [("mi:zinc_ingot", 1)], [], duration=400, energy=("electric", 16000), purity="high")
recipe("electrolysis", "chlor_alkali", [], [("mi:brine", 1000)], [],
       [("mi:caustic_soda", 250, 60), ("mi:chlorine", 250, 40, True), ("mi:hydrogen", 250, 40, True)],
       duration=400, energy=("electric", 20000), priority=-1)

# 氧化铝精炼厂：模块化 1–4 个溶出高压釜（钢结构框架耐压壳），蒸汽 ≥ 10 bar
structure("alumina_refinery", {
    "kind": "modular", "controller": "mi:alumina_refinery_controller",
    "keys": {"C": "mi:machine_casing", "S": "mi:steel_frame", "I": "mi:insulation", "P": port(["item", "fluid", "energy"])},
    "head": [["CCCCC", "CCCCC"], ["PP@PP", "CCCCC"], ["CPCPC", "CCCCC"]],
    "segments": [{"name": "digester", "layers": [["SSSSS"], ["I...I"], ["SSSSS"]], "min": 1, "max": 4}],
    "tail": [["CCCCC"], ["CPPPC"], ["CCCCC"]],
    "ports": {"item": {"min": 2, "max": 4}, "fluid": {"min": 3, "max": 4}, "energy": {"min": 1, "max": 1}},
    "logic": "mi:process_machine",
    "parameters": {"process": "mi:alumina_refinery", "parallel_per_segment": True, "tick_interval": 10}})
recipe("alumina_refinery", "bayer", [("mi:bauxite_concentrate", 4)], [("mi:caustic_soda", 250), ("mi:low_pressure_steam", 1000)],
       [("mi:alumina", 2), ("mi:red_mud", 1, 1, True)], [("mi:caustic_soda", 200, 80, True)],
       duration=400, energy=("electric", 16000), conditions={"min_pressure": 10})
recipe("alumina_refinery", "cryolite", [("mi:fluorite", 2), ("mi:alumina", 1)], [("mi:sulfuric_acid", 250), ("mi:caustic_soda", 250)],
       [("mi:cryolite", 2)], [], duration=400, energy=("electric", 8000), priority=-1)

# 铝电解槽系列：模块化 2–16 槽，MV 每槽 60 kW；电加热预热到 960 °C，低于 920 °C 电解质凝固（冻槽）
structure("aluminum_smelter", {
    "kind": "modular", "controller": "mi:aluminum_smelter_controller",
    "keys": {"C": "mi:machine_casing", "R": "mi:refractory_bricks", "P": port(["item", "fluid", "energy"])},
    "head": [["CCCCC", "CCCCC"], ["PP@PP", "CCCCC"], ["CPCPC", "CCCCC"]],
    "segments": [{"name": "pot", "layers": [["RRRRR"], ["R...R"], ["CCCCC"]], "min": 2, "max": 16}],
    "tail": [["CCCCC"], ["CPPPC"], ["CCCCC"]],
    "ports": {"item": {"min": 1, "max": 2}, "fluid": {"min": 2, "max": 4}, "energy": {"min": 1, "max": 2}},
    "logic": "mi:process_machine",
    "parameters": {"process": "mi:aluminum_smelter", "parallel_per_segment": True, "tick_interval": 10,
                   "thermal": {"heat_capacity": 40000, "loss": 30, "target": 960, "max_heating": 120000,
                               "electric": True, "overheat": 1050, "scale_with_segments": True}}})
recipe("aluminum_smelter", "hall_heroult", [("mi:alumina", 8), ("mi:carbon_anode", 1)], [("mi:molten_cryolite", 40)], [],
       [("mi:molten_aluminum", 576, 960), ("mi:flue_gas", 400, 150, True)],
       duration=3200, energy=("electric", 60000), conditions={"min_temperature": 920}, heat=4800000)

# 前后工序：破碎、浮选、焦炉阳极、电弧炉熔冰晶石
recipe("jaw_crusher", "raw_copper", [("minecraft:raw_copper", 1)], [], [("mi:crushed_copper_ore", 2), ("minecraft:gravel", 1, 0.1, True)],
       duration=40, energy=("mechanical", 2500))
recipe("jaw_crusher", "copper_ore", [("#c:ores/copper", 1)], [], [("mi:crushed_copper_ore", 4), ("minecraft:gravel", 1, 0.1, True)],
       duration=60, energy=("mechanical", 2500))
recipe("jaw_crusher", "sphalerite", [("mi:sphalerite", 1)], [], [("mi:crushed_zinc_ore", 2), ("minecraft:gravel", 1, 0.1, True)],
       duration=40, energy=("mechanical", 2500))
recipe("jaw_crusher", "bauxite", [("mi:bauxite", 1)], [], [("mi:crushed_bauxite", 2)], duration=40, energy=("mechanical", 2500))
for ore, conc in [("copper", "copper"), ("zinc", "zinc")]:
    recipe("flotation", ore, [(f"mi:crushed_{ore}_ore", 1)], [("minecraft:water", 250), ("mi:flotation_reagent", 10)],
           [(f"mi:{conc}_concentrate", 1), (f"mi:{conc}_concentrate", 1, 0.25), ("mi:tailings", 1, 1, True)],
           [("minecraft:water", 200, 25, True)], duration=100, energy=[("mechanical", 2500), ("electric", 4000)], priority=10)
    recipe("flotation", f"{ore}_pine_oil", [(f"mi:crushed_{ore}_ore", 1)], [("minecraft:water", 250), ("mi:pine_oil", 20)],
           [(f"mi:{conc}_concentrate", 1), ("mi:tailings", 1, 1, True)],
           [("minecraft:water", 200, 25, True)], duration=100, energy=[("mechanical", 2500), ("electric", 4000)], priority=5)
recipe("flotation", "bauxite_washing", [("mi:crushed_bauxite", 1)], [("minecraft:water", 250)],
       [("mi:bauxite_concentrate", 1), ("mi:tailings", 1, 0.3, True)], [("minecraft:water", 200, 25, True)],
       duration=100, energy=[("mechanical", 2500), ("electric", 4000)])
recipe("coke_oven", "carbon_anode", [("mi:coke_dust", 4)], [("mi:coal_tar", 100)], [("mi:carbon_anode", 2)],
       duration=2400, conditions={"min_temperature": 1000}, priority=-1)
recipe("electric_arc_furnace", "cryolite", [("mi:cryolite", 4)], [], [], [("mi:molten_cryolite", 1000, 1000)],
       duration=200, energy=("electric", 60000))

# ======================== 流体热物性 ========================
GASES = {"blast_furnace_gas": {}, "hot_air": {}, "coke_oven_gas": {}, "compressed_air": {},
         "low_pressure_steam": {"boiling_point": 100}, "high_pressure_steam": {"boiling_point": 100},
         "sulfur_dioxide": {"hazardous": True}, "chlorine": {"hazardous": True, "corrosive": True},
         "hydrogen": {}, "flue_gas": {"hazardous": True}}
for g, extra in GASES.items():
    write(f"mi/fluid/{g}.json", dict({"specific_heat": 1000, "density": 5, "gaseous": True}, **extra))
LIQ = {"sulfuric_acid": {"density": 1830, "specific_heat": 1400, "corrosive": True},
       "caustic_soda": {"density": 1500, "specific_heat": 3500, "corrosive": True},
       "brine": {"density": 1200, "specific_heat": 3300},
       "molten_cryolite": {"density": 2100, "specific_heat": 1800, "freezing_point": 950}}
for l, props in LIQ.items():
    write(f"mi/fluid/{l}.json", props)

if __name__ == "__main__":
    print(f"wrote {len(written)} files")
