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
