# Evergarden: worldgen compatibility

The Evergarden (`merlins_inferno:evergarden`) is a second overworld. This page is for pack makers who want other mods'
ores, plants, mobs and structures to generate there.

## Profiles

| Profile | What it is | How to get it |
|---|---|---|
| Native | Only what Merlin's Inferno and vanilla put in the dimension | Disable the `evergarden_enhanced` datapack |
| Enhanced | Native, plus whatever other mods add to overworld biomes through tags | Default: the built-in datapack `evergarden_enhanced` is on |
| Expanded | Enhanced, plus whole biomes of other mods inside the Evergarden | Not available yet |

`evergarden_enhanced` only contains biome tags. It files the Evergarden's biomes under `#minecraft:is_overworld`,
`#c:is_overworld` and the matching climate and type tags (`#minecraft:is_forest`, `#c:is_swamp`, `#c:is_cold/overworld`
and so on). A mod whose biome modifiers target those tags reaches the Evergarden with no further work.

Switch it per world on the datapack screen when creating the world, or with
`/datapack disable "mod/merlins_inferno:packs/evergarden_enhanced"` (new chunks only; chunks already generated keep what
they have).

The dimension never needs another mod to work. With none installed, Native and Enhanced generate the same world.

## The Evergarden's own tags

Target these from your own datapack instead of listing biomes one by one.

| Tag | Biomes |
|---|---|
| `#merlins_inferno:evergarden_biomes` | Every biome the mod adds to the dimension |
| `#merlins_inferno:evergarden_overworld_like` | The land biomes and the river: where ordinary overworld resources belong |
| `#merlins_inferno:evergarden_forest` | Amberwood, Frostpine Woods, Blackbriar Forest, Emerald Grove |
| `#merlins_inferno:evergarden_cold` | Frostpine Woods, Runic Highlands, Vestra |
| `#merlins_inferno:evergarden_wet` | Gloommire, the river |
| `#merlins_inferno:evergarden_coast` | Vestra |
| `#merlins_inferno:evergarden_cave` | Reserved for cave biomes (empty) |
| `#merlins_inferno:evergarden_hostile_surface` | Biomes where monsters spawn under the open sky (empty) |

The dimension also uses nine vanilla oceans, `minecraft:beach`, `minecraft:snowy_beach` and `minecraft:stony_shore`.
Those are vanilla biomes: anything a mod adds to them in the Overworld it also adds in the Evergarden.

## Adding a feature by hand

When a mod does not use biome tags, add its placed feature with a NeoForge biome modifier in your own datapack,
`data/<your_namespace>/neoforge/biome_modifier/<name>.json`:

```json
{
  "type": "neoforge:add_features",
  "biomes": "#merlins_inferno:evergarden_overworld_like",
  "features": "create:zinc_ore",
  "step": "underground_ores"
}
```

Before adding one, check three things.

- The placed feature id exists in the version of the mod you ship. A missing id stops the datapack from loading.
- The mod does not already add it through a tag the Enhanced profile covers; adding it twice doubles the ore.
- The ore's target blocks match the ground. The Evergarden's rock is vanilla stone and deepslate, so features that
  replace `#minecraft:stone_ore_replaceables` and `#minecraft:deepslate_ore_replaceables` work as they are.

Mob spawns use `neoforge:add_spawns` the same way. Monsters added to the surface biomes still do not spawn under the
open sky in the Evergarden unless the biome is in `#merlins_inferno:evergarden_hostile_surface`; underground they spawn
normally.

## What does not come across by itself

- Worldgen that checks for the Overworld dimension id instead of a biome.
- Structures whose biome list names vanilla biomes one by one. Add the Evergarden's biomes to that structure's
  `has_structure` tag in your datapack.
- Anything keyed to the dimension: seasons, special fishing tables, dimension-locked recipes.
- Strongholds: the Evergarden never generates them, whatever the tags say.

## Diagnostics

When a world starts, the log has one line beginning `Evergarden compat:` with the active profile and, per mod, how many
features and spawns it added to the Evergarden's biomes. Create, Applied Energistics 2, Mekanism and Farmer's Delight
are checked by name: if one is installed and added nothing, a warning says so. They are the mods the dimension is tested
against, not a guarantee for every version or addon.
