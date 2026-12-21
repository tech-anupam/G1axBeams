<p align="center">
  <img src="docs/assets/banner.svg" alt="G1axBeams" width="100%"/>
</p>

<p align="center">
  <img src="docs/assets/badge-mc.svg" alt="Minecraft 1.21.11"/>
  <img src="docs/assets/badge-loader.svg" alt="Fabric"/>
  <img src="docs/assets/badge-items.svg" alt="7 Strikes"/>
  <img src="docs/assets/badge-mp.svg" alt="Multiplayer"/>
  <img src="docs/assets/badge-license.svg" alt="CC0-1.0 License"/>
</p>

<p align="center">
  Call down giant asteroids, block-pulling black holes, solar beams, time-stop domes, linked lightning storms, terrain-drilling arrows, and a crimson cursed shrine anywhere you point.<br/>
  Every trigger switches between multiple camera sequences and renders its targeting view straight onto the real blocks.
</p>

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## What G1axBeams Does

G1axBeams adds seven craftable superweapons to its own **G1axBeams** Creative tab. When you aim at the ground, clean world-locked previews and particles appear directly on the blocks you are targeting. Firing hides your hand and cuts through different camera angles each time while nearby players in multiplayer see the same event live.

In Survival mode, each weapon has limited uses and breaks once spent, so you craft a new one with rare ingredients. In Creative mode, items never wear down. If you want strikes without digging craters or spreading netherrack, terrain destruction can be turned off with one command.

<p align="center">
  <img src="docs/assets/controls.svg" alt="Hold right-click to aim, pick your target, left-click to fire" width="100%"/>
</p>

## The Seven Weapons

| | Weapon | Uses | Radius | What Happens |
| :-: | :--- | :-: | :-: | :--- |
| <img src="docs/assets/starfall.svg" width="44" alt="Asteroid Crash"/> | **Asteroid Crash** | 2 | 46 blocks | Drops a huge burning asteroid out of the sky with a blazing tail, triple ground shockwaves, an expanding air dome, and a rising magma plume. Carves down to bedrock and embeds a jagged glowing meteorite core in the center. |
| <img src="docs/assets/singularity.svg" width="44" alt="Black Hole"/> | **Black Hole** | 1 | 46 blocks | Rips real terrain blocks into the air to orbit inside a light-bending vortex alongside nearby mobs. As the sphere shrinks tight, it bursts outward with a jagged waveform shockwave and flings every orbiting block across the sky, carving a huge void shaft through bedrock with floating shards left inside. |
| <img src="docs/assets/helios.svg" width="44" alt="Solar Beam"/> | **Solar Beam** | 2 | 42 blocks | Calls down six orbiting golden spheres and vertical light shafts before dropping a wide triple-helix beam straight through bedrock into the void, bordered by six wide glowstone and stained-glass sun-ray trenches. |
| <img src="docs/assets/chrono.svg" width="44" alt="Time Stop"/> | **Time Stop** | 3 | 40 blocks | Surrounds the target in a teal dome with three spinning rings, actually stopping mobs, projectiles, water, lava, and block ticks inside while lifting loose terrain chunks mid-air. Seconds later it shatters outward into a checkered blue-ice and quartz floor with eight tall crystal spires. |
| <img src="docs/assets/tempest.svg" width="44" alt="Storm Call"/> | **Storm Call** | 3 | 44 blocks | Marks five impact beacons connected by blue targeting arcs, then summons a glowing storm ring high in the clouds that drops five forked lightning shafts linked by basalt and soul-fire trenches and crowned with lightning rods. |
| <img src="docs/assets/tunnel.svg" width="44" alt="Tunnel Arrow"/> | **Tunnel Arrow** | 4 | 34 blocks | Launches a spinning 3D arrow with trailing rings while the camera chases right behind it. On contact, it bores diagonally through solid terrain all the way down to bedrock, lining a magma and obsidian tunnel into a deep glowing blast chamber. |
| <img src="docs/assets/shrine.svg" width="44" alt="Cursed Shrine"/> | **Cursed Shrine** | 1 | 52 blocks | Turns the sky blood red over a dark reflective horizon while a horned crimson shrine with a flooded mirror moat, bone rib arches, and a fanged doorway rises from the ground. Netherrack, crimson nylium, basalt, magma, and fire bleed outward across nearby chunks as endless slashes carve wide canyons through the surrounding hills. |

## Survival Crafting

All seven items have shaped crafting recipes available right in the recipe book:

- **Asteroid Crash**: obsidian, fire charges, a nether star, and a netherite ingot.
- **Black Hole**: crying obsidian, ender eyes, amethyst shards, and a nether star.
- **Solar Beam**: gold blocks, blaze rods, glowstone, and a nether star.
- **Time Stop**: quartz blocks, blue ice, echo shards, and a clock.
- **Storm Call**: lightning rods, diamonds, copper blocks, and a heart of the sea.
- **Tunnel Arrow**: netherite scrap, TNT, a spectral arrow, and a crossbow.
- **Cursed Shrine**: red nether bricks, bone blocks, a wither skeleton skull, and a nether star.

## In-Game Commands

Operators can grab all seven items or fire any strike directly from chat:

| Command | Purpose |
| :--- | :--- |
| `/g1axbeams give` | Adds all seven G1axBeams items to your inventory |
| `/g1axbeams fire <type> [x y z]` | Calls a strike at your feet or chosen coordinates (`starfall`, `singularity`, `helios`, `chrono`, `tempest`, `tunnel`, `shrine`) |
| `/g1axbeams destructive <true\|false>` | Turns crater digging and ground changes on or off while keeping visuals and effects |
| `/g1axbeams clear` | Cancels active strikes immediately and frees frozen creatures and floating blocks |

## Multiplayer and World Safety

- Nearby players in the same dimension see every strike, floating block, flash, and aftermath together.
- Turning off destructive mode lets you run full strikes safely around builds and lobbies.
- Creative players are protected from lethal strike damage, and spectators are never pulled or frozen.

<p align="center">
  <img src="docs/assets/divider.svg" alt="" width="100%"/>
</p>

## Requirements

- **Minecraft** 1.21.11
- **Fabric Loader** 0.20.1 or newer
- **Fabric API**

Drop the G1axBeams jar and Fabric API into your `mods` folder and launch the game. Craft the items in Survival, open the **G1axBeams** Creative tab, or run `/g1axbeams give`.

## License

Released under the [CC0-1.0](LICENSE) license.
