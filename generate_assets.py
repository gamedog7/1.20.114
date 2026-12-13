import json
import os
import struct
import zlib

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets_build", "assets", "minecraft")

# (id, motif, accent_rgb)
TEMPLATES = [
    ("tpl_tnt_cannon", "cannon", (229, 57, 53)),
    ("tpl_long_range_cannon", "cannon_heavy", (183, 28, 28)),
    ("tpl_rapid_fire_cannon", "cannon_auto", (255, 87, 34)),
    ("tpl_arrow_cannon", "arrow", (255, 152, 0)),
    ("tpl_firework_artillery", "firework", (224, 64, 251)),
    ("tpl_tnt_mortar", "mortar", (216, 67, 21)),
    ("tpl_orbital_railgun", "orbital", (0, 229, 255)),
    ("tpl_nuke_tnt_array", "nuke", (213, 0, 0)),
    ("tpl_scatter_cannon", "scatter", (255, 112, 67)),
    ("tpl_piston_door_2x2", "door", (76, 175, 80)),
    ("tpl_piston_door_3x3", "vault", (46, 125, 50)),
    ("tpl_hidden_staircase", "stairs", (141, 110, 99)),
    ("tpl_auto_sorter", "sorter", (33, 150, 243)),
    ("tpl_auto_farm", "farm", (102, 187, 106)),
    ("tpl_flying_machine", "flyer", (118, 255, 3)),
    ("tpl_redstone_clock", "clock", (255, 193, 7)),
    ("tpl_t_flip_flop", "logic", (156, 39, 176)),
    ("tpl_combination_lock", "lock", (96, 125, 139)),
]


def make_png(path, w, h, pixel_fn):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            r, g, b, a = pixel_fn(x, y, w, h)
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def write_json(rel_path, data):
    full = os.path.join(ASSETS, rel_path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)


def blueprint_icon(motif, accent):
    ar, ag, ab = accent

    def fn(x, y, w, h):
        # Blueprint card frame (32x32)
        if x < 2 or x >= 30 or y < 2 or y >= 30:
            return (0, 0, 0, 0)
        if x in (2, 29) or y in (2, 29):
            return (220, 235, 255, 255)
        if x in (3, 28) or y in (3, 28):
            return (ar, ag, ab, 255)

        # Redstone corner pin
        if (x in (5, 6) and y in (5, 6)) or (x in (25, 26) and y in (25, 26)):
            return (255, 50, 40, 255)

        # Blueprint grid background
        is_grid = (x % 4 == 0) or (y % 4 == 0)
        bg = (22, 54, 102, 255) if is_grid else (16, 42, 84, 255)

        # Motif drawing in center
        cx, cy = 16, 16
        dx, dy = x - cx, y - cy

        if motif in ("cannon", "cannon_heavy", "cannon_auto", "scatter"):
            # Cannon barrel silhouette + redstone spark
            if -7 <= dx <= 6 and -2 <= dy <= 2:
                return (230, 235, 240, 255)
            if -8 <= dx <= -4 and -4 <= dy <= 4:
                return (ar, ag, ab, 255)
            if 7 <= dx <= 9 and -1 <= dy <= 1:
                return (255, 210, 60, 255)
        elif motif == "orbital":
            # Orbital ring + vertical laser beam
            dist2 = dx * dx + dy * dy
            if 36 <= dist2 <= 64:
                return (0, 240, 255, 255)
            if abs(dx) <= 1 and -4 <= dy <= 9:
                return (255, 245, 160, 255)
        elif motif == "nuke":
            if abs(dx) <= 6 and abs(dy) <= 6:
                if (dx + dy) % 2 == 0:
                    return (245, 45, 45, 255)
                return (255, 220, 220, 255)
        elif motif == "mortar":
            if -4 <= dx <= 4 and 0 <= dy <= 7:
                return (210, 215, 220, 255)
            if abs(dx) <= 1 and -7 <= dy <= -2:
                return (255, 120, 40, 255)
        elif motif in ("arrow", "firework"):
            if abs(dx + dy) <= 1 and -7 <= dx <= 7:
                return (ar, ag, ab, 255)
            if dx >= 3 and dy <= -3 and abs(dx) + abs(dy) <= 10:
                return (255, 240, 120, 255)
        elif motif in ("door", "vault"):
            if abs(dx) <= 6 and abs(dy) <= 6:
                if abs(dx) <= 1:
                    return (220, 255, 220, 255)
                return (ar, ag, ab, 255)
        elif motif == "stairs":
            if -6 <= dx <= 6 and -6 <= dy <= 6 and dy >= -dx - 2:
                return (ar, ag, ab, 255)
        elif motif == "sorter":
            if -7 <= dx <= 7 and -5 <= dy <= -2:
                return (200, 225, 255, 255)
            if dx in (-5, -1, 3) and -1 <= dy <= 6:
                return (ar, ag, ab, 255)
        elif motif in ("farm", "flyer"):
            if abs(dx) <= 5 and abs(dy) <= 5:
                return (ar, ag, ab, 255)
            if abs(dx) <= 2 and abs(dy) <= 2:
                return (255, 255, 255, 255)
        elif motif in ("clock", "logic", "lock"):
            dist2 = dx * dx + dy * dy
            if 16 <= dist2 <= 49:
                return (ar, ag, ab, 255)
            if (dx == 0 and -4 <= dy <= 0) or (dy == 0 and 0 <= dx <= 4):
                return (255, 240, 180, 255)

        return bg

    return fn


def main():
    for tid, motif, color in TEMPLATES:
        make_png(os.path.join(ASSETS, "textures", "item", f"{tid}.png"), 32, 32, blueprint_icon(motif, color))
        write_json(os.path.join("models", "item", f"{tid}.json"), {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": f"minecraft:item/{tid}"
            }
        })
    print(f"Generated {len(TEMPLATES)} redstone template icons and models.")


if __name__ == "__main__":
    main()
