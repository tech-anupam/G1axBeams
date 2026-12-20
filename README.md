<p align="center">
  <img src="docs/assets/banner.svg" alt="G1axBeams" width="100%"/>
</p>

<p align="center">
  <img src="docs/assets/badge-mc.svg" alt="Minecraft 1.21.11"/>
  <img src="docs/assets/badge-loader.svg" alt="Fabric"/>
  <img src="docs/assets/badge-items.svg" alt="5 Strikes"/>
  <img src="docs/assets/badge-mp.svg" alt="Multiplayer"/>
  <img src="docs/assets/badge-license.svg" alt="CC0-1.0 License"/>
</p>

<p align="center">
  Call down meteor impacts, black holes, solar beams, time-freeze domes, and orbital lightning storms anywhere you point.<br/>
  Every item has its own targeting view, sky effect, sound sequence, screen shake, and ground crater.
</p>

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## What G1axBeams Does

G1axBeams adds five rare targeting items to its own **G1axBeams** Creative tab. When you aim one at the ground and fire, the sky responds overhead and a full-scale strike hits the exact spot you chose. Nearby players in multiplayer see and hear the entire event together.

Each weapon behaves differently from the others, from pulling enemies into a swirling black hole to freezing them in mid-air before shattering the ground into ice and glass. If you only want the visual show without damaging your builds, terrain destruction can be turned off with a single command.

<p align="center">
  <img src="docs/assets/controls.svg" alt="Hold right-click to aim, pick your target, left-click to fire" width="100%"/>
</p>

## The Five Weapons

| | Weapon | Blast Radius | What Happens |
| :-: | :--- | :-: | :--- |
| <img src="docs/assets/starfall.svg" width="44" alt="Starfall"/> | **Starfall Designator** | 26 blocks | Lifts your view out to a curved blocky planet in space while you lock onto a target. Firing dives back down as a flaming meteorite tears through the sky, leaving a scorched bowl crater, magma, flying debris, and a rising smoke plume. |
| <img src="docs/assets/singularity.svg" width="44" alt="Singularity"/> | **Event Horizon Lens** | 28 blocks | Opens a spinning black hole above the target that bends the world around it. Mobs and players spiral inward toward the glowing ring before it collapses into a flash, carving a round obsidian and amethyst hollow. |
| <img src="docs/assets/helios.svg" width="44" alt="Helios"/> | **Helios Lance** | 24 blocks | Darkens the sky as six golden nodes close in with lightning around the edge. At full charge, a twin twisting pillar of solar fire drops from above, turning the ground into glowing rings of stained glass, basalt, and magma. |
| <img src="docs/assets/chrono.svg" width="44" alt="Chrono"/> | **Chrono Spire** | 22 blocks | Builds a shimmering teal dome wrapped in orbiting rings. Everything inside cools to gray and freezes in place, even in mid-air. Seconds later the dome shatters, coating the ground in blue ice, packed ice, quartz, and tinted glass. |
| <img src="docs/assets/tempest.svg" width="44" alt="Tempest"/> | **Tempest Relay** | 26 blocks | Displays a sweeping radar circle showing five impact spots. Firing brings down a high-altitude storm ring that slams all five spots in sequence with forked blue lightning spears, thunderclaps, and scorched craters. |

## In-Game Commands

Operators can manage strikes and grab all five items right from chat:

| Command | Purpose |
| :--- | :--- |
| `/g1axbeams give` | Adds all five G1axBeams items to your inventory |
| `/g1axbeams fire <type> [x y z]` | Calls a strike at your feet or at chosen coordinates (`starfall`, `singularity`, `helios`, `chrono`, `tempest`) |
| `/g1axbeams destructive <true\|false>` | Turns crater digging and ground changes on or off while keeping all visuals and effects |
| `/g1axbeams clear` | Cancels any active strikes immediately and frees frozen creatures |

## Multiplayer and World Safety

- All nearby players in the same dimension see the incoming strike, flashes, and aftermath in sync.
- Bedrock is never broken.
- Turning off destructive mode lets you run cinematic strikes around bases, lobbies, and towns without leaving craters.
- Creative players are protected from lethal strike damage, and spectators are never pulled or frozen.

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## Requirements

- **Minecraft** 1.21.11
- **Fabric Loader** 0.20.1 or newer
- **Fabric API**

Drop the G1axBeams jar and Fabric API into your `mods` folder and launch the game. Open the **G1axBeams** Creative tab or run `/g1axbeams give` to start testing each weapon.

## License

Released under the [CC0-1.0](LICENSE) license.
