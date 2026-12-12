#!/usr/bin/env python3
"""Renders the app's real layout XML + string resources into HTML previews.

This is a preview of the layouts (the same XML, colours, strings and spacing the
app inflates), rendered by a browser. It is not a capture from an Android device.
"""
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

A = "{http://schemas.android.com/apk/res/android}"
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, "app/src/main/res")

AR_DIGITS = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
FA_DIGITS = str.maketrans("0123456789", "۰۱۲۳۴۵۶۷۸۹")


def load_values(folder):
    out = {}
    path = os.path.join(RES, folder)
    if not os.path.isdir(path):
        return out
    for name in os.listdir(path):
        if not name.endswith(".xml"):
            continue
        tree = ET.parse(os.path.join(path, name))
        for el in tree.getroot():
            if el.tag in ("string", "color"):
                out[(el.tag, el.get("name"))] = el.text or ""
    return out


STYLES = {}


def load_styles():
    path = os.path.join(RES, "values", "styles.xml")
    if not os.path.exists(path):
        return
    for el in ET.parse(path).getroot():
        if el.tag == "style":
            attrs = {}
            for item in el:
                attrs[item.get("name")] = item.text
            STYLES[el.get("name")] = attrs


COLORS = {}
for key, value in load_values("values").items():
    if key[0] == "color":
        COLORS[key[1]] = value


def strings(locale):
    base = load_values("values")
    if locale:
        base.update(load_values("values-" + locale))
    return {k[1]: v for k, v in base.items() if k[0] == "string"}


DRAWABLES = {
    "card": "background:#0F4749;border:1px solid #1C6264;border-radius:20px;",
    "row_next": "background:#1A5F60;border-radius:14px;",
    "btn_round": "background:#1A5F60;border-radius:50%;",
    "bg_main": "background:linear-gradient(180deg,#0B3B3C 0%,#061F20 100%);",
}

VECTORS = {}


def load_vectors():
    d = os.path.join(RES, "drawable")
    for name in os.listdir(d):
        if not name.endswith(".xml"):
            continue
        tree = ET.parse(os.path.join(d, name))
        root = tree.getroot()
        if not root.tag.endswith("vector"):
            continue
        paths = []
        for p in root:
            data = p.get(A + "pathData")
            if data:
                color = p.get(A + "fillColor", "#FFF5E6B3")
                color = COLORS.get(color[1:], color) if color.startswith("@") else color
                paths.append('<path d="%s" fill="%s"/>' % (data, color.replace("#FF", "#")))
        VECTORS[name] = ('<svg viewBox="0 0 24 24" width="100%%" height="100%%">%s</svg>'
                         % "".join(paths))


ICONS = {
    "ic_settings": (
        '<div style="width:100%;height:100%;position:relative;">'
        '<div style="position:absolute;top:6%;left:0;right:0;height:9%;background:#F5E6B3;"></div>'
        '<div style="position:absolute;top:45%;left:0;right:0;height:9%;background:#F5E6B3;"></div>'
        '<div style="position:absolute;bottom:6%;left:0;right:0;height:9%;background:#F5E6B3;"></div>'
        '<div style="position:absolute;top:0;left:22%;width:34%;height:30%;background:#F5E6B3;'
        'transform:rotate(45deg);"></div>'
        '<div style="position:absolute;top:35%;right:16%;width:34%;height:30%;background:#F5E6B3;'
        'transform:rotate(45deg);"></div>'
        '<div style="position:absolute;bottom:0;left:16%;width:34%;height:30%;background:#F5E6B3;'
        'transform:rotate(45deg);"></div></div>'),
    "ic_pin": (
        '<div style="width:100%;height:100%;position:relative;">'
        '<div style="position:absolute;left:0;top:0;width:100%;height:70%;border-radius:50%;'
        'border:2px solid #9DBDB5;box-sizing:border-box;"></div>'
        '<div style="position:absolute;left:35%;top:52%;width:30%;height:48%;'
        'background:#9DBDB5;clip-path:polygon(50% 100%,0 0,100% 0);"></div></div>'),
}


ICONS["ic_back"] = (
    '<div style="width:100%;height:100%;position:relative;">'
    '<div style="position:absolute;left:24%;top:18%;width:52%;height:52%;'
    'border-left:3px solid #F5E6B3;border-bottom:3px solid #F5E6B3;'
    'transform:rotate(45deg);"></div></div>')


def resolve(value, strings_, locale):
    if value is None:
        return None
    if value.startswith("@string/"):
        text = strings_.get(value[8:], value)
        return text
    if value.startswith("@color/"):
        return COLORS.get(value[7:], "#FFFFFF")
    if value.startswith("?android:attr/"):
        return None
    return value


def apply_style(el):
    """Copies attributes from style="@style/X" onto the element, Android style resolution."""
    ref = el.get("style")
    if not ref or not ref.startswith("@style/"):
        return el
    attrs = STYLES.get(ref[7:])
    if not attrs:
        return el
    for name, value in attrs.items():
        key = name if name.startswith("{") else A + name.replace("android:", "")
        if el.get(key) is None:
            el.set(key, value)
    return el


def size(value):
    if value is None:
        return None
    m = re.match(r"^(-?[\d.]+)(dp|sp|px)?$", value)
    if not m:
        return None
    return float(m.group(1))


def is_rtl(locale):
    return locale in ("ar", "fa", "ur")


def digits(text, locale):
    if locale == "ar" or locale == "ur":
        return text.translate(AR_DIGITS)
    if locale == "fa":
        return text.translate(FA_DIGITS)
    return text


class Renderer:
    def __init__(self, locale, overrides, fillers, rows):
        self.locale = locale
        self.strings = strings(locale)
        self.overrides = overrides
        self.fillers = fillers
        self.rows = rows

    def style(self, el, tag):
        css = []
        w = el.get(A + "layout_width")
        h = el.get(A + "layout_height")
        weight = el.get(A + "layout_weight")
        if w == "0dp" and weight:
            css.append("flex:%s 1 0;" % weight)
        elif w == "match_parent":
            css.append("align-self:stretch;width:auto;")
        elif w == "wrap_content":
            css.append("width:auto;")
        elif size(w) is not None:
            css.append("width:%spx;" % size(w))
        if h == "0dp" and weight:
            css.append("flex:%s 1 0;" % weight)
        elif h == "match_parent":
            css.append("height:100%;")
        elif h == "wrap_content":
            css.append("height:auto;")
        elif size(h) is not None:
            css.append("height:%spx;" % size(h))
        for side, prop in (("Start", "left"), ("End", "right"), ("Top", "top"), ("Bottom", "bottom"),
                           ("Left", "left"), ("Right", "right")):
            v = size(el.get(A + "layout_margin" + side))
            if v is not None:
                css.append("margin-%s:%spx;" % (prop if not is_rtl(self.locale) else
                                                {"left": "right", "right": "left"}.get(prop, prop), v))
        v = size(el.get(A + "layout_margin"))
        if v is not None:
            css.append("margin:%spx;" % v)
        for side, prop in (("Start", "inline-start"), ("End", "inline-end"), ("Top", "top"),
                           ("Bottom", "bottom"), ("Left", "left"), ("Right", "right")):
            v = size(el.get(A + "padding" + side))
            if v is not None:
                css.append("padding-%s:%spx;" % (prop, v))
        v = size(el.get(A + "padding"))
        if v is not None:
            css.append("padding:%spx;" % v)
        ts = size(el.get(A + "textSize"))
        if ts is not None:
            css.append("font-size:%spx;" % ts)
        color = resolve(el.get(A + "textColor"), self.strings, self.locale)
        if color:
            css.append("color:%s;" % color)
        if el.get(A + "textStyle") == "bold":
            css.append("font-weight:700;")
        ls = el.get(A + "letterSpacing")
        if ls:
            css.append("letter-spacing:%sem;" % ls)
        bg = el.get(A + "background")
        if bg and bg.startswith("@drawable/"):
            css.append(DRAWABLES.get(bg[10:], ""))
        elif bg and bg.startswith("@color/"):
            css.append("background:%s;" % COLORS.get(bg[7:], "#000"))
        gravity = (el.get(A + "gravity") or "").split("|")
        if "center" in gravity:
            css.append("justify-content:center;align-items:center;text-align:center;")
        else:
            if "center_vertical" in gravity:
                css.append("align-items:center;")
            if "center_horizontal" in gravity:
                css.append("align-items:center;")
        if tag in ("TextView", "EditText") and "center" in gravity:
            css.append("text-align:center;")
        if tag in ("TextView", "EditText") and "center_horizontal" in gravity:
            css.append("text-align:center;")
        if el.get(A + "visibility") == "gone":
            css.append("display:none;")
        if el.get(A + "maxLines") == "1":
            css.append("white-space:nowrap;overflow:hidden;text-overflow:ellipsis;")
        if el.get(A + "fontFeatureSettings") == "tnum":
            css.append("font-variant-numeric:tabular-nums;")
        return "".join(css)

    def render(self, el):
        tag = el.tag.split("}")[-1]
        el = apply_style(el)
        css = self.style(el, tag)
        if "display:none" in css:
            return ""
        ident = el.get(A + "id")
        ident = ident[5:] if ident and ident.startswith("@+id/") else ""
        extra = ' data-id="%s"' % ident if ident else ""

        if tag == "LinearLayout":
            direction = "column" if el.get(A + "orientation") == "vertical" else "row"
            inner = ""
            if ident in self.fillers:
                for row in self.fillers[ident]:
                    inner += self.row(ident, row)
            else:
                for child in el:
                    inner += self.render(child)
            return '<div%s style="display:flex;flex-direction:%s;%s">%s</div>' % (
                extra, direction, css, inner)
        if tag == "Space":
            return '<div style="flex:1;"></div>'
        if tag == "TextView":
            text = self.overrides.get(ident)
            if text is None:
                text = resolve(el.get(A + "text"), self.strings, self.locale) or ""
            text = digits(text, self.locale)
            return '<div%s style="%s;display:flex;align-items:center;">%s</div>' % (
                extra, css, text)
        if tag == "EditText":
            typed = self.overrides.get(ident)
            hint = resolve(el.get(A + "hint"), self.strings, self.locale) or ""
            if typed is not None:
                return ('<div%s style="%s;display:flex;align-items:center;color:#F0F6F2;">%s</div>'
                        % (extra, css, digits(typed, self.locale)))
            return ('<div%s style="%s;display:flex;align-items:center;color:#9DBDB5;">%s</div>'
                    % (extra, css, digits(hint, self.locale)))
        if tag == "ImageView":
            src = el.get(A + "src")
            name = src[10:] if src and src.startswith("@drawable/") else ""
            return '<div%s style="%s;display:flex;">%s</div>' % (extra, css, ICONS.get(name, ""))
        if tag == "ImageButton":
            src = el.get(A + "src")
            name = src[10:] if src and src.startswith("@drawable/") else ""
            return ('<div%s style="%s;display:flex;align-items:center;justify-content:center;">'
                    '<div style="width:62%%;height:62%%;">%s</div></div>' % (extra, css, ICONS.get(name, "")))
        if tag == "Spinner":
            value = self.overrides.get(ident, "")
            return ('<div%s style="%s;display:flex;align-items:center;justify-content:space-between;'
                    'padding:0 16px;font-size:15px;color:#F0F6F2;">'
                    '<span>%s</span><span style="color:#9DBDB5;">▾</span></div>'
                    % (extra, css, digits(value, self.locale)))
        if tag == "Switch":
            return ('<div%s style="%s;display:flex;align-items:center;">'
                    '<div style="width:44px;height:26px;border-radius:13px;background:#1A5F60;'
                    'border:1px solid #2F7C7D;position:relative;">'
                    '<div style="position:absolute;top:2px;%s:2px;width:20px;height:20px;border-radius:50%%;'
                    'background:#9DBDB5;"></div></div></div>'
                    % (extra, css, "right" if is_rtl(self.locale) else "left"))
        if tag == "ListView":
            inner = "".join(self.row(ident, r) for r in self.fillers.get(ident, []))
            return '<div%s style="%s;display:flex;flex-direction:column;">%s</div>' % (extra, css, inner)
        if tag == "ScrollView":
            inner = "".join(self.render(child) for child in el)
            return '<div style="%s;display:flex;flex-direction:column;height:100%%;overflow:hidden;">%s</div>' % (
                css, inner)
        inner = "".join(self.render(child) for child in el)
        return '<div%s style="%s">%s</div>' % (extra, css, inner)

    def row(self, container, values):
        if container == "prayer_list":
            name, time, color = values
            pill = "background:#1A5F60;border-radius:14px;" if color == "#F5E6B3" else ""
            weight = "700" if color == "#F5E6B3" else "400"
            return ('<div style="display:flex;align-items:center;padding:13px 16px;%s">'
                    '<div style="flex:1;font-size:17px;font-weight:%s;color:%s;">%s</div>'
                    '<div style="font-size:17px;font-weight:%s;color:%s;font-variant-numeric:tabular-nums;">%s</div></div>'
                    % (pill, weight, color, digits(name, self.locale), weight, color, digits(time, self.locale)))
        if container == "adjust_list":
            name, value = values
            return ('<div style="display:flex;align-items:center;padding:8px 10px;">'
                    '<div style="flex:1;font-size:16px;color:#F0F6F2;">%s</div>'
                    '<div style="width:34px;height:34px;border-radius:50%%;background:#1A5F60;color:#F5E6B3;'
                    'display:flex;align-items:center;justify-content:center;font-size:18px;">−</div>'
                    '<div style="width:48px;text-align:center;font-size:16px;color:#F5E6B3;">%s</div>'
                    '<div style="width:34px;height:34px;border-radius:50%%;background:#1A5F60;color:#F5E6B3;'
                    'display:flex;align-items:center;justify-content:center;font-size:18px;">+</div></div>'
                    % (digits(name, self.locale), digits(value, self.locale)))
        if container == "days":
            day, weekday, gregorian, today = values[0], values[1], values[2], values[3]
            cells = values[4:9]
            bg = "background:#1A5F60;border-radius:14px;" if today else ""
            strong = "#F5E6B3" if today else "#F0F6F2"
            soft = "#F5E6B3" if today else "#9DBDB5"
            out = ['<div style="display:flex;align-items:center;padding:7px 10px;%s">' % bg]
            out.append('<div style="width:26px;font-size:13px;font-weight:700;color:#F5E6B3;">%s</div>'
                       % digits(day, self.locale))
            out.append('<div style="width:88px;display:flex;flex-direction:column;">'
                       '<div style="font-size:10px;color:%s;white-space:nowrap;overflow:hidden;">%s</div>'
                       '<div style="font-size:9px;color:%s;white-space:nowrap;overflow:hidden;">%s</div></div>'
                       % (strong, weekday, soft, gregorian))
            for cell in cells:
                out.append('<div style="flex:1;text-align:center;font-size:10px;color:%s;'
                           'font-variant-numeric:tabular-nums;white-space:nowrap;">%s</div>'
                           % (strong, digits(cell, self.locale)))
            out.append('</div>')
            return "".join(out)
        name, detail = values
        return ('<div style="display:flex;flex-direction:column;padding:12px 14px;">'
                '<div style="font-size:16px;color:#F0F6F2;">%s</div>'
                '<div style="font-size:12px;color:#9DBDB5;margin-top:2px;">%s</div></div>'
                % (digits(name, self.locale), digits(detail, self.locale)))


FONT = ("font-family:'Noto Sans','Noto Naskh Arabic','Noto Kufi Arabic','Noto Sans Arabic',"
        "'Liberation Sans',sans-serif;")


def build(layout, locale, overrides, fillers, out_path):
    load_vectors()
    load_styles()
    tree = ET.parse(os.path.join(RES, "layout", layout + ".xml"))
    r = Renderer(locale, overrides, fillers, None)
    body = r.render(tree.getroot())
    direction = "rtl" if is_rtl(locale) else "ltr"
    font = FONT
    if is_rtl(locale):
        font = ("font-family:'Noto Naskh Arabic','Noto Sans Arabic','Noto Kufi Arabic',"
                "'Noto Sans','Liberation Sans',sans-serif;")
    html = ("<!doctype html><html dir=\"@DIR@\"><head><meta charset=\"utf-8\">"
            "<style>html,body{margin:0;padding:0;background:#000;height:100%;}"
            "body{@FONT@ direction:@DIR@;}"
            "*{box-sizing:border-box;}</style></head><body>@BODY@</body></html>")
    html = html.replace("@DIR@", direction).replace("@FONT@", font).replace("@BODY@", body)
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(html)
    return out_path


if __name__ == "__main__":
    spec = json.load(open(sys.argv[1], encoding="utf-8"))
    for item in spec:
        build(item["layout"], item["locale"], item.get("overrides", {}),
              item.get("fillers", {}), item["out"])
        print("wrote", item["out"])
