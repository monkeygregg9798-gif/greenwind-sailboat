"""Builds the Bedrock add-on from the Java mod's models and textures.

    python3 build.py   ->   dist/greenwind-sailboat.mcaddon
"""
import glob
import json
import os
import re
import shutil
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA = os.path.join(HERE, "..", "src", "main", "resources", "assets", "greenwind_sailboat")
OUT = os.path.join(HERE, "build")
BP = os.path.join(OUT, "greenwind_bp")
RP = os.path.join(OUT, "greenwind_rp")
VERSION = [1, 0, 0]
ENGINE = [1, 26, 0]
SCRIPT_API = "2.5.0"

UUID_BP = "7c1f4f52-6f0e-4a57-9a53-3a8c1a3e6b11"
UUID_RP = "b0a8d3b4-2a5c-4c2e-8f0a-91d2f6c7e522"
UUID_DATA = "2d9b7e90-4c1a-4f6f-b3a7-5e8f0c4d7a33"
UUID_SCRIPT = "e4f6a1c8-9b2d-4d3a-a1c5-0f7e2b8d9c44"
UUID_RES = "91c3e7a2-5d8b-4b1f-9e64-6a2f3c0d1b55"


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", newline="\n") as f:
        f.write(data if isinstance(data, str) else json.dumps(data, indent=2) + "\n")


def tidy(values):
    return [round(v, 4) + 0.0 for v in values]


# ---------- model ----------
# The Java boat is split into block-sized pieces laid out along +X (bow) with the middle at x=40, z=40 px.
# Bedrock files mirror X, and models face -Z, so a parent bone turns everything a quarter turn.
def cubes():
    groups = {"hull": [], "sail": [], "rudder": []}
    offsets = {"atlas": 0, "deck": 64}  # the two textures sit side by side, 64 units each
    for path in sorted(glob.glob(os.path.join(JAVA, "models", "block", "*.json"))):
        group, gx, gy = re.match(r"([a-z]+)_(\d+)_(\d+)\.json", os.path.basename(path)).groups()
        shift = (int(gx) * 16 - 40, int(gy) * 16, 32 - 40)
        for element in json.load(open(path))["elements"]:
            low = [element["from"][i] + shift[i] for i in range(3)]
            high = [element["to"][i] + shift[i] for i in range(3)]
            cube = {
                "origin": tidy([-high[0], low[1], low[2]]),
                "size": tidy([high[i] - low[i] for i in range(3)]),
                "uv": {},
            }
            rotation = element.get("rotation")
            if rotation:
                assert rotation["axis"] == "z" and not rotation.get("rescale")
                pivot = [rotation["origin"][i] + shift[i] for i in range(3)]
                cube["pivot"] = tidy([-pivot[0], pivot[1], pivot[2]])
                cube["rotation"] = [0, 0, rotation["angle"]]
            for name, face in element["faces"].items():
                assert "rotation" not in face
                u1, v1, u2, v2 = (value * 4 for value in face["uv"])  # 0..16 -> 0..64
                u1, u2 = u1 + offsets[face["texture"][1:]], u2 + offsets[face["texture"][1:]]
                if name in ("up", "down"):
                    u1, v1, u2, v2 = u2, v2, u1, v1
                cube["uv"][name] = {"uv": tidy([u1, v1]), "uv_size": tidy([u2 - u1, v2 - v1])}
            groups[group].append(cube)
    return groups


def geometry():
    g = cubes()
    return {
        "format_version": "1.21.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.greenwind.sailboat",
                "texture_width": 128, "texture_height": 64,
                "visible_bounds_width": 8, "visible_bounds_height": 8, "visible_bounds_offset": [0, 3, 0],
            },
            "bones": [
                {"name": "body", "pivot": [0, 0, 0]},
                {"name": "heading", "parent": "body", "pivot": [0, 0, 0], "rotation": [0, -90, 0]},
                {"name": "hull", "parent": "heading", "pivot": [0, 0, 0], "cubes": g["hull"]},
                {"name": "sail", "parent": "heading", "pivot": [-1.1, 0, 0], "cubes": g["sail"]},
                {"name": "rudder", "parent": "heading", "pivot": [29, 0, 0], "cubes": g["rudder"]},
            ],
        }],
    }


def animation():
    t = "q.life_time"
    steer, speed, surge, wind = (f"q.property('greenwind:{n}')" for n in ("steer", "speed", "surge", "wind_side"))
    pitch = f"-(math.sin({t} * 86) * 1.4 + {speed} * 2.5 + {surge} * 3)"
    roll = f"-(math.sin({t} * 71) * 1.6 + {steer} * {speed} * 7)"
    sail = (f"-(-{wind} * 25 + {steer} * 8 + math.sin({t} * 146) * (2.5 - {speed} * 1.5)"
            f" + math.sin({t} * 773) * {speed} * 0.7)")
    bob = f"math.sin({t} * 112) * 0.56 + math.sin({t} * 516) * {speed} * 0.4"
    return {"format_version": "1.8.0", "animations": {"animation.greenwind.sailboat": {"loop": True, "bones": {
        "body": {"rotation": [pitch, 0, roll], "position": [0, bob, 0]},
        "sail": {"rotation": [0, sail, 0]},
        "rudder": {"rotation": [0, f"-({steer} * 28)", 0]},
    }}}}


def textures():
    block = os.path.join(JAVA, "textures", "block")
    sheet = Image.new("RGBA", (1024, 512))  # 2 MB in memory, within Bedrock's budget
    for x, name in ((0, "atlas"), (512, "deck")):
        image = Image.open(os.path.join(block, f"greenwind_sailboat_{name}.png")).convert("RGBA")
        sheet.paste(image.resize((512, 512), Image.NEAREST), (x, 0))
    os.makedirs(os.path.join(RP, "textures", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RP, "textures", "items"), exist_ok=True)
    sheet.save(os.path.join(RP, "textures", "entity", "greenwind_sailboat.png"), optimize=True)
    icon = Image.open(os.path.join(JAVA, "textures", "item", "greenwind_sailboat.png")).convert("RGBA")
    icon.save(os.path.join(RP, "textures", "items", "greenwind_sailboat.png"))
    for pack in (BP, RP):
        icon.resize((256, 256), Image.NEAREST).save(os.path.join(pack, "pack_icon.png"))


def manifest(name, header_uuid, modules, dependencies):
    return {
        "format_version": 2,
        "header": {"name": name, "description": "Four-seat sailboat with wind", "uuid": header_uuid,
                   "version": VERSION, "min_engine_version": ENGINE},
        "modules": modules,
        "dependencies": dependencies,
    }


def behaviour_pack():
    write(f"{BP}/manifest.json", manifest("Greenwind Sailboat", UUID_BP, [
        {"type": "data", "uuid": UUID_DATA, "version": VERSION},
        {"type": "script", "language": "javascript", "entry": "scripts/main.js", "uuid": UUID_SCRIPT, "version": VERSION},
    ], [{"uuid": UUID_RP, "version": VERSION}, {"module_name": "@minecraft/server", "version": SCRIPT_API}]))
    shutil.copy(os.path.join(HERE, "src", "main.js"), os.makedirs(f"{BP}/scripts", exist_ok=True) or f"{BP}/scripts/main.js")

    # Written out so the floats stay floats ("-1.0"), which entity properties require.
    number = {"type": "float", "range": [-1.0, 1.0], "default": 0.0, "client_sync": True}
    seats = [{"position": [x, 0.4, z]} for x, z in ((0.28, -0.97), (-0.28, -0.97), (0.28, 1.03), (-0.28, 1.03))]
    write(f"{BP}/entities/greenwind_sailboat.json", {
        "format_version": "1.21.0",
        "minecraft:entity": {
            "description": {
                "identifier": "greenwind:sailboat", "is_spawnable": False, "is_summonable": True,
                "properties": {f"greenwind:{n}": number for n in ("steer", "speed", "surge", "wind_side")},
            },
            "components": {
                "minecraft:type_family": {"family": ["greenwind_sailboat", "inanimate"]},
                "minecraft:collision_box": {"width": 1.6, "height": 0.7},
                # The script does the floating, falling and sailing.
                "minecraft:physics": {"has_gravity": False, "has_collision": True},
                "minecraft:pushable": {"is_pushable": False, "is_pushable_by_piston": True},
                "minecraft:health": {"value": 4, "max": 4},
                "minecraft:knockback_resistance": {"value": 1.0},
                "minecraft:breathable": {"breathes_water": True, "breathes_air": True},
                "minecraft:damage_sensor": {"triggers": [
                    {"cause": "fall", "deals_damage": "no"}, {"cause": "drowning", "deals_damage": "no"}]},
                "minecraft:persistent": {},
                "minecraft:nameable": {},
                "minecraft:loot": {"table": "loot_tables/entities/greenwind_sailboat.json"},
                "minecraft:rideable": {
                    "seat_count": 4, "controlling_seat": 0, "family_types": ["player"],
                    "interact_text": "action.interact.ride.boat", "pull_in_entities": False, "seats": seats,
                },
            },
        },
    })
    write(f"{BP}/loot_tables/entities/greenwind_sailboat.json", {"pools": [{"rolls": 1, "entries": [
        {"type": "item", "name": "greenwind:sailboat", "weight": 1}]}]})
    write(f"{BP}/items/greenwind_sailboat.json", {
        "format_version": "1.26.0",
        "minecraft:item": {
            "description": {"identifier": "greenwind:sailboat", "menu_category": {"category": "items"}},
            "components": {
                "minecraft:icon": "greenwind_sailboat",
                "minecraft:display_name": {"value": "item.greenwind:sailboat.name"},
                "minecraft:max_stack_size": 1,
                "greenwind:place_on_water": {},
            },
        },
    })
    write(f"{BP}/recipes/greenwind_sailboat.json", {
        "format_version": "1.21.0",
        "minecraft:recipe_shaped": {
            "description": {"identifier": "greenwind:sailboat"},
            "tags": ["crafting_table"],
            "pattern": ["ABA", "AAA", " C "],
            "key": {"A": {"tag": "minecraft:planks"}, "B": {"item": "minecraft:white_wool"},
                    "C": {"item": "minecraft:oak_boat"}},
            "unlock": [{"item": "minecraft:oak_boat"}],
            "result": {"item": "greenwind:sailboat"},
        },
    })


def resource_pack():
    write(f"{RP}/manifest.json", manifest("Greenwind Sailboat Resources", UUID_RP, [
        {"type": "resources", "uuid": UUID_RES, "version": VERSION}], [{"uuid": UUID_BP, "version": VERSION}]))
    textures()
    write(f"{RP}/models/entity/greenwind_sailboat.geo.json", geometry())
    write(f"{RP}/animations/greenwind_sailboat.animation.json", animation())
    write(f"{RP}/entity/greenwind_sailboat.entity.json", {
        "format_version": "1.10.0",
        "minecraft:client_entity": {"description": {
            "identifier": "greenwind:sailboat",
            "materials": {"default": "entity_alphatest"},
            "textures": {"default": "textures/entity/greenwind_sailboat"},
            "geometry": {"default": "geometry.greenwind.sailboat"},
            "animations": {"sail": "animation.greenwind.sailboat"},
            "scripts": {"animate": ["sail"]},
            "render_controllers": ["controller.render.greenwind_sailboat"],
        }},
    })
    write(f"{RP}/render_controllers/greenwind_sailboat.render_controllers.json", {
        "format_version": "1.10.0",
        "render_controllers": {"controller.render.greenwind_sailboat": {
            "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"]}},
    })
    write(f"{RP}/textures/item_texture.json", {
        "resource_pack_name": "greenwind", "texture_name": "atlas.items",
        "texture_data": {"greenwind_sailboat": {"textures": ["textures/items/greenwind_sailboat"]}},
    })
    os.makedirs(f"{RP}/sounds/greenwind", exist_ok=True)
    shutil.copy(os.path.join(JAVA, "sounds", "light_wind_ocean.ogg"), f"{RP}/sounds/greenwind/")
    write(f"{RP}/sounds/sound_definitions.json", {
        "format_version": "1.20.20",
        "sound_definitions": {"greenwind.light_wind_ocean": {
            "category": "ambient", "sounds": [{"name": "sounds/greenwind/light_wind_ocean", "stream": True}]}},
    })
    write(f"{RP}/texts/en_US.lang", "item.greenwind:sailboat.name=Greenwind Sailboat\n"
                                    "entity.greenwind:sailboat.name=Greenwind Sailboat\n")
    write(f"{RP}/texts/languages.json", ["en_US"])


def package():
    dist = os.path.join(HERE, "dist")
    os.makedirs(dist, exist_ok=True)
    target = os.path.join(dist, "greenwind-sailboat.mcaddon")
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        for pack in (BP, RP):
            for root, _, files in sorted(os.walk(pack)):
                for name in sorted(files):
                    path = os.path.join(root, name)
                    z.write(path, os.path.relpath(path, OUT))
    return target


shutil.rmtree(OUT, ignore_errors=True)
behaviour_pack()
resource_pack()
print(package())
