#!/usr/bin/env python3
"""Renders the ongoing notification as it appears in the shade, from the app's own
string resources and the same format strings the service uses.

These are previews of the notification content, not captures from a device.
"""
import os
import subprocess
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, "app/src/main/res")
JDK = "/downloads/tools/jdk-17.0.21.1+2/bin/java"


def strings(locale):
    def load(folder):
        out = {}
        path = os.path.join(RES, folder)
        if not os.path.isdir(path):
            return out
        for name in os.listdir(path):
            if name.endswith(".xml"):
                for el in ET.parse(os.path.join(path, name)).getroot():
                    if el.tag == "string":
                        out[el.get("name")] = el.text or ""
        return out
    base = load("values")
    if locale:
        base.update(load("values-" + locale))
    return base


def fmt(template, *args):
    out = template
    for i, value in enumerate(args, 1):
        out = out.replace("%" + str(i) + "$s", value)
    return out


def render(locale, out_png):
    s = strings(locale)
    clock = subprocess.run([JDK, "-Dfile.encoding=UTF-8", "-cp", "/tmp/vh:/downloads/tools/icu4j.jar", "PrintNotifStrings",
                            locale or "en", "America/Los_Angeles", "1797041280000", "2472000"],
                           capture_output=True, text=True).stdout
    values = dict(line.split("=", 1) for line in clock.strip().splitlines())
    title = fmt(s["notif_next_title"], s["isha"], values["clock"])
    text = fmt(s["notif_countdown"], values["countdown"])
    channel = s["notif_channel"]
    app = s["app_name"]
    direction = "rtl" if locale in ("ar", "fa", "ur") else "ltr"

    html = """<!doctype html><html dir="{dir}"><head><meta charset="utf-8"><style>
html,body{{margin:0;background:#0E0E0E;height:100%;
 font-family:'Noto Sans','Noto Naskh Arabic','Noto Sans Arabic',sans-serif;direction:{dir};}}
.wrap{{padding:14px 12px;}}
.head{{color:#8E9499;font-size:11px;margin:2px 6px 8px;letter-spacing:.04em;}}
.card{{background:#1C1F22;border-radius:22px;padding:14px 16px 16px;color:#F2F5F7;}}
.row{{display:flex;align-items:center;gap:7px;font-size:12px;color:#B9C0C6;}}
.icon{{width:16px;height:16px;border-radius:50%;background:#F5E6B3;position:relative;}}
.icon:after{{content:"";position:absolute;left:4px;top:1px;width:12px;height:12px;
 border-radius:50%;background:#1C1F22;}}
.chan{{font-size:11px;color:#8E9499;margin-top:3px;}}
.title{{font-size:15px;font-weight:600;margin-top:9px;}}
.text{{font-size:13px;color:#AEB6BD;margin-top:3px;}}
.cap{{margin-top:10px;font-size:10px;color:#5E6468;text-align:center;}}
</style></head><body><div class="wrap">
<div class="head">{channel}</div>
<div class="card">
  <div class="row"><div class="icon"></div><div>{app}</div><div>·</div><div>now</div></div>
  <div class="chan">{channel}</div>
  <div class="title">{title}</div>
  <div class="text">{text}</div>
</div>
<div class="cap">preview render · {locale} · built from the app's strings</div>
</div></body></html>""".format(dir=direction, channel=channel, app=app, title=title, text=text,
                             locale=locale or "en")
    out_png = os.path.abspath(out_png)
    html_path = out_png.replace(".png", ".html")
    with open(html_path, "w", encoding="utf-8") as f:
        f.write(html)
    subprocess.run(["google-chrome", "--headless", "--no-sandbox", "--disable-gpu", "--hide-scrollbars",
                    "--force-device-scale-factor=2", "--window-size=411,190",
                    "--screenshot=" + out_png, "file://" + html_path],
                   capture_output=True)
    return out_png, title, text, channel


if __name__ == "__main__":
    out_dir = sys.argv[1]
    os.makedirs(out_dir, exist_ok=True)
    for loc in ["en", "ar", "tr", "de", "fa", "ur", "fr", "it", "es"]:
        png, title, text, channel = render(loc, os.path.join(out_dir, "notification-%s.png" % loc))
        print(loc, "|", channel, "|", title, "|", text)
