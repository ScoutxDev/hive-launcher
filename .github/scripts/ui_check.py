#!/usr/bin/env python3
"""Emulator UI checks for the edit-mode interactions.

Runs against the debug build on a single-screen emulator (no overlay display)
after the smoke script has relaunched the app. Verifies:
  * long-press enters edit mode
  * dragging one Home widget onto another reorders widgets
  * dragging one bottom-screen widget onto another reorders them
  * removing and re-adding a bottom widget persists
"""

import json
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "dev.hive.launcher"


def adb(*args):
    result = subprocess.run(["adb", *args], capture_output=True, text=True)
    if result.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed: {result.stderr.strip()}")
    return result.stdout


def shell(*args):
    return adb("shell", *args)


def dump_ui():
    last = ""
    for _ in range(8):
        shell("uiautomator", "dump", "/sdcard/window.xml")
        xml = adb("exec-out", "cat", "/sdcard/window.xml")
        if xml.strip():
            try:
                return ET.fromstring(xml)
            except ET.ParseError as exc:
                last = str(exc)
        time.sleep(1)
    raise RuntimeError(f"could not dump UI hierarchy ({last})")


def find_text(root, value):
    return [n for n in root.iter("node") if n.attrib.get("text") == value]


def find_desc(root, value):
    return [n for n in root.iter("node") if n.attrib.get("content-desc") == value]


def bounds(node):
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
    if not match:
        raise ValueError(f"bad bounds: {node.attrib.get('bounds')}")
    return tuple(int(part) for part in match.groups())


def center(node):
    x1, y1, x2, y2 = bounds(node)
    return (x1 + x2) // 2, (y1 + y2) // 2


def wait_for_text(value, timeout=15):
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = dump_ui()
        nodes = find_text(root, value)
        if nodes:
            return root, nodes
        time.sleep(1)
    raise RuntimeError(f"UI text not found: {value!r}")


def wait_for_desc(value, timeout=15):
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = dump_ui()
        nodes = find_desc(root, value)
        if nodes:
            return root, nodes
        time.sleep(1)
    raise RuntimeError(f"UI content-desc not found: {value!r}")


def tap(x, y):
    shell("input", "tap", str(x), str(y))
    time.sleep(0.8)


def long_press(x, y):
    shell("input", "swipe", str(x), str(y), str(x), str(y), "1000")
    time.sleep(0.8)


def drag(x1, y1, x2, y2):
    shell("input", "swipe", str(x1), str(y1), str(x2), str(y2), "800")
    time.sleep(1.5)


def pref_list(name):
    xml = adb("shell", "run-as", APP, "cat", "shared_prefs/hive_launcher.xml")
    root = ET.fromstring(xml)
    for node in root.iter("string"):
        if node.attrib.get("name") == name:
            return json.loads(node.text or "[]")
    return None


def describe_ui(root):
    lines = []
    for node in root.iter("node"):
        text = node.attrib.get("text") or ""
        desc = node.attrib.get("content-desc") or ""
        if text or desc:
            lines.append(f"text={text!r} desc={desc!r} bounds={node.attrib.get('bounds')}")
    return "\n".join(lines[:220])


def main():
    print("UI CHECK: waiting for Home widget page")
    root, _ = wait_for_text("CONTINUE PLAYING")

    print("UI CHECK: long-press a widget to enter edit mode")
    continue_node = find_text(root, "CONTINUE PLAYING")[0]
    long_press(*center(continue_node))
    wait_for_text("Done")
    wait_for_desc("Add widget")
    print("UI CHECK: edit mode entered (Done + Add widget visible)")

    print("UI CHECK: verify the 2x2 widget grid rejects an extra widget")
    root = dump_ui()
    add_nodes = find_desc(root, "Add widget")
    if not add_nodes:
        raise RuntimeError("no add-widget control in edit mode")
    tap(*center(min(add_nodes, key=lambda node: center(node)[1])))
    wait_for_text("No room. Remove a widget first.")
    root = dump_ui()
    max_y = max(
        (bounds(node)[3] for node in root.iter("node") if node.attrib.get("bounds")),
        default=640,
    )
    tap(5, max_y // 2)
    deadline = time.time() + 8
    while time.time() < deadline:
        if not find_text(dump_ui(), "No room. Remove a widget first."):
            break
        time.sleep(0.5)
    else:
        raise RuntimeError("widget picker did not dismiss")

    print("UI CHECK: drag Playtime onto Battery")
    root = wait_for_text("Playtime")[0]
    playtime = find_text(root, "Playtime")[0]
    battery = find_text(root, "Battery")[0]
    drag(*center(playtime), *center(battery))
    order = pref_list("widgets")
    if order != ["continue", "battery", "playtime"]:
        raise RuntimeError(f"Home widget order after drag: {order}")

    print("UI CHECK: drag Recent onto Weather in the bottom panel")
    root = wait_for_text("Weather")[0]
    weather = find_text(root, "Weather")[0]
    recent = find_text(root, "Recent")[0]
    drag(*center(recent), *center(weather))
    bottom_order = pref_list("bottom_widgets")
    if bottom_order != ["recent", "weather"]:
        raise RuntimeError(f"Bottom widget order after drag: {bottom_order}")

    print("UI CHECK: remove the bottom Weather widget")
    root = wait_for_text("Weather")[0]
    weather_center = center(find_text(root, "Weather")[0])
    bottom_order_before_remove = pref_list("bottom_widgets")
    weather_position = bottom_order_before_remove.index("weather")
    remove_nodes = find_desc(root, "Remove widget")
    if not remove_nodes:
        raise RuntimeError("no remove-widget controls found")
    bottom_remove_nodes = [
        node for node in remove_nodes
        if abs(center(node)[1] - weather_center[1]) < 80
    ]
    bottom_remove_nodes.sort(key=lambda node: center(node)[0])
    if len(bottom_remove_nodes) != len(bottom_order_before_remove):
        raise RuntimeError(
            f"unexpected bottom remove controls: {len(bottom_remove_nodes)} "
            f"for {bottom_order_before_remove}"
        )
    target = bottom_remove_nodes[weather_position]
    tap(*center(target))
    deadline = time.time() + 8
    while time.time() < deadline:
        bottom_order = pref_list("bottom_widgets")
        if bottom_order == ["recent"]:
            break
        time.sleep(0.5)
    else:
        raise RuntimeError(f"Bottom widgets after remove: {pref_list('bottom_widgets')}")

    print("UI CHECK: re-add the bottom Weather widget with the + tile")
    root = wait_for_desc("Add widget")[0]
    add_nodes = find_desc(root, "Add widget")
    add_target = max(add_nodes, key=lambda node: center(node)[1])
    tap(*center(add_target))
    wait_for_text("Add a widget")
    root = wait_for_text("Weather")[0]
    tap(*center(find_text(root, "Weather")[0]))
    deadline = time.time() + 8
    while time.time() < deadline:
        bottom_order = pref_list("bottom_widgets")
        if bottom_order == ["recent", "weather"]:
            break
        time.sleep(0.5)
    else:
        raise RuntimeError(f"Bottom widgets after add: {pref_list('bottom_widgets')}")

    print("UI CHECK: drag Hive Settings onto Camera in the dock")
    root, _ = wait_for_desc("Add widget")
    settings_nodes = find_desc(root, "Hive Settings")
    camera_nodes = find_desc(root, "Camera")
    if not settings_nodes or not camera_nodes:
        raise RuntimeError("dock apps not found")
    drag(*center(settings_nodes[0]), *center(camera_nodes[0]))
    root, _ = wait_for_text("Name your folder")
    cancel_nodes = find_text(root, "Cancel")
    if cancel_nodes:
        tap(*center(cancel_nodes[0]))
    print("UI CHECK: dock drag opened the folder-name prompt")

    print("UI CHECK PASSED")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"UI CHECK FAILED: {exc}")
        try:
            print("--- visible UI nodes ---")
            print(describe_ui(dump_ui()))
        except Exception as inner:
            print(f"--- could not describe UI: {inner} ---")
        sys.exit(1)
