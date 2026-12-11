"""交直流电网新增方块的手绘贴图（主规格 4.6）：整流柜、逆变柜、直流发电机、功率阀组。

gen_assets.py 末尾调用，覆盖占位纯色贴图；用 mi_style 的机器面板打底。
柜体正面（facing）是出线面，背面是进线面。
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from mi_style import COPPER, GRAPHITE, GRAPHITE_DK, SAFETY, SHAFT_C, STEEL, circle, fill, groove, panel, plot, tint  # noqa: E402

SCREEN = (18, 30, 40)
WAVE = (90, 230, 140)
DC = (240, 200, 60)
SINE = [(0, 2), (1, 1), (2, 0), (3, 0), (4, 1), (5, 2), (6, 2), (7, 1)]


def sine(img, x0, y0, color):
    plot(img, [(x0 + x, y0 + y) for x, y in SINE], color)


def dc(img, x0, y0, color, n=8):
    plot(img, [(x0 + x, y0) for x in range(n)], color)
    plot(img, [(x0 + x, y0 + 1) for x in range(0, n, 2)], color)


def arrow(img, x, y, color):
    plot(img, [(x, y), (x + 1, y), (x + 2, y), (x + 1, y - 1), (x + 1, y + 1)], color)


def front(kind):
    """正面：窗口里画「进 → 出」：上半是进线电流，下半是出线电流；下方铜端子。"""
    accent = {"rectifier": (220, 150, 50), "inverter": (70, 170, 120), "dc_generator": (210, 120, 60)}[kind]
    img = panel(seed={"rectifier": 71, "inverter": 72, "dc_generator": 73}[kind])
    fill(img, (3, 3, 12, 3), accent)
    fill(img, (4, 5, 11, 11), SCREEN)
    if kind == "rectifier":
        sine(img, 4, 5, WAVE)
        dc(img, 4, 9, DC)
    elif kind == "inverter":
        dc(img, 4, 5, DC)
        sine(img, 4, 8, WAVE)
    else:
        circle(img, 7.5, 7.0, 0, 1.6, SHAFT_C)
        dc(img, 4, 9, DC)
    groove(img, (4, 5, 11, 11), depth=-20)
    fill(img, (4, 13, 5, 13), COPPER)
    fill(img, (10, 13, 11, 13), COPPER)
    plot(img, [(7, 13)], SAFETY)
    plot(img, [(8, 13)], WAVE)
    return img


def back(kind):
    """背面：进线接口。电进线是铜端子排，直流发电机是机械轴座。"""
    img = panel(seed={"rectifier": 74, "inverter": 75, "dc_generator": 76}[kind])
    if kind == "dc_generator":
        fill(img, (4, 4, 11, 11), SHAFT_C)
        fill(img, (5, 5, 10, 10), GRAPHITE)
        fill(img, (6, 6, 9, 9), GRAPHITE_DK)
        groove(img, (4, 4, 11, 11), depth=-24)
    else:
        fill(img, (4, 6, 11, 9), GRAPHITE_DK)
        for x in (5, 7, 9):
            fill(img, (x, 7, x + 1, 8), COPPER)
        groove(img, (4, 6, 11, 9), depth=-18)
    return img


def side(seed):
    """侧面：散热格栅。"""
    img = panel(seed=seed)
    for y in (4, 6, 8, 10):
        fill(img, (4, y, 11, y), GRAPHITE_DK)
        fill(img, (4, y + 1, 11, y + 1), tint(STEEL, 18))
    return img


def valve():
    """功率阀组：一串晶闸管圆片（灰盘夹铜极），两侧绝缘支架。"""
    img = panel(seed=77)
    fill(img, (2, 2, 3, 13), (200, 196, 180))
    fill(img, (12, 2, 13, 13), (200, 196, 180))
    for y in (3, 6, 9, 12):
        fill(img, (4, y, 11, y), tint(STEEL, 30))
        fill(img, (5, y + 1, 10, y + 1), COPPER) if y < 12 else None
        plot(img, [(4, y), (11, y)], GRAPHITE)
    return img


def scope(lit):
    """同步表：圆表盘、指针（顶部 = 同相），下方绿灯（满足合闸条件时亮）。"""
    img = panel(seed=81)
    circle(img, 7.5, 6.5, 0, 4.6, (236, 232, 218))
    circle(img, 7.5, 6.5, 4.0, 4.6, GRAPHITE)
    plot(img, [(7, 2), (8, 2)], (220, 60, 50))
    plot(img, [(7, 3), (8, 4), (8, 5), (7, 6)] if not lit else [(7, 3), (7, 4), (7, 5), (7, 6)], GRAPHITE_DK)
    fill(img, (6, 12, 9, 13), (70, 230, 110) if lit else (40, 70, 50))
    return img


def relay():
    """同期继电器：黑色继电器罩，两个指示灯和「≈」比较符号。"""
    img = panel(seed=82)
    fill(img, (4, 4, 11, 11), GRAPHITE)
    groove(img, (4, 4, 11, 11), depth=-20)
    plot(img, [(5, 6), (6, 5), (7, 6), (8, 7), (9, 6), (10, 5)], WAVE)
    plot(img, [(5, 9), (6, 8), (7, 9), (8, 10), (9, 9), (10, 8)], WAVE)
    plot(img, [(5, 13)], (70, 230, 110))
    plot(img, [(10, 13)], SAFETY)
    return img


def protection():
    """发电机保护：红色上沿，面板上一个圆形「G」发电机符号和复位按钮。"""
    img = panel(seed=83)
    fill(img, (3, 3, 12, 3), (200, 60, 50))
    circle(img, 7.5, 8, 2.6, 3.6, COPPER)
    plot(img, [(7, 7), (8, 7), (7, 8), (7, 9), (8, 9), (8, 8)], COPPER)
    fill(img, (11, 12, 12, 13), (200, 60, 50))
    return img


def paint(tex, assets, write_json):
    def save(img, name):
        img.save(os.path.join(tex, name + ".png"))

    for i, kind in enumerate(("rectifier", "inverter", "dc_generator")):
        name = {"rectifier": "rectifier_cabinet", "inverter": "inverter_cabinet", "dc_generator": "dc_generator"}[kind]
        save(front(kind), name + "_front")
        save(back(kind), name + "_back")
        save(side(78 + i), name)
        s = f"mi:block/{name}"
        write_json(os.path.join(assets, "models", "block", name + ".json"), {
            "parent": "minecraft:block/cube",
            "textures": {"north": s + "_front", "south": s + "_back", "east": s, "west": s, "up": s, "down": s,
                         "particle": s}})
    save(valve(), "power_valve")

    save(scope(False), "synchroscope")
    save(scope(True), "synchroscope_on")
    for name in ("synchroscope", "synchroscope_on"):
        write_json(os.path.join(assets, "models", "block", name + ".json"),
                   {"parent": "minecraft:block/cube_all", "textures": {"all": f"mi:block/{name}"}})
    write_json(os.path.join(assets, "blockstates", "synchroscope.json"), {"variants": {
        "lit=false": {"model": "mi:block/synchroscope"}, "lit=true": {"model": "mi:block/synchroscope_on"}}})
    save(relay(), "sync_check_relay")
    save(protection(), "generator_protection")
