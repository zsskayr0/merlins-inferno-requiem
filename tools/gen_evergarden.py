"""Writes the Evergarden's data: dimension type, dimension, noise settings, its own biomes and their trees.

The noise settings are vanilla's Overworld with the terrain swapped for the Evergarden core (the
merlins_inferno:evergarden density function); the biomes are vanilla Plains, Forest and River with their own colours
and spawns, so every shared feature keeps the order vanilla uses (no feature order cycles with the vanilla oceans and
beaches the dimension also uses). It then checks the whole biome set for duplicate features and order cycles.

Run from the repo root, pointing at an unpacked vanilla data folder (the one that holds data/minecraft):
    python tools/gen_evergarden.py PATH_TO_UNPACKED_VANILLA
"""
import copy, json, os, sys

VANILLA = os.path.join(sys.argv[1], "data", "minecraft")
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "merlins_inferno")
MOD = "merlins_inferno"

# Vanilla biomes the core hands out besides the mod's own (EvergardenBiome).
VANILLA_BIOMES = ["ocean", "deep_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean", "cold_ocean", "deep_cold_ocean",
                  "frozen_ocean", "deep_frozen_ocean", "beach", "snowy_beach", "stony_shore"]


def load(*path):
    with open(os.path.join(VANILLA, *path), encoding="utf-8") as f:
        return json.load(f)


def write(obj, *path):
    target = os.path.join(OUT, *path)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    with open(target, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def find(node, pred):
    """First dict in the tree that satisfies pred."""
    if isinstance(node, dict):
        if pred(node):
            return node
        for v in node.values():
            r = find(v, pred)
            if r is not None:
                return r
    elif isinstance(node, list):
        for v in node:
            r = find(v, pred)
            if r is not None:
                return r
    return None


def replace_ref(node, ref, value):
    if isinstance(node, dict):
        return {k: replace_ref(v, ref, value) for k, v in node.items()}
    if isinstance(node, list):
        return [replace_ref(v, ref, value) for v in node]
    return copy.deepcopy(value) if node == ref else node


# ------------------------------------------------------------------------------------------------- noise settings
DEPTH = {"type": f"{MOD}:evergarden", "mode": "depth"}
SEAL = {"type": f"{MOD}:evergarden", "mode": "seal"}
# vanilla's sloped_cheese gains about 0.156 per block under the surface (4 x depth slope x factor 5)
SLOPED = {"type": "minecraft:mul", "argument1": 0.156, "argument2": DEPTH}


def noise_settings():
    s = load("worldgen", "noise_settings", "overworld.json")
    router = s["noise_router"]
    caves = find(router["final_density"], lambda d: d.get("type") == "minecraft:range_choice" and d.get("input") == "minecraft:overworld/sloped_cheese")
    caves = copy.deepcopy(caves)
    # near the surface only cave entrances decide; the surface itself is the exact, per-block term below
    caves["when_in_range"] = {"type": "minecraft:mul", "argument1": 5.0, "argument2": "minecraft:overworld/caves/entrances"}
    caves = replace_ref(caves, "minecraft:overworld/sloped_cheese", SLOPED)
    underground = {
        "type": "minecraft:add", "argument1": 0.1171875,
        "argument2": {
            "type": "minecraft:mul",
            "argument1": {"type": "minecraft:y_clamped_gradient", "from_y": -64, "to_y": -40, "from_value": 0.0, "to_value": 1.0},
            "argument2": {"type": "minecraft:add", "argument1": -0.1171875,
                          "argument2": {"type": "minecraft:max", "argument1": caves, "argument2": SEAL}},
        },
    }
    router["final_density"] = {
        "type": "minecraft:min",
        "argument1": DEPTH,
        "argument2": {
            "type": "minecraft:min",
            "argument1": {"type": "minecraft:squeeze", "argument": {
                "type": "minecraft:mul", "argument1": 0.64,
                "argument2": {"type": "minecraft:interpolated", "argument": {"type": "minecraft:blend_density", "argument": underground}}}},
            "argument2": "minecraft:overworld/caves/noodle",
        },
    }
    router["initial_density_without_jaggedness"] = {
        "type": "minecraft:add", "argument1": -0.703125,
        "argument2": {"type": "minecraft:clamp", "input": SLOPED, "min": -64.0, "max": 64.0},
    }
    for unused in ("continents", "erosion", "depth", "ridges"):
        router[unused] = 0.0  # the biome source reads the core, not a climate
    s["spawn_target"] = []
    # the mod's land biomes climb far above where vanilla would switch biome: bare rock on the heights and the steep
    # faces, snow on the peaks. Anything this does not decide falls through to vanilla's rules.
    floor = {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": True, "secondary_depth_range": 0}

    def above(y, multiplier):
        return {"type": "minecraft:y_above", "anchor": {"absolute": y}, "surface_depth_multiplier": multiplier, "add_stone_depth": False}

    def block(name):
        return {"type": "minecraft:block", "result_state": {"Name": name}}

    def when(condition, rule):
        return {"type": "minecraft:condition", "if_true": condition, "then_run": rule}

    top = {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": False, "secondary_depth_range": 0}
    dry = {"type": "minecraft:water", "offset": 0, "surface_depth_multiplier": 0, "add_stone_depth": False}
    BIG = 1.7976931348623157e+308

    def noise(name, lo, hi=BIG):
        return {"type": "minecraft:noise_threshold", "noise": f"minecraft:{name}", "min_threshold": lo, "max_threshold": hi}

    def biome(*names):
        return {"type": "minecraft:biome", "biome_is": [f"{MOD}:{n}" for n in names]}

    def seq(*rules):
        return {"type": "minecraft:sequence", "sequence": list(rules)}

    heights = when({"type": "minecraft:above_preliminary_surface"}, seq(
        # Vestra: ordinary sand only; mineral deposits replace small patches later.
        when(biome("vestra"), when(floor, block("minecraft:sand"))),
        # Gloommire: its mud patches have soft Mire Soil at their hearts and, here and there, small pockets of
        # Quicksilt two blocks deep (in thin bands, like the powder snow of the slopes)
        when(biome("gloommire"), when(noise("surface_swamp", 0.05), seq(
            when({**top, "offset": 1}, when(noise("powder_snow", 0.5, 0.62), block(f"{MOD}:quicksilt"))),
            when(top, seq(when(noise("surface_swamp", 0.18), block(f"{MOD}:mire_soil")), block("minecraft:mud")))))),
        when(biome("amberwood"), when(top, when(dry, seq(
            when(noise("surface", 0.3), block("minecraft:podzol")),
            when(noise("surface", -BIG, -0.45), block("minecraft:coarse_dirt")))))),
        when(biome("runic_highlands"), when(floor, when(above(104, 0), seq(
            when(noise("calcite", 0.2), block("minecraft:stone")),
            when(noise("gravel", 0.25), block("minecraft:gravel")))))),
        # the land biomes climb far above where vanilla would switch biome: rock on the heights and steep faces, snow on the peaks
        # Blackbriar: a dark, littered floor. Drownveil: thin soil over stone, heath and bare ground
        when(biome("blackbriar_forest"), when(top, when(dry, seq(
            when(noise("surface", 0.15), block("minecraft:podzol")),
            when(noise("patch", 0.2), block("minecraft:moss_block")),
            when(noise("surface", -BIG, -0.5), block("minecraft:rooted_dirt")))))),
        when(biome("drownveil"), when(top, when(dry, seq(
            when(noise("calcite", 0.3), block("minecraft:stone")),
            when(noise("surface", 0.35), block("minecraft:coarse_dirt")),
            when(noise("gravel", 0.3), block("minecraft:gravel")))))),
        when(biome("everspring", "sporebloom", "amberwood", "runic_highlands", "frostpine_woods", "blackbriar_forest", "drownveil"),
             when(floor, seq(
                 when(above(224, 2), block("minecraft:snow_block")),
                 when(above(172, 3), block("minecraft:stone")),
                 when(above(120, 0), when({"type": "minecraft:steep"}, block("minecraft:stone")))))),
    ))
    rules = s["surface_rule"]["sequence"]
    rules.insert(1, heights)
    write(s, "worldgen", "noise_settings", "evergarden.json")


# ------------------------------------------------------------------------------------------------------- dimension
def dimension():
    t = load("dimension_type", "overworld.json")
    write(t, "dimension_type", "evergarden.json")
    write({"type": f"{MOD}:evergarden",
           "generator": {"type": f"{MOD}:evergarden", "settings": f"{MOD}:evergarden", "biome_source": {"type": f"{MOD}:evergarden"}}},
          "dimension", "evergarden.json")


# ---------------------------------------------------------------------------------------------------------- biomes
def spawn(kind, weight, lo, hi):
    return {"type": f"minecraft:{kind}", "weight": weight, "minCount": lo, "maxCount": hi}


# The Enhanced profile: a built-in datapack (on by default, can be switched off per world) that files the Evergarden's
# biomes under the vanilla and common biome tags, which is how other mods find places to add their ores, plants,
# mobs and structures. Without it the dimension is Native: only what this mod and vanilla put there.
ENHANCED = os.path.join(OUT, "..", "..", "packs", "evergarden_enhanced")


def merge_tag(namespace, name, values):
    target = os.path.join(ENHANCED, "data", namespace, "tags", "worldgen", "biome", *name.split("/")) + ".json"
    tag = {"replace": False, "values": []}
    if os.path.exists(target):
        with open(target, encoding="utf-8") as f:
            tag = json.load(f)
    for v in values:
        if v not in tag["values"]:
            tag["values"].append(v)
    os.makedirs(os.path.dirname(target), exist_ok=True)
    with open(target, "w", encoding="utf-8", newline="\n") as f:
        json.dump(tag, f, indent=2)
        f.write("\n")


# Tree shapes: the same logs in a normal, a tall and an elder form. Elder trees are the mod's own configurations;
# the monumental ones are structures, not features.
SAPLING = {"sprucepack": "spruce", "oak": "oak", "birch": "birch", "spruce": "spruce", "pine": "spruce", "dark_oak": "dark_oak", "ashwood": None, "briarwood": None, "swamp": None}
TREES = {
    "sprucepack": f"{MOD}:evergarden/frostpine_trees",
    "oak": "minecraft:oak_bees_0002", "oak_tall": "minecraft:fancy_oak_bees_0002", "oak_elder": f"{MOD}:evergarden/elder_oak",
    "birch": "minecraft:birch_bees_0002", "birch_tall": "minecraft:super_birch_bees_0002",
    "spruce": "minecraft:spruce", "pine": "minecraft:pine", "spruce_tall": "minecraft:mega_spruce", "pine_tall": "minecraft:mega_pine",
    "spruce_elder": f"{MOD}:evergarden/elder_spruce",
    "dark_oak": "minecraft:dark_oak", "dark_oak_elder": f"{MOD}:evergarden/elder_dark_oak",
    "ashwood": f"{MOD}:ashwood_tree",
    "briarwood": f"{MOD}:evergarden/briarwood_tree",
    "swamp": f"{MOD}:evergarden/gloommire_trees",
}


def gloommire_trees():
    """The Gloommire's mangroves, pasted from their templates (four turns each)."""
    folder = os.path.join(OUT, "structure", "gloommire_tree")
    names = sorted(f[:-4] for f in os.listdir(folder) if f.endswith(".nbt"))
    # the great willow is far wider than a feature may write: it is a structure of its own (gloommire_willow)
    picks = [f"{MOD}:gloommire_tree/{n}" for n in names if not n.startswith("willow")]
    # crowns may mesh (negative clearance keeps only the trunks apart), and "weave" leaves standing wood, leaves and
    # vines alone, so a tree pasted next to another grows into it instead of cutting through it
    write({"type": f"{MOD}:structure_paste", "config": {"structures": picks, "clearance": -2, "weave": True}},
          "worldgen", "configured_feature", "evergarden", "gloommire_trees.json")


def briarwood_tree():
    """Briarwood grows in Ashwood's shapes (the same templates, with Briarwood log and leaves) and crowds together."""
    generated = os.path.join(OUT, "..", "..", "..", "..", "generated", "resources", "data", MOD, "worldgen", "configured_feature", "ashwood_tree.json")
    with open(generated, encoding="utf-8") as f:
        tree = json.load(f)
    tree["config"]["block_swaps"] = {k: v.replace("ashwood", "briarwood") for k, v in tree["config"]["block_swaps"].items()}
    tree["config"]["clearance"] = -2
    write(tree, "worldgen", "configured_feature", "evergarden", "briarwood_tree.json")


def elder_trees():
    oak = load("worldgen", "configured_feature", "fancy_oak.json")
    oak["config"]["trunk_placer"].update({"base_height": 10, "height_rand_a": 9, "height_rand_b": 0})
    oak["config"]["foliage_placer"]["radius"] = 3
    write(oak, "worldgen", "configured_feature", "evergarden", "elder_oak.json")
    dark = load("worldgen", "configured_feature", "dark_oak.json")
    dark["config"]["trunk_placer"].update({"base_height": 10, "height_rand_a": 3, "height_rand_b": 3})
    write(dark, "worldgen", "configured_feature", "evergarden", "elder_dark_oak.json")
    spruce = load("worldgen", "configured_feature", "mega_spruce.json")
    spruce["config"]["trunk_placer"].update({"base_height": 22, "height_rand_a": 4, "height_rand_b": 9})
    write(spruce, "worldgen", "configured_feature", "evergarden", "elder_spruce.json")


def tree(biome, kind, per_chunk):
    """Writes the placed feature of one tree shape in one biome, per_chunk on average; returns its id."""
    if per_chunk >= 1:
        lo = int(per_chunk)
        extra = per_chunk - lo
        count = lo if extra < 0.05 else {"type": "minecraft:weighted_list", "distribution": [
            {"data": lo, "weight": max(1, round((1 - extra) * 10))}, {"data": lo + 1, "weight": max(1, round(extra * 10))}]}
        placement = [{"type": "minecraft:count", "count": count}]
    else:
        placement = [{"type": "minecraft:rarity_filter", "chance": max(2, round(1 / per_chunk))}]
    placement += [{"type": "minecraft:in_square"}, {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 3 if kind == "swamp" else 0},
                  {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING" if kind == "swamp" else "OCEAN_FLOOR"}]
    if kind == "swamp":
        # nothing grows under a crown already standing (the great willow above all): the highest solid block here must
        # not be leaves or wood
        placement.append({"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:not", "predicate": {
            "type": "minecraft:any_of", "predicates": [
                {"type": "minecraft:matching_block_tag", "offset": [0, -1, 0], "tag": "minecraft:leaves"},
                {"type": "minecraft:matching_block_tag", "offset": [0, -1, 0], "tag": "minecraft:logs"}]}}})
    sapling = SAPLING[kind.replace("_tall", "").replace("_elder", "")]
    if sapling:
        placement.append({"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:would_survive", "state": {"Name": f"minecraft:{sapling}_sapling", "Properties": {"stage": "0"}}}})
    placement.append({"type": "minecraft:biome"})
    write({"feature": TREES[kind], "placement": placement}, "worldgen", "placed_feature", "evergarden", f"{biome}_{kind}.json")
    return f"{MOD}:evergarden/{biome}_{kind}"


def ore(name, state, target, size, count, lo, hi):
    """A blob feature of the Webbed Nest between two heights; returns its placed feature id."""
    write({"type": "minecraft:ore", "config": {"discard_chance_on_air_exposure": 0.0, "size": size, "targets": [
        {"state": {"Name": state}, "target": {"predicate_type": "minecraft:tag_match", "tag": target}}]}},
          "worldgen", "configured_feature", "evergarden", name + ".json")
    write({"feature": f"{MOD}:evergarden/{name}", "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}},
        {"type": "minecraft:biome"}]}, "worldgen", "placed_feature", "evergarden", name + ".json")
    return f"{MOD}:evergarden/{name}"


def webbed_nest():
    """The Webbed Nest: a cave biome under some stretches of land. Ordinary caves and ores, taken over by webs.

    Its zones are depths, not biomes: scattered webs in the upper galleries (Outer Webs), thick silk lower down
    (Silk Tunnels), and bone-strewn floors at the bottom (Brood Chambers)."""
    b = load("worldgen", "biome", "plains.json")
    b["features"][3] = []
    b["carvers"]["air"] = [c for c in b["carvers"]["air"] if c != "minecraft:canyon"]
    b["features"][9] = ["minecraft:glow_lichen"]
    b["features"][7] = [
        ore("nest_outer_webs", "minecraft:cobweb", "minecraft:air", 5, 9, 4, 30),
        ore("nest_silk", "minecraft:cobweb", "minecraft:air", 12, 16, -46, 4),
        ore("nest_bones", "minecraft:bone_block", "minecraft:base_stone_overworld", 5, 5, -46, -8),
    ]
    b["spawners"]["creature"] = []
    b["spawners"]["monster"] = [spawn("spider", 100, 3, 4), spawn("cave_spider", 80, 2, 4)]
    b["effects"].update({"fog_color": 0x9A9A8E, "sky_color": 0x7FA1C8})
    write(b, "worldgen", "biome", "webbed_nest.json")
    return b


UNDEAD = {"minecraft:" + n for n in ("zombie", "zombie_villager", "skeleton", "drowned", "husk", "stray", "bogged", "phantom",
                                    "wither_skeleton", "zombified_piglin", "zoglin")}


def make(name, base, trees, replace=None, effects=None, creature=(), temperature=None, drop_creature=(), extra=None, monsters=None):
    """One biome from a vanilla one: its trees swapped for the Evergarden's (at the same place in the order)."""
    b = load("worldgen", "biome", base + ".json")
    step = b["features"][9]
    own = [tree(name, kind, n) for kind, n in trees.items()]
    if replace in step:
        at = step.index(replace)
        step[at:at + 1] = own
    else:
        step[1:1] = own
    for index, feature, after in extra or ():
        feats = b["features"][index]
        feats.insert(feats.index(after) + 1 if after else 0, feature)
    b["effects"].update(effects or {})
    # no undead in the Evergarden: none in the spawn lists, and no dungeon rooms, whose spawners are zombies and skeletons
    b["spawners"]["monster"] = [m for m in b["spawners"]["monster"] if m["type"] not in UNDEAD]
    b["features"][3] = [f for f in b["features"][3] if not f.startswith("minecraft:monster_room")]
    # no ravines in the Evergarden (the generator skips canyon carvers anyway; this keeps the data honest)
    b["carvers"]["air"] = [c for c in b["carvers"]["air"] if c != "minecraft:canyon"]
    b["spawners"]["creature"] = [c for c in b["spawners"]["creature"] if c["type"] not in drop_creature] + list(creature)
    if monsters is not None:
        b["spawners"]["monster"] = list(monsters)
    if temperature is not None:
        b["temperature"] = temperature
    write(b, "worldgen", "biome", name + ".json")
    return b


def emerald_grove():
    """The grove's trees and ruins, from the templates tools/evergarden/grove_templates.py writes."""
    root = os.path.join(OUT, "structure", "emerald_grove")

    def ids(folder):
        path = os.path.join(root, folder)
        if not os.path.isdir(path):
            return []
        return sorted(f"{MOD}:emerald_grove/{folder}/{n[:-4]}" for n in os.listdir(path) if n.endswith(".nbt"))

    write({"type": f"{MOD}:emerald_grove", "biomes": f"{MOD}:emerald_grove", "spawn_overrides": {}, "step": "surface_structures",
           "terrain_adaptation": "none", "heart": ids("heart"), "great": ids("great"), "trees": ids("tree"), "ruins": ids("ruins"),
           "great_chance": 0.22, "ruin_chance": 0.09}, "worldgen", "structure", "emerald_grove.json")
    # one start every 2 chunks, exactly on that lattice (spacing - separation = 1): EmeraldGroveStructure.CELL
    write({"placement": {"type": "minecraft:random_spread", "salt": 1164339282, "spacing": 2, "separation": 1},
           "structures": [{"structure": f"{MOD}:emerald_grove", "weight": 1}]}, "worldgen", "structure_set", "emerald_grove.json")


def structures():
    """The monumental trees: one structure per family, all in one set so no two ever stand close."""
    where = {"oak": [], "dark_oak": ["blackbriar_forest"],
             "ashwood": [], "birch": [], "spruce": ["frostpine_woods"]}
    weight = {"oak": 5, "dark_oak": 4, "ashwood": 2, "birch": 2, "spruce": 5}
    for kind, at in where.items():
        write({"type": f"{MOD}:giant_tree", "kind": kind, "biomes": [f"{MOD}:{b}" for b in at], "spawn_overrides": {},
               "step": "surface_structures", "terrain_adaptation": "none"}, "worldgen", "structure", f"evergarden_giant_{kind}.json")
    write({"placement": {"type": "minecraft:random_spread", "salt": 771203451, "spacing": 20, "separation": 9},
           "structures": [{"structure": f"{MOD}:evergarden_giant_{k}", "weight": w} for k, w in weight.items()]},
          "worldgen", "structure_set", "evergarden_giant_trees.json")


def tags(own):
    def ids(*names):
        return [f"{MOD}:{n}" for n in names]

    def own_tag(name, values):
        write({"replace": False, "values": values}, "tags", "worldgen", "biome", name + ".json")

    land = ["everspring", "sporebloom", "amberwood", "runic_highlands", "frostpine_woods", "gloommire", "vestra",
            "blackbriar_forest", "drownveil", "emerald_grove"]
    # the mod's own groups: what its own biome modifiers and structures, and pack makers, should target
    own_tag("evergarden_biomes", ids(*own))
    own_tag("evergarden_overworld_like", ids(*land, "evergarden_river"))
    own_tag("evergarden_forest", ids("amberwood", "frostpine_woods", "blackbriar_forest", "emerald_grove"))
    own_tag("evergarden_cold", ids("frostpine_woods", "runic_highlands", "vestra"))
    own_tag("evergarden_wet", ids("gloommire", "evergarden_river"))
    own_tag("evergarden_coast", ids("vestra"))
    own_tag("evergarden_cave", ids("webbed_nest"))
    # surface biomes where monsters spawn under the open sky, by day too
    own_tag("evergarden_hostile_surface", ids("blackbriar_forest", "drownveil", "gloommire"))
    # where death has stopped working: the only biomes of the Evergarden where the undead rise (and the sun spares them)
    own_tag("undead_haunts", ids("gloommire"))

    os.makedirs(ENHANCED, exist_ok=True)
    with open(os.path.join(ENHANCED, "pack.mcmeta"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"pack": {"pack_format": 48, "description": "Evergarden: Enhanced profile (other mods' worldgen)"}}, f, indent=2)
        f.write("\n")
    everywhere = ids(*own)
    for namespace, name, values in [
        ("minecraft", "is_overworld", everywhere), ("c", "is_overworld", everywhere),
        ("minecraft", "is_forest", ids("amberwood", "blackbriar_forest", "emerald_grove")), ("minecraft", "is_taiga", ids("frostpine_woods")),
        ("minecraft", "is_hill", ids("runic_highlands")), ("minecraft", "is_beach", ids("vestra")),
        ("minecraft", "is_river", ids("evergarden_river")),
        ("c", "is_plains", ids("everspring")), ("c", "is_forest", ids("amberwood")),
        ("c", "is_swamp", ids("gloommire")), ("c", "is_snowy", ids("frostpine_woods")), ("c", "is_river", ids("evergarden_river")),
        ("c", "is_beach", ids("vestra")), ("c", "is_hill", ids("runic_highlands")),
        ("c", "is_temperate/overworld", ids("everspring", "sporebloom", "amberwood")),
        ("c", "is_cold/overworld", ids("frostpine_woods", "runic_highlands", "vestra")),
        ("c", "is_wet/overworld", ids("gloommire", "evergarden_river")),
        ("c", "is_coniferous_tree", ids("frostpine_woods")), ("c", "is_deciduous_tree", ids("amberwood")),
    ]:
        merge_tag(namespace, name, values)


def biomes():
    elder_trees()
    briarwood_tree()
    gloommire_trees()
    own = {}
    own["everspring"] = make("everspring", "plains", {},
                             replace="minecraft:trees_plains",
                             effects={"grass_color": 0x86B45A, "foliage_color": 0x6FA347, "sky_color": 0x7FB2E8, "fog_color": 0xC6DCEC},
                             creature=[spawn("rabbit", 6, 2, 3), spawn("bee", 2, 2, 3)],
                             extra=[(9, "merlins_inferno:evergarden/everspring_trees", "minecraft:flower_plains")])
    # The legacy biome JSON remains readable in saved chunk palettes.
    own["sporebloom"] = make("sporebloom", "forest", {}, replace="minecraft:trees_birch_and_oak",
                            effects={"grass_color": 0x91A65B, "foliage_color": 0x83974F,
                                     "sky_color": 0x7AA9DA, "fog_color": 0xB9CFD9},
                            creature=[spawn("fox", 6, 2, 4), spawn("rabbit", 4, 2, 3)])
    own["sporebloom"]["features"][9] = ["minecraft:glow_lichen", f"{MOD}:evergarden/sporebloom_hosts",
                                       "minecraft:patch_grass_forest", "minecraft:brown_mushroom_normal",
                                       "minecraft:red_mushroom_normal"]
    write(own["sporebloom"], "worldgen", "biome", "sporebloom.json")
    # Imported Amberwood templates use vanilla oak logs and their own orange oak-textured leaves.
    own["amberwood"] = make("amberwood", "forest", {},
                            replace="minecraft:trees_birch_and_oak",
                            effects={"grass_color": 0xA6A16B, "foliage_color": 0xD9912B, "sky_color": 0x86AEDD, "fog_color": 0xD9D2BE},
                            creature=[spawn("fox", 8, 2, 4), spawn("rabbit", 4, 2, 3)],
                            extra=[(9, "merlins_inferno:evergarden/amberwood_trees", "minecraft:forest_flowers"),
                                   (9, "merlins_inferno:evergarden/amberwood_understory", "merlins_inferno:evergarden/amberwood_trees")])
    # Custom understated mushrooms and pumpkins replace vanilla broad patches only in Amberwood.
    own["amberwood"]["features"][9] = [f for f in own["amberwood"]["features"][9]
                                        if f not in ("minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal", "minecraft:patch_pumpkin")]
    write(own["amberwood"], "worldgen", "biome", "amberwood.json")
    own["runic_highlands"] = make("runic_highlands", "windswept_hills", {"spruce": 0.15, "pine": 0.1, "oak": 0.05},
                                  replace="minecraft:trees_windswept_hills", temperature=0.3,
                                  effects={"grass_color": 0x8A9E63, "foliage_color": 0x70894F, "sky_color": 0x84A9D6, "fog_color": 0xC3CFD6},
                                  drop_creature=("minecraft:llama", "minecraft:pig"), creature=[spawn("goat", 8, 2, 4)])
    own["frostpine_woods"] = make("frostpine_woods", "snowy_taiga",
                                  {"sprucepack": 2.5},
                                  replace="minecraft:trees_taiga")
    own["frostpine_woods"]["features"][1] = []
    write(own["frostpine_woods"], "worldgen", "biome", "frostpine_woods.json")
    # the Gloommire's own trees: Luna's mangroves; the great willow is a structure (gloommire_willow); see
    # tools/evergarden/gloommire_trees.py for the templates
    own["gloommire"] = make("gloommire", "swamp", {"swamp": 2.5}, replace="minecraft:trees_swamp",
                            effects={"sky_color": 0x6E8E9E, "fog_color": 0x9AA89A, "water_color": 0x4C6559, "water_fog_color": 0x232317})
    # no lava lakes in the swamp: neither pools on the surface nor underground
    own["gloommire"]["features"][1] = []
    # the one biome of the Evergarden where the dead rise, by day as by night (EvergardenRules, GloommireUndead)
    monsters = [m for m in own["gloommire"]["spawners"]["monster"] if m["type"] != "minecraft:witch"]
    own["gloommire"]["spawners"]["monster"] = monsters + [
        spawn("zombie", 95, 2, 4), spawn("skeleton", 90, 2, 3), spawn("zombie_villager", 12, 1, 1), spawn("witch", 15, 1, 1)]
    write(own["gloommire"], "worldgen", "biome", "gloommire.json")
    # the wild country. Its monsters are stand-ins from vanilla until the bestiary exists: no undead, by design.
    predators = [spawn("spider", 100, 2, 4), spawn("cave_spider", 40, 2, 3), spawn("witch", 4, 1, 1)]
    own["blackbriar_forest"] = make("blackbriar_forest", "dark_forest",
                                    {"briarwood": 7, "dark_oak_elder": 0.3},
                                    replace="minecraft:dark_forest_vegetation",
                                    effects={"grass_color": 0x3E6B3A, "foliage_color": 0x2F5A30, "sky_color": 0x6E97C2, "fog_color": 0x8FA596},
                                    drop_creature=("minecraft:sheep", "minecraft:pig", "minecraft:chicken", "minecraft:cow"),
                                    creature=[spawn("rabbit", 3, 1, 2), spawn("fox", 2, 1, 2)], monsters=predators,
                                    extra=[(2, "minecraft:forest_rock", "minecraft:amethyst_geode"),
                                           (9, "minecraft:patch_large_fern", "minecraft:glow_lichen"),
                                           (9, "minecraft:patch_berry_common", "minecraft:patch_pumpkin")])
    own["drownveil"] = make("drownveil", "plains", {"oak": 0.03, "spruce": 0.04}, replace="minecraft:trees_plains", temperature=0.5,
                            effects={"grass_color": 0x7C8A55, "foliage_color": 0x6B7A4A, "sky_color": 0x8FA3B5, "fog_color": 0xB7BDB4},
                            drop_creature=("minecraft:pig", "minecraft:chicken", "minecraft:cow", "minecraft:horse", "minecraft:donkey"),
                            creature=[spawn("rabbit", 4, 2, 3)],
                            monsters=[spawn("spider", 80, 1, 3), spawn("creeper", 30, 1, 1), spawn("enderman", 6, 1, 1), spawn("witch", 4, 1, 1)],
                            extra=[(9, "minecraft:patch_dead_bush", "minecraft:patch_grass_plain")])
    own["webbed_nest"] = webbed_nest()
    # the Emerald Grove: open ground under Rowanwood giants (placed as a structure, see emerald_grove()), ferns,
    # flowers and mossy boulders; no trees of its own
    own["emerald_grove"] = make("emerald_grove", "forest", {}, replace="minecraft:trees_birch_and_oak", temperature=0.65,
                                effects={"grass_color": 0x4FA85C, "foliage_color": 0x3F9A52, "sky_color": 0x79B6E0,
                                         "fog_color": 0xC4E6D2, "water_color": 0x3D9E8A, "water_fog_color": 0x123B33},
                                creature=[spawn("fox", 4, 1, 2), spawn("rabbit", 6, 2, 3), spawn("bee", 3, 2, 3)],
                                drop_creature=("minecraft:wolf", "minecraft:pig"),
                                extra=[(2, "minecraft:forest_rock", "minecraft:amethyst_geode"),
                                       (9, "minecraft:patch_large_fern", "minecraft:glow_lichen")])
    emerald_grove()
    own["vestra"] = make("vestra", "stony_shore", {}, extra=[(6, "merlins_inferno:evergarden/monazite_deposit", "minecraft:disk_gravel")], effects={"sky_color": 0x7C97B8, "fog_color": 0xB4BEC8})
    # Prevent inherited shore decorations from replacing the sand with gravel,
    # clay, dirt or magma. Underground stone/ore generation stays vanilla.
    excluded = {"minecraft:disk_gravel", "minecraft:disk_clay", "minecraft:ore_gravel", "minecraft:ore_dirt",
                "minecraft:underwater_magma", "minecraft:lake_lava_surface", "minecraft:spring_lava"}
    own["vestra"]["features"] = [[f for f in step if f not in excluded] for step in own["vestra"]["features"]]
    own["vestra"]["features"][9].insert(0, "merlins_inferno:evergarden/vestra_palm")
    write(own["vestra"], "worldgen", "biome", "vestra.json")

    river = load("worldgen", "biome", "river.json")
    river["spawners"]["monster"] = [m for m in river["spawners"]["monster"] if m["type"] not in UNDEAD]
    river["features"][3] = []
    river["carvers"]["air"] = [c for c in river["carvers"]["air"] if c != "minecraft:canyon"]
    river["spawners"]["water_ambient"] = [spawn("salmon", 6, 1, 5), spawn("cod", 4, 2, 4)]
    write(river, "worldgen", "biome", "evergarden_river.json")
    own["evergarden_river"] = river

    structures()
    tags(own)
    return own


# --------------------------------------------------------------------------------------------------- feature order
def check(own):
    biomes = dict(own)
    for name in VANILLA_BIOMES:
        biomes["minecraft:" + name] = load("worldgen", "biome", name + ".json")
    problems = []
    steps = {}
    for name, biome in biomes.items():
        for i, feats in enumerate(biome["features"]):
            if len(set(feats)) != len(feats):
                problems.append(f"{name}: duplicate feature in step {i}")
            graph = steps.setdefault(i, {})
            for a, f in enumerate(feats):
                graph.setdefault(f, set()).update(feats[a + 1:])
    for i, graph in steps.items():
        state = {}

        def visit(f, trail):
            if state.get(f) == 2:
                return
            if state.get(f) == 1:
                problems.append(f"step {i}: order cycle through {' -> '.join(trail[trail.index(f):] + [f])}")
                return
            state[f] = 1
            for g in sorted(graph[f]):
                visit(g, trail + [f])
            state[f] = 2

        for f in sorted(graph):
            visit(f, [])
    for p in problems:
        print("PROBLEM:", p)
    print(f"feature order: {len(biomes)} biomes checked, {len(problems)} problem(s)")
    return not problems


if __name__ == "__main__":
    noise_settings()
    dimension()
    sys.exit(0 if check(biomes()) else 1)
