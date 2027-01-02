<p align="center">
  <img src="docs/landscapes.svg" width="100%" alt="Living Landscapes · Alpine peaks, a winding river and forest meadows. Minecraft 1.21.1 for NeoForge.">
</p>

<h1 align="center">Living Landscapes</h1>

<p align="center">
  <strong>Follow a lane through an old orchard, cross a windblown meadow, then follow the river underground.</strong>
</p>

<p align="center">
  <a href="https://github.com/sofutoandowettox/Living-Landscapes/releases/download/v3.2.0-alpha.8/living-landscapes-3.2.0-alpha.8.jar"><strong>Download 3.2.0-alpha.8 ↓</strong></a>
  &nbsp; · &nbsp; <a href="#wind-waves">Wind Waves</a>
  &nbsp; · &nbsp; <a href="#installation">Install</a>
  &nbsp; · &nbsp; <a href="#integrations">Integrations</a>
  &nbsp; · &nbsp; <a href="#field-notes">Field notes</a>
  &nbsp; · &nbsp; <a href="GUIDE.md">Руководство на русском</a>
</p>

Living Landscapes shapes the Overworld at three scales. **48 elevation samples from 12 real regions** give valleys and ridges their profiles. Local climate and terrain guide forests, fields and waterways. At walking distance, look for uprooted trunks, patches of wildflowers and tiny glowing mushrooms along underground rivers.

**Play with just NeoForge.** All twelve regions, the cave systems and the countryside are included. Optional mods can supply local plants, crops, villages and weather, or take over parts of terrain generation.

<table>
<tr>
<td width="50%"><img src="docs/meadow-31.png" alt="Wildflowers and tall grass on a sunny hillside"><br><strong>01 &nbsp; Open country</strong><br>Ribbons of grass follow the wind across a meadow. Irregular fields meet stone walls, farm lanes and river crossings.</td>
<td width="50%"><img src="docs/forest-31.png" alt="Spruce trees of different heights beside a rocky slope"><br><strong>02 &nbsp; Old woods</strong><br>Young stands give way to clearings and mature trees. Look for exposed roots, fallen trunks, moss and mushroom glades.</td>
</tr>
<tr>
<td><img src="docs/karst-hall.png" alt="A tall underground hall with a river at its base"><br><strong>03 &nbsp; The World Below</strong><br>Underground tributaries meet in karst halls. Rock shelves and gravel banks give you places to leave the water.</td>
<td><img src="docs/botanica-a4.png" alt="A display of cave plants below serpentinite and gneiss masonry"><br><strong>04 &nbsp; A builder’s collection</strong><br>Bring home maidenhair, spleenwort, liverwort and glowing mycena. Cut gneiss and serpentinite into bricks, stairs and slabs.</td>
</tr>
</table>

## Along the forest edge · 3.2 α8

![Wild roses and hazel with cornflowers, harebells, bark moss and exposed roots](docs/shrubs-roots-a8.png)

Look for patches of flat moss on the **north side** of newly generated trunks. Hazel and wild roses have two open branches, and single flowers appear more often between clusters. Fallen trees now hold a clump of earth in their roots, even where another feature changes the soil nearby. Dig it up with a shovel for rooted dirt.

## Wind Waves

[**Wind Waves 1.0.0 · Client download**](https://github.com/sofutoandowettox/Living-Landscapes/releases/tag/windwaves-v1.0.0) &nbsp; · &nbsp; [Source](winds/)

Watch a gust travel across a meadow. Grass bends from the base, flowers nod, and leaves move more subtly. Wind Waves uses the direction and strength from Immersive Winds. The animation runs on the GPU and works in existing chunks.

| What you want | What to install |
| --- | --- |
| Landscapes, forests, caves and villages linked by trails | Living Landscapes on the client and server, with NeoForge |
| Mist and spray that follow the wind | Add a compatible Immersive Winds setup |
| Moving grass, flowers, shrubs and leaves | Add Wind Waves to the client with **Sodium 0.8.15** and Immersive Winds. Wind Waves can run independently of Living Landscapes. |

**Check the [lantern warning](#lantern-compatibility) before installing Immersive Winds with Amendments.** The combined test used a private build. Wind Waves does not change lantern registration.

In `config/immersivewind.json`, enable `enableWind` and `enableSwayingGrass`. With a render distance of 15 and a fade distance of 5, movement fades from 10 to 15 blocks away. Wind Waves targets the standard Sodium shader and skips the extra motion when an Iris shader pack is active. Tests used Iris 1.8.14-beta.1 with shaders off.

## The river in α6

![An underground river between layered deepslate ledges, with vines and a sloping gravel bank](docs/karst-banks-a6.png)

Some underground rivers used to hit a perfectly straight wall where a nearby structure stopped the cave carver. In α6, rock ledges project from the cave side of that boundary. The river keeps its bed. Higher up, passages can open through thin rock into existing dry caves.

<details>
<summary><strong>Compare the same bend in α5 and α6</strong></summary>

| 3.2 α5 | 3.2 α6 |
| --- | --- |
| ![The previous flat wall](docs/karst-banks-a5.png) | ![The new layered wall](docs/karst-banks-a6.png) |

Both captures come from fresh Homestead test worlds at the same camera position. For a close comparison, use spectator mode and night vision.

```text
Seed  -5847873744340940644
/tp @s 230.3926 -17.3104 260.6104 -28.77 8.83
```

The exact view depends on the mod list, settings and structure placements. See [field notes](#field-notes) for the measurements.

</details>

## A pocket atlas

The mod stores four small heightmaps per region inside the JAR. It rotates, reflects and blends them according to the seed and local terrain. A region can influence several biomes, and the same biome can sit on different landforms. The atlas works offline.

| Landscape | Sources of relief |
| --- | --- |
| Sheltered valleys and rolling hills | The English Cotswolds · Scottish Highlands · Tuscany |
| Lakes, fjords and high passes | Finnish Karelia · Norwegian fjords · Swiss Alps |
| Long ridges and glacial valleys | Altai · Patagonia · New Zealand’s Southern Alps |
| Forested slopes and open plains | Japan’s Kii Peninsula · North American prairie · East African savanna |

## Installation

| Minecraft Java | Loader | Runtime | Release |
| --- | --- | --- | --- |
| **1.21.1** | NeoForge **21.1.267** tested | Java **21** | [3.2.0-alpha.8 · Pre-release](https://github.com/sofutoandowettox/Living-Landscapes/releases/tag/v3.2.0-alpha.8) |

1. Back up your world. For a first look, create a fresh world using the normal Overworld preset.
2. Place [the mod JAR](https://github.com/sofutoandowettox/Living-Landscapes/releases/download/v3.2.0-alpha.8/living-landscapes-3.2.0-alpha.8.jar) in `mods/`. Remove older copies of Living Landscapes or Bushify. Both use the same registry ID, `bushify`.
3. Install the same mod version on the client and server. Install each optional mod’s own dependencies separately.
4. Explore **new chunks**. Existing terrain stays as saved. Changing a terrain stack mid-world can leave visible seams.

The loader range declared by the JAR is `[21.1.219,21.2)`. The build above is the one used for the in-game checks.

## Integrations

**Read the middle column for a standalone playthrough.** The right column describes what changes when you add a mod. Versions in the first two tables identify the Homestead builds inspected for this release. The terrain adapter checks both version strings exactly. A build loading successfully does not verify every feature combination.

### Terrain, ecology and settlements

| Optional mod and version | Living Landscapes alone | With the mod |
| --- | --- | --- |
| **Tectonic 3.0.28 + Lithostitched 1.8.1** | The built-in inland relief pack works with Minecraft’s Overworld terrain. | Tectonic shapes the broad terrain. The dedicated adapter uses its density functions and adds regional relief. Both versions must match, with no competing generator detected. |
| **Regions Unexplored 0.6.3** | Local grasses, shrubs and trees use vanilla and Living Landscapes blocks. | Regional profiles recognize its habitats and can select frozen grass, bladed grass or clover where they survive. |
| **Nature’s Spirit 2.3.2** | Meadows and wetland edges use the built-in plant palette. | Regional profiles can use frigid grass, scorched grass, lush ferns and melic grass. **TerraBlender 4.1.0.8** handles placement in the tested pack. |
| **Geophilic 3.7** | Normal understory cover in vanilla biomes. | The additional cover calculation uses a 0.76 multiplier in vanilla biomes to limit crowding. |
| **Wilder Flowers 1.1.0** | Paths and farm sites recognize the built-in low vegetation. | Planners also recognize its clovers and moody wildflowers as soft ground cover where supported. |
| **Integrated Villages 1.3.3** | Road planning looks for vanilla village candidates. | Adds regular villages and reads the setting that disables vanilla villages, so roads can skip cancelled destinations. |
| **Repurposed Structures 7.5.22** | Vanilla village routes and crossings. | Adds the Overworld village structure set to the planner. |
| **Dungeons and Taverns 4.4.4** | Vanilla village routes and crossings. | Adds birch, jungle and swamp village sets from `nova_structures`. |

### Farming, caves and atmosphere

| Optional mod and version | Living Landscapes alone | With the mod |
| --- | --- | --- |
| **Farmer’s Delight 1.3.4** | Yarrow fills wild vegetable patches. No cutting board is required. | Wild crop patches and six cutting-board recipes. Reeds and feather grass give straw. Four flowers give dyes. |
| **Corn Delight 1.2.10** | Wheat fills the field plans reserved for corn. | Rows of field corn drop Corn Delight corn and seeds. Homestead also uses **Mysterious Mountain Lib 1.3.16**. |
| **Bountiful Fares 3.0.13** | Farm orchards use oak. | Apple logs and foliage replace oak in orchards, with flowering leaves when available. |
| **Naturalist 2.0.7** | Farm ponds include water and lily pads. | The pond builder can also place a duck. |
| **Galosphere 1.5.5** and **YUNG’s Cave Biomes 3.1.1** | Karst avoids lush caves, dripstone caves and the Deep Dark. | The cave filter also leaves these mods’ specialist biomes to their own generators. This is a placement safeguard. |
| **BCLib 21.0.29** | Standard client fog events apply the local atmosphere. | A client hook also handles fog when BCLib’s custom renderer takes over. |
| **Iris 1.8.14-beta.1+mc1.21.1** | Living Landscapes controls its own mist and coastal effects. | An active shader pack suppresses overlapping effects. The Homestead captures used Iris with shaders off. |
| **Immersive Winds 0.9** | Wind-shaped meadow patterns and local atmosphere work independently. | The optional client bridge reads wind direction and strength for plant particles, mist and sea spray. **See the lantern warning below.** |

Farmer’s Delight **1.3.4+** and Corn Delight **1.2.10+** are optional minimum versions in the mod metadata. The other version numbers above are reference builds unless marked exact.

> [!WARNING]
#### Lantern compatibility

> **Immersive Winds and Amendments.** Amendments 2.2.7 blocks stock Immersive Winds through 0.9 because the client lantern mixin can change wall-lantern registration. The combined test used a private wind build with the lantern subsystem removed, Sinytra Connector 2.0.0-beta.17 and Forgified Fabric API 0.116.15+2.3.6. That build is **not distributed here**. If you use Amendments, leave stock 0.9 disabled. The Living Landscapes wind toggle cannot resolve a loader conflict.

<details>
<summary><strong>Alternative terrain stacks, fallback behavior and separate compatibility fixes</strong></summary>

These paths are implemented or documented from earlier profiles. They were outside the standard α6 test configuration.

| Alternative | Without it | When detected |
| --- | --- | --- |
| **GeoGradient 2.3.0** | Local warmth combines biome temperature, elevation and a climate noise adjustment. | Omits the extra temperature noise so the geographical climate has more influence. |
| **Dynamic Waters 14.1.0** | Local spring, cascade and hollow-lake generation is available. | Disables that surface water pass and the dedicated terrain adapter. Underground karst has its own switch. |
| **Natural Philosophy 4.1.0** | Regular vegetation cover. | Halves the cover calculation. Avoid combining it with Geophilic because their vanilla biome files overlap. |
| **Other Tectonic versions, or a missing Lithostitched match** | Standalone relief is available when no external generator is detected. | Neither built-in terrain pack is selected. Vegetation and other independent features remain available. |
| **Terralith, TerraForged, ReTerraForged, OTG, Big Globe, Terrain Diffusion** | The built-in relief pack can run. | Recognized mod IDs disable both relief packs. This guard is not a compatibility certification. |
| **Towns and Towers** | Vanilla village candidates. | The planner recognizes `towns_and_towers:towns`. No version was verified in this profile. |

Homestead also used **Sodium 0.8.15** and **Particle Rain 4.0.4**. The main mod has no dedicated adapter for either. Wind Waves hooks into Sodium separately. Flowering field forms use flower tags to help map rendering, including **Xaero’s World Map 1.47.0**.

Two **separate** Homestead fixes covered Galosphere resources and Create 6.0.10 recipes (`bushify-galosphere-resources` 1.0.2), and Small Ships 2.0.2 (`bushify-smallships-compat` 1.0.0). The main JAR includes neither fix.

</details>

## Field notes

**Tuning.** After the first launch, open `config/bushify-common.toml`. Use `karstSystems` for tunnels and rivers, `caveGeology` for rock formations, and `caveBotanica` and `earthMaterials` for plants and stone. On the surface, try `fieldFrequencyPercent`, `treeAgeVariation`, `villageRoads` and `riverBridges`. Client wind effects use `immersiveWindEffects` in `config/bushify-client.toml`.

**Checking the terrain adapter.** Search `logs/latest.log` for `[Bushify] Living Landscapes adapter=true` when using the exact Tectonic pair. A standalone world normally reports `false` here. Check `external terrain=false` for the standalone path.

**Testing.** The [route check](qa/check_routes.py) reads saved chunks and estimates where a player can move with two clear blocks overhead, a one-block step and no diving. In a 64 × 64 sample at the pictured bend, the connected water surface with headroom grew from **374 to 430 blocks** between α5 and α6. The [ore check](qa/check_vein.py) looks for isolated ore blocks at the pictured river bend. These are local samples, not a guarantee that every cave connects.

<details>
<summary><strong>Build from source and report a worldgen issue</strong></summary>

The current build scripts use a Windows PrismLauncher library cache. Launch Minecraft 1.21.1 with NeoForge 21.1.267 once, then use Python 3.11+ and a JDK with Java 21 support from the repository root.

```powershell
python build.py
python verify.py
```

The output is `build/bushify-3.2.0-alpha.8.jar`. The release asset is renamed for readability. The bundled atlas is ready to use. Rebuilding the elevation data is optional.

To build Wind Waves separately, set `WINDWAVES_MODS` to a directory with the Minecraft 1.21.1 JARs for Sodium 0.8.15, Iris, Connector and Immersive Winds. Run `python winds/build_winds.py`. The output is `build/windwaves/windwaves-1.0.0.jar`.

[Report an issue](https://github.com/sofutoandowettox/Living-Landscapes/issues) with your seed, coordinates, dimension, mod versions and whether the chunks were newly generated. Remove personal information from logs before posting.

[Terrain adapter](src/Connector.java) · [Elevation sampling](src/EarthAtlas.java) · [Cave carver](src/Karst.java) · [Technical history in Russian](CONNECTOR.md)

</details>

---

<p align="center"><img src="icon.png" width="64" alt="Living Landscapes icon"></p>

**Living Landscapes** was originally released as **Bushify**. Mod code is All Rights Reserved. The terrain atlas uses [Copernicus DEM GLO-30](https://registry.opendata.aws/copernicus-dem/). Keep the [source credits and redistribution terms](EARTH-NOTICE.txt) with the data.
