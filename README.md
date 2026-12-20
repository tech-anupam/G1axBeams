<p align="center">
  <img src="docs/assets/banner.svg" alt="G1axBeams" width="100%"/>
</p>

<p align="center">
  <img src="docs/assets/badge-mc.svg" alt="Minecraft 1.21.11"/>
  <img src="docs/assets/badge-loader.svg" alt="Fabric"/>
  <img src="docs/assets/badge-items.svg" alt="8 Strikes"/>
  <img src="docs/assets/badge-mp.svg" alt="Multiplayer"/>
  <img src="docs/assets/badge-license.svg" alt="CC0-1.0 License"/>
</p>

<p align="center">
  Call down giant asteroids, black holes, solar beams, time-stop domes, orbital lightning storms, a spinning golden adaptation wheel, and a terrain-drilling 3D arrow anywhere you point.<br/>
  Every trigger switches between multiple camera sequences and shows its own targeting view, sound effects, particles, and crater shape.
</p>

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## What G1axBeams Does

G1axBeams adds seven rare targeting items to its own **G1axBeams** Creative tab. When you aim one at the ground, glowing shapes and particles appear directly on the blocks you are targeting. When you fire, the camera hides your hand and cuts through different multi-angle scenes each time you trigger an item while nearby players in multiplayer watch the same event live.

If you want to run strikes near bases or towns without digging craters, terrain destruction can be turned off with one command.

<p align="center">
  <img src="docs/assets/controls.svg" alt="Hold right-click to aim, pick your target, left-click to fire" width="100%"/>
</p>

## The Eight Weapons

| | Weapon | Blast Radius | What Happens |
| :-: | :--- | :-: | :--- |
| <img src="docs/assets/starfall.svg" width="44" alt="Asteroid Crash"/> | **Asteroid Crash** | 38 blocks | Drops a huge burning asteroid out of the sky with a blazing tail, triple ground shockwaves, an expanding air dome, and a rising magma plume. Carves down to bedrock and leaves a jagged glowing meteorite core buried in the center. |
| <img src="docs/assets/singularity.svg" width="44" alt="Black Hole"/> | **Black Hole** | 38 blocks | Opens a black hole that bends the terrain around it with a wide swirling ring of light. Pulls creatures inward in a spiral before collapsing in a flash, tearing a massive round void shaft straight through bedrock with floating obsidian and amethyst shards hovering inside. |
| <img src="docs/assets/helios.svg" width="44" alt="Solar Beam"/> | **Solar Beam** | 34 blocks | Calls down six orbiting golden spheres that merge with spinning light pillars before firing a blinding triple-helix beam straight down through bedrock into the void, surrounded by six glowing sun-ray trenches across the ground. |
| <img src="docs/assets/chrono.svg" width="44" alt="Time Stop"/> | **Time Stop** | 32 blocks | Surrounds the target in a teal dome wrapped in three spinning rings. Everything inside turns cool gray and freezes in mid-air before shattering outward, coating the ground in blue ice and quartz with six tall crystal spires. |
| <img src="docs/assets/tempest.svg" width="44" alt="Storm Call"/> | **Storm Call** | 36 blocks | Sweeps a blue radar ring showing five target spots, then summons a glowing storm ring high in the clouds that drops five staggered forked lightning bolts, leaving five mini-craters topped with basalt pillars and lightning rods. |
| <img src="docs/assets/adaptation.svg" width="44" alt="Adaptation Wheel"/> | **Adaptation Wheel** | 40 blocks | Turns the surrounding world monochrome while a giant golden eight-spoke wheel floats overhead and rotates in heavy clanking clicks. On the final turn, eight golden and crimson slashes tear straight down to bedrock, carving an eight-spoke wheel canyon around a glowing central pedestal. |
| <img src="docs/assets/tunnel.svg" width="44" alt="Tunnel Arrow"/> | **Tunnel Arrow** | 30 blocks | Launches a spinning 3D arrow with trailing rings while the camera chases right behind it. On contact, it drills diagonally through solid terrain all the way down to bedrock, carving a glowing magma-lined tunnel into a deep blast chamber. |
| <img src="docs/assets/shrine.svg" width="44" alt="Cursed Shrine"/> | **Cursed Shrine** | 44 blocks | Turns the sky blood red over a dark reflective horizon while a horned crimson shrine with a fanged doorway and bone mound rises out of the ground. Once open, hundreds of white and crimson slashes shred the surrounding terrain in every direction. |

## In-Game Commands

Operators can grab all seven items or fire any strike directly from chat:

| Command | Purpose |
| :--- | :--- |
| `/g1axbeams give` | Adds all eight G1axBeams items to your inventory |
| `/g1axbeams fire <type> [x y z]` | Calls a strike at your feet or chosen coordinates (`starfall`, `singularity`, `helios`, `chrono`, `tempest`, `adaptation`, `tunnel`, `shrine`) |
| `/g1axbeams destructive <true\|false>` | Turns crater digging and ground changes on or off while keeping visuals and effects |
| `/g1axbeams clear` | Cancels active strikes immediately and frees frozen creatures |

## Multiplayer and World Safety

- Nearby players in the same dimension see every strike, flash, and aftermath together.
- Turning off destructive mode lets you run full strikes safely around builds and lobbies.
- Creative players are protected from lethal strike damage, and spectators are never pulled or frozen.

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## Requirements

- **Minecraft** 1.21.11
- **Fabric Loader** 0.20.1 or newer
- **Fabric API**

Drop the G1axBeams jar and Fabric API into your `mods` folder and launch the game. Open the **G1axBeams** Creative tab or run `/g1axbeams give` to try all eight weapons.

## License

Released under the [CC0-1.0](LICENSE) license.
