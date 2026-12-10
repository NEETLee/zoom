"""从 Iconify 拉 MingCute（Apache-2.0），生成 core/designsystem 的 ZoomIcons.kt。

    python scripts/gen_icons.py

和原型 prototype/v3/fetch_icons.py 用同一套图标；原型没有的（闪灯、天窗、OTA……）在下面 ICONS 里补。
路径直接编成 PathBuilder 调用：运行时解析 SVG 字符串会让切页卡一下。
"""
from __future__ import annotations

import json
import re
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "core/designsystem/src/main/java/net/neet/zoom/core/designsystem/icon/ZoomIcons.kt"
DRAWABLE = ROOT / "app/src/main/res/drawable"

# 桌面长按菜单的图标（AppShortcuts 运行时重新着色，颜色无所谓），和 App 内同一个字形。
SHORTCUTS = {
    "ic_shortcut_lock": "lock-line",
    "ic_shortcut_unlock": "unlock-line",
    "ic_shortcut_search": "horn-2-line",
    "ic_shortcut_climate": "fan-line",
}

# 通知栏小图标。系统只取 alpha，白色线性版直接能用。
NOTIFY = {
    "ic_notify_lock": "lock-line",
    "ic_notify_shield": "shield-line",
    "ic_notify_charge": "charging-pile-line",
    "ic_notify_battery": "battery-automotive-line",
    "ic_notify_calendar": "calendar-line",
}

# 桌面小组件按钮。RemoteViews 用 setColorFilter 跟主题着色，路径白色即可。
WIDGET = {
    "ic_widget_lock": "lock-line",
    "ic_widget_unlock": "unlock-line",
    "ic_widget_find": "horn-2-line",
    "ic_widget_sync": "refresh-2-line",
}

# Kotlin 名 -> (线性, 填充)。填充为 None 时 filled() 退回线性版。
ICONS: list[tuple[str, str, str | None]] = [
    ("Car", "car-line", "car-fill"),
    ("Scene", "magic-2-line", "magic-2-fill"),
    ("Energy", "flash-line", "flash-fill"),
    ("Me", "user-3-line", "user-3-fill"),
    ("Lock", "lock-line", "lock-fill"),
    ("Unlock", "unlock-line", "unlock-fill"),
    ("Ac", "fan-line", "fan-fill"),
    ("Win", "car-window-line", "car-window-fill"),
    ("Trunk", "zoom:trunk", None),
    ("Find", "horn-2-line", "horn-2-fill"),
    ("Horn", "volume-line", "volume-fill"),
    ("Flash", "low-beam-headlights-line", "low-beam-headlights-fill"),
    ("Roof", "sun-line", "sun-fill"),
    ("Shield", "shield-line", "shield-fill"),
    ("Pin", "location-line", "location-fill"),
    ("Heart", "heartbeat-line", "heartbeat-fill"),
    ("Bell", "notification-line", "notification-fill"),
    ("Back", "left-line", None),
    ("Chev", "right-line", None),
    ("Batt", "battery-automotive-line", "battery-automotive-fill"),
    ("Nav", "navigation-line", "navigation-fill"),
    ("Plus", "add-line", None),
    ("Minus", "minimize-line", None),
    ("Gear", "settings-3-line", "settings-3-fill"),
    ("Ota", "upload-2-line", "upload-2-fill"),
    ("Book", "book-2-line", "book-2-fill"),
    ("Calendar", "calendar-line", "calendar-fill"),
    ("Grid", "grid-line", "grid-fill"),
    ("Key", "key-2-line", "key-2-fill"),
    ("Clock", "time-line", "time-fill"),
    ("Pile", "charging-pile-line", "charging-pile-fill"),
    ("Route", "route-line", None),
    ("Chart", "chart-bar-line", "chart-bar-fill"),
    ("Close", "close-line", None),
    ("Logout", "exit-line", None),
    ("Check", "check-line", None),
    ("Sync", "refresh-2-line", None),
    ("Power", "power-line", None),
    ("Defrost", "front-windshield-defroster-line", "front-windshield-defroster-fill"),
    ("RearDefrost", "rear-windshield-defroster-line", "rear-windshield-defroster-fill"),
    ("Air", "wind-line", None),
    ("Export", "download-line", "download-fill"),
    ("Info", "information-line", "information-fill"),
    ("Odo", "dashboard-3-line", "dashboard-3-fill"),
    ("Coin", "coin-line", "coin-fill"),
    ("Phone", "cellphone-line", "cellphone-fill"),
    ("Eye", "eye-2-line", None),
]

# MingCute 没有像样的「尾门打开」，改用开源车控图标 cbi:tesla-trunk（MIT）。
CUSTOM = {
    "zoom:trunk": (
        '<path fill="currentColor" d="m21.548 13.358l-.248-.473l.013-1.291c.005-.206.27-.022.339-.215l.255-.891'
        'c.34-.635-.577-1.621-.912-1.557l-3.267-.687a11.4 11.4 0 0 1-1.768-.525l-.267-.1l2.293-2.324'
        'a.816.816 0 0 1 1.322.135l.307.377a1.115 1.115 0 0 0 1.582.148a.87.87 0 0 0 .078-1.254l-1.424-1.343'
        'a1.574 1.574 0 0 0-2.41 0l-3.67 3.514l-5.249-2.034a5.9 5.9 0 0 0-2.139-.4H3.046a1.046 1.046 0 0 0 0 2.092'
        'H6.1a5.4 5.4 0 0 1 1.932.365l7.121 2.758a13.5 13.5 0 0 0 2.035.608l.652.14c.7.152 1.844.126 1.5.759'
        'l-.229.436l.017 1.651l.566.993a1.1 1.1 0 0 1 .306.755v.585a1.08 1.08 0 0 1-1.08 1.08h-1.152'
        'c.013-.129.028-.256.032-.387c0-.045.007-.088.007-.132a5.062 5.062 0 1 0-10.124 0v.085'
        'c0 .147.017.29.032.434H3.046a1.047 1.047 0 0 0 0 2.093h5.383a5.027 5.027 0 0 0 8.633 0h2.3'
        'c1.509 0 2.613-.681 2.613-2.189L22 14.32a1.8 1.8 0 0 0-.452-.962'
        'M10.2 16.233c0-.032-.01-.063-.01-.1a2.551 2.551 0 1 1 5.1 0c0 .041-.01.079-.012.12a2.5 2.5 0 0 1-.053.4'
        'a2.55 2.55 0 0 1-1.386 1.773a2.46 2.46 0 0 1-2.24-.023a2.57 2.57 0 0 1-1.4-2.173Z"/>'
    ),
}

NUM = re.compile(r"[+-]?(?:\d*\.\d+|\d+\.?)(?:[eE][+-]?\d+)?")
ARITY = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}
INHERITED = ("fill", "fill-rule", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin",
             "stroke-miterlimit", "opacity", "fill-opacity", "stroke-opacity")


def fetch(names: list[str]) -> dict[str, str]:
    url = "https://api.iconify.design/mingcute.json?icons=" + ",".join(names)
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        data = json.load(r)
    if data.get("not_found"):
        raise SystemExit(f"mingcute 缺图标: {data['not_found']}")
    if (data.get("width", 24), data.get("height", 24)) != (24, 24):
        raise SystemExit("mingcute 不是 24 格了")
    icons = {k: v["body"] for k, v in data["icons"].items()}
    for name, alias in data.get("aliases", {}).items():
        icons[name] = icons[alias["parent"]]
    return icons


def fnum(n: float) -> str:
    if abs(n - round(n)) < 1e-6:
        return f"{int(round(n))}f"
    return f"{n:.4f}".rstrip("0").rstrip(".") + "f"


def commands(d: str) -> list[tuple[str, list[float]]]:
    """拆 SVG path。弧线的两个旗标是单个 0/1，可能和后面的数字连写（`a1 1 0 011 1`）。"""
    out: list[tuple[str, list[float]]] = []
    i, n = 0, len(d)
    cmd: str | None = None
    args: list[float] = []

    def skip(j: int) -> int:
        while j < n and d[j] in ", \t\r\n":
            j += 1
        return j

    while True:
        i = skip(i)
        if i >= n:
            break
        ch = d[i]
        if ch.isalpha():
            if ch.upper() not in ARITY:
                raise ValueError(f"未知命令 {ch!r}: {d}")
            if args:
                raise ValueError(f"{cmd} 参数不全 {args}: {d}")
            cmd = ch
            i += 1
            if cmd in "Zz":
                out.append(("Z", []))
            continue
        if cmd is None or cmd in "Zz":
            raise ValueError(f"数字前没有命令: {d[i:i + 20]!r}")
        need = ARITY[cmd.upper()]
        if cmd.upper() == "A" and len(args) in (3, 4):
            if d[i] not in "01":
                raise ValueError(f"弧线旗标不是 0/1: {d[i:i + 20]!r}")
            args.append(float(d[i]))
            i += 1
        else:
            m = NUM.match(d, i)
            if not m:
                raise ValueError(f"解析不了: {d[i:i + 20]!r}")
            args.append(float(m.group()))
            i = m.end()
        if len(args) == need:
            out.append((cmd, args))
            args = []
            if cmd in "Mm":
                cmd = "l" if cmd == "m" else "L"
    if args:
        raise ValueError(f"末尾参数不全 {args}: {d}")
    return out


def emit(cmd: str, a: list[float]) -> str:
    rel = cmd.islower()
    c = cmd.upper()
    r = "Relative" if rel else ""
    f = ", ".join(fnum(x) for x in a)
    match c:
        case "Z":
            return "close()"
        case "M":
            return f"moveTo{r}({f})"
        case "L":
            return f"lineTo{r}({f})"
        case "H":
            return f"horizontalLineTo{r}({f})"
        case "V":
            return f"verticalLineTo{r}({f})"
        case "C":
            return f"curveTo{r}({f})"
        case "S":
            return f"reflectiveCurveTo{r}({f})"
        case "Q":
            return f"quadTo{r}({f})"
        case "T":
            return f"reflectiveQuadTo{r}({f})"
        case "A":
            rx, ry, rot, large, sweep, x, y = a
            b = lambda v: "true" if v else "false"  # noqa: E731
            return f"arcTo{r}({fnum(rx)}, {fnum(ry)}, {fnum(rot)}, {b(large)}, {b(sweep)}, {fnum(x)}, {fnum(y)})"
    raise ValueError(cmd)


def shape_d(tag: str, at: dict[str, str]) -> str:
    g = lambda k, dflt="0": float(at.get(k, dflt))  # noqa: E731
    match tag:
        case "path":
            return at["d"]
        case "circle":
            cx, cy, r = g("cx"), g("cy"), g("r")
            return f"M{cx - r} {cy}a{r} {r} 0 1 0 {2 * r} 0a{r} {r} 0 1 0 {-2 * r} 0z"
        case "ellipse":
            cx, cy, rx, ry = g("cx"), g("cy"), g("rx"), g("ry")
            return f"M{cx - rx} {cy}a{rx} {ry} 0 1 0 {2 * rx} 0a{rx} {ry} 0 1 0 {-2 * rx} 0z"
        case "line":
            return f"M{g('x1')} {g('y1')}L{g('x2')} {g('y2')}"
        case "rect":
            x, y, w, h = g("x"), g("y"), g("width"), g("height")
            rx = float(at.get("rx", at.get("ry", "0")))
            ry = float(at.get("ry", at.get("rx", "0")))
            if rx == 0 and ry == 0:
                return f"M{x} {y}h{w}v{h}h{-w}z"
            return (f"M{x + rx} {y}h{w - 2 * rx}a{rx} {ry} 0 0 1 {rx} {ry}v{h - 2 * ry}"
                    f"a{rx} {ry} 0 0 1 {-rx} {ry}h{-(w - 2 * rx)}a{rx} {ry} 0 0 1 {-rx} {-ry}"
                    f"v{-(h - 2 * ry)}a{rx} {ry} 0 0 1 {rx} {-ry}z")
    raise SystemExit(f"不支持的元素 <{tag}>")


def shapes(body: str):
    root = ET.fromstring(f"<svg>{body}</svg>")

    def walk(el, inherited: dict[str, str]):
        for child in el:
            tag = child.tag.split("}")[-1]
            at = dict(inherited)
            at.update({k: v for k, v in child.attrib.items() if k in INHERITED})
            if "transform" in child.attrib:
                raise SystemExit(f"不支持 transform: {body[:120]}")
            if tag == "g":
                yield from walk(child, at)
            else:
                yield tag, {**child.attrib, **at}

    yield from walk(root, {})


def paint(at: dict[str, str]) -> str | None:
    """返回 Kotlin path(...) 的参数；整条不可见时返回 None。"""
    fill = at.get("fill", "currentColor")
    stroke = at.get("stroke", "none")
    for k in ("fill", "stroke"):
        v = at.get(k, "none")
        if v not in ("none", "currentColor"):
            raise SystemExit(f"{k}={v} 不是 currentColor，着色会出错")
    parts = []
    if fill != "none":
        parts.append("fill = Ink")
        if at.get("fill-rule") == "evenodd":
            parts.append("pathFillType = PathFillType.EvenOdd")
        if "fill-opacity" in at:
            parts.append(f"fillAlpha = {fnum(float(at['fill-opacity']))}")
    if stroke != "none":
        parts.append("stroke = Ink")
        parts.append(f"strokeLineWidth = {fnum(float(at.get('stroke-width', '1')))}")
        cap = at.get("stroke-linecap", "butt")
        join = at.get("stroke-linejoin", "miter")
        if cap != "butt":
            parts.append(f"strokeLineCap = StrokeCap.{cap.capitalize()}")
        if join != "miter":
            parts.append(f"strokeLineJoin = StrokeJoin.{join.capitalize()}")
        if "stroke-miterlimit" in at:
            parts.append(f"strokeLineMiter = {fnum(float(at['stroke-miterlimit']))}")
        if "stroke-opacity" in at:
            parts.append(f"strokeAlpha = {fnum(float(at['stroke-opacity']))}")
    if "opacity" in at:
        raise SystemExit(f"不支持 opacity: {at}")
    return ", ".join(parts) if parts else None


def icon_block(prop: str, src: str, body: str) -> str:
    paths = []
    for tag, at in shapes(body):
        p = paint(at)
        if p is None:
            continue
        cmds = "\n".join(f"            {emit(c, a)}" for c, a in commands(shape_d(tag, at)))
        paths.append(f"        path({p}) {{\n{cmds}\n        }}")
    if not paths:
        raise SystemExit(f"{src} 没有可见路径")
    label = src if src.startswith("zoom:") else f"mingcute:{src}"
    return (f"    /** `{label}` */\n"
            f"    val {prop}: ImageVector = icon(\"{src}\") {{\n" + "\n".join(paths) + "\n    }")


def svg_d(cmds: list[tuple[str, list[float]]]) -> str:
    """规整成 Android PathParser 稳吃的写法：旗标单独成段，不靠连写。"""
    def num(v: float) -> str:
        return fnum(v)[:-1]
    return " ".join(c if c == "Z" else c + " ".join(num(x) for x in a) for c, a in cmds)


def vector_xml(src: str, body: str) -> str:
    out = []
    for tag, at in shapes(body):
        if paint(at) is None:
            continue
        lines = [f'        android:pathData="{svg_d(commands(shape_d(tag, at)))}"']
        if at.get("fill", "currentColor") != "none":
            lines.append('        android:fillColor="#FFFFFFFF"')
            if at.get("fill-rule") == "evenodd":
                lines.append('        android:fillType="evenOdd"')
        if at.get("stroke", "none") != "none":
            lines.append('        android:strokeColor="#FFFFFFFF"')
            lines.append(f'        android:strokeWidth="{fnum(float(at.get("stroke-width", "1")))[:-1]}"')
            if (cap := at.get("stroke-linecap", "butt")) != "butt":
                lines.append(f'        android:strokeLineCap="{cap}"')
            if (join := at.get("stroke-linejoin", "miter")) != "miter":
                lines.append(f'        android:strokeLineJoin="{join}"')
        out.append("    <path\n" + "\n".join(lines) + " />")
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f"<!-- mingcute:{src}，由 scripts/gen_icons.py 生成 -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="24"\n'
        '    android:viewportHeight="24">\n'
        + "\n".join(out) + "\n</vector>\n"
    )


def main() -> None:
    wanted = sorted({n for _, line, fill in ICONS for n in (line, fill) if n and n not in CUSTOM}
                    | set(SHORTCUTS.values()) | set(NOTIFY.values()) | set(WIDGET.values()))
    bodies = {**fetch(wanted), **CUSTOM}
    blocks = []
    pairs = []
    for prop, line, fill in ICONS:
        blocks.append(icon_block(prop, line, bodies[line]))
        if fill:
            blocks.append(icon_block(f"{prop}Fill", fill, bodies[fill]))
            pairs.append(f"        put({prop}, {prop}Fill)")
    body = "\n\n".join(blocks)
    pair_lines = "\n".join(pairs)
    text = f'''package net.neet.zoom.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import java.util.IdentityHashMap

// 由 scripts/gen_icons.py 生成，别手改：改那边的清单再跑一遍。

private val Ink = SolidColor(Color.White)

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "MingCute.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

/**
 * 全套图标来自 [MingCute](https://www.mingcute.com/)（Apache-2.0，见 third_party/MingCute-LICENSE.txt），
 * 线性 2px 描边 / 填充成对，尾门图标采用 `cbi:tesla-trunk`（MIT）。路径编译期写死，启动时 [warm] 一次建好。
 * 路径一律白色，由 ColorFilter 着色。
 */
object ZoomIcons {{
    fun warm() {{
        Car
    }}

    /** 选中 / 开启时用的填充版；没有填充版的原样返回。 */
    fun filled(icon: ImageVector): ImageVector = fills[icon] ?: icon

{body}

    private val fills = IdentityHashMap<ImageVector, ImageVector>().apply {{
{pair_lines}
    }}
}}
'''
    OUT.write_text(text, encoding="utf-8", newline="\n")
    print(f"写入 {len(blocks)} 个图标 -> {OUT.relative_to(ROOT)}")
    write_drawables(SHORTCUTS, bodies)
    print(f"写入 {len(SHORTCUTS)} 个快捷方式图标 -> {DRAWABLE.relative_to(ROOT)}")
    write_drawables(NOTIFY, bodies)
    print(f"写入 {len(NOTIFY)} 个通知图标 -> {DRAWABLE.relative_to(ROOT)}")
    write_drawables(WIDGET, bodies)
    print(f"写入 {len(WIDGET)} 个小组件图标 -> {DRAWABLE.relative_to(ROOT)}")


def write_drawables(table: dict[str, str], bodies: dict[str, str]) -> None:
    for res, src in table.items():
        (DRAWABLE / f"{res}.xml").write_text(vector_xml(src, bodies[src]), encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
