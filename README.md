# Octo Arms Utility

A NeoForge 1.21.1 add-on for [Create: Octo Arms](https://www.curseforge.com/minecraft/mc-mods/create-octo-arms), made for the Create: Mint & Machine modpack. Mod ID: `octo_arms_utility`. Unofficial: Octo Arms is SenDeliver's mod; this one only adds to it.

Three things for Tentacle Rigs:

**Air refill.** A worn Rig takes Air from your other air sources about once a second:
- backtanks in armor or accessory slots (an Air Tank slot, say);
- the Pressurized Air upgrades of worn Sophisticated Backpacks (with Sophisticated Air Tank);
- armor with Ars Technica's Pressure thread, whose air never runs out.

Air moves one for one, the emptiest source first, up to 10 a second by default (a climbing Copper Rig uses 2). Creative players need none.

**Schematic Arm.** A module you fit to a Rig:
- Craft it (Schematic and Quill, two Precision Mechanisms, a Mechanical Arm, a Brass Casing), then craft it together with a Rig to fit it. Air, enchantments and Rig Settings stay. Craft the fitted Rig alone to take the Arm off.
- Wearing the Rig, hold a deployed Create schematic (uploaded at a Schematic Table) and press **Ctrl + B**. The Rig builds it block by block, a block every 4 ticks, within its Reach (Copper 4, Netherite 7, plus Far Reach), using 1 Air a block.
- Blocks come from your inventory, then your backpacks (worn or carried; any item in the `octo_arms_utility:backpacks` tag that holds an inventory, Sophisticated Backpacks by default), then, if the server allows it, nearby containers you may use.
- It builds the bottom layer first and hanging blocks (torches, levers...) once there is something to hang them on. It never breaks a block: a different block in the way is left and counted. Belts are left to a Schematicannon.
- Blocks go in as if you placed them, so claims (Open Parties and Claims and the like), spawn protection and adventure mode apply.
- The top left of the screen shows the progress and the items you're short of. Press the key again to stop. Building pauses while you hold something else and goes on when you take the schematic back up.

**Letting go in midair.** Octo Arms sets you down to the ground when you turn the Rig off, and nothing else works until you land. Now:
- With a jetpack that has fuel or an elytra on, the arms let go at once, so you can fly on. Any worn item in the `octo_arms_utility:flight_gear` tag counts.
- Without one they still set you down gently; turn the Rig off again on the way to let go.
- A Rig that has lost its hold can be turned off too.

It's each player's own choice: `letGo` in `config/octo_arms_utility-client.toml` is `WITH_FLIGHT_GEAR` (default), `ALWAYS` (let go whatever you wear) or `NEVER` (Octo Arms' own way).

**Server settings** (`serverconfig/octo_arms_utility-server.toml`):

| Setting | Default | |
|---|---|---|
| `refill.enabled` | true | Refill Rigs at all |
| `refill.fromBackpacks` | true | From Sophisticated Air Tank backpack upgrades |
| `refill.fromBacktanks` | true | From backtanks and other Create air sources |
| `refill.fromPressureThread` | true | From armor with Ars Technica's Pressure thread |
| `refill.airPerSecond` | 10 | Most Air moved per second |
| `builder.enabled` | true | Let Schematic Arms build |
| `builder.ticksPerBlock` | 4 | Ticks between two blocks |
| `builder.airPerBlock` | 1 | Rig Air per block |
| `builder.fromBackpacks` | true | Take blocks from backpacks |
| `builder.fromNearbyContainers` | false | Take blocks from nearby containers (outside spawn protection; with Open Parties and Claims, only unclaimed chunks and your or your party's claims) |
| `builder.containerRange` | 8 | How far containers count |
| `builder.maxBlocks` | 50000 | Largest schematic an Arm takes on (0 = no limit) |

Needs Create 6.0.10 or later (below 6.1) and Octo Arms 1.8 (2.0, in beta, is untested). Curios (or Accessories with its Curios layer), Sophisticated Backpacks, Sophisticated Air Tank and Open Parties and Claims are optional.

## Reporting a problem

Open an issue at [TheSkyFell/octo-arms-utility/issues](https://github.com/TheSkyFell/octo-arms-utility/issues/new/choose). The form asks for the mod and NeoForge versions and a link to the game log (`logs/latest.log`) or crash report.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the latest jar and build log are pushed to the `ci-output` branch and attached to each run as an artifact.

Other mods' classes come from `stubs/`: compile-only stand-ins whose signatures are copied from the exact versions in the modpack. They are never packaged, and CI fails if a stub class ends up in the jar. To check the stubs, build once against the real jars: `./gradlew build -PrealMods=<folder with the Create, Octo Arms, Curios and Open Parties and Claims jars>`. The classes should come out the same.

Game tests (`src/gametest`) run in a real server: `./gradlew runGameTestServer -PrealMods=<folder> -PgameTestMods=<folder without Open Parties and Claims>`, with Create, Octo Arms, Curios, Sophisticated Backpacks, Sophisticated Core and Sophisticated Air Tank in the folder. They cover the refill from a backtank and from a backpack, fitting and removing the Arm, building a small schematic, waiting for items, and leaving blocks in the way.

MIT-licensed (`LICENSE`). Uses Create's schematic code (MIT) the way a Schematicannon does.
