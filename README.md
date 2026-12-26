# Mountain 5.1

*Version française : [README.fr.md](README.fr.md)*

A whole mountain world for Minecraft Java 26.4.1 (NeoForge), from the sea floor at −128 m to summits at 5,550 m. One block is one metre. Resorts, eighteen kinds of lifts you build yourself, weather you can set zone by zone, snow that changes, and some twenty sports.

The game is in English; players whose game is set to French see everything in French, signs and boards included.

## Install

In the `mods` folder of a **NeoForge 26.4.1** instance (client, and server for multiplayer), put a single file:

- `out/mountain-neoforge-26.4.1-5.1.0.jar`

You need **NeoForge 26.4.1.5-beta or later** and no other mod: neither MTR nor any API.

**Start a new world.** 5.1 redraws the resorts and their lifts: in a 5.0 world, places already visited will not match the new ones. A 4.0 world will not open properly. The first time you reopen a world, the game warns that its dimension is "experimental"; this is normal and is not shown again.

## First steps

1. Craft a **Mountain Pass**. Right-click: you arrive in the village of the first resort, on a plateau at about 1,500 m whatever the seed. Right-click again from there to go home. Sneak + right-click picks another resort.
2. **Right-click the ground** to lay your gear down, **right-click it** to get on, **sneak** to get off. Sneak + right-click puts it away.
3. Every action uses the keys you already have: movement, jump and sprint.

A **booklet** is given to you the first time you log in. It explains the whole mod, in English and in French (button at the top right), and draws every recipe.

`/logbook` shows your points per sport and your level. Each new level gives emeralds.

## The world

The seed decides everything: coasts, ranges, islands, biomes, resorts and their runs.

| Altitude | What is there |
| --- | --- |
| 5,751 and up | Nothing can be built: the limit is **y = 5750** |
| 5,550 | The Roof of the World, the highest summit |
| 3,500 | Above this you need an oxygen mask |
| ~1,500 | The plateau where you arrive |
| 0 | Sea level: beaches, cliffs, islands |
| −128 | Sea floor |

Most of the land is one high continent. Islands are mountains standing in the water.

### Snow and seasons

| Altitude | Snow |
| --- | --- |
| Below 1,200 | Never |
| 1,200 to 3,200 | Depends on the region: winter country, summer country, and a patchy spring thaw between them |
| Above 3,200 | Always, except on rock faces |

A region keeps its season over thousands of blocks. A ski resort and a summer resort are never neighbours: on the worlds measured, the closest pair is nearly two kilometres apart.

There are 66 biomes: larch and chestnut woods, blueberry moors, lavender plateaus, frozen lakes, vineyards, salt flats, snow penitentes, stone pillars, rainbow mountains, a volcano, beaches, cliffs and more. Overworld structures no longer appear; its own buildings exist only here, such as monasteries, lighthouses, castles, base camps, salt hotels and canopy walks.

## Finding things

| Command | What it does |
| --- | --- |
| `/mountain around` | Resorts and the giant around you |
| `/mountain locate <place>` | Nearest place, with a click to travel: `canyon`, `ski_jump`, `village`, `monastery`… |
| `/mountain lifts` | The lifts of the resort, their state and their coordinates |
| `/mountain map` | Prints the plan of the resort |
| `/locate structure mountain:<place>` | The vanilla command knows the same places |
| `/locate biome mountain:<biome>` | Works at any altitude |

**Resort Plan.** Right-click it to see the resort around you with its runs, lifts, canyons, trails and villages. From that screen you can print it on one map, or as a poster of nine maps to hang in item frames, sheet A1 at the top left.

## Lifts

### Build it with the kit

The **Lift Kit** builds stations, pylons, cable and vehicles by itself, in the mountains and in the overworld alike.

1. **Click in the air**: choose the family, the model, the places and the colour.
2. **Click the ground**: the first station.
3. **Click the ground further on**: the second station. The line is shown before it is built.

| Family | Places | What for |
| --- | --- | --- |
| Carpet | — | Beginners, on a gentle slope |
| Drag lift | 1 or 2 | The cheapest; its track is levelled by itself |
| Chairlift | 2 to 10 | Good for everything |
| Gondola | 4 to 16 | Sheltered, on long lines |
| Cable car | 20 to 200 | One or two very large cabins, to climb very high or cross to another valley |

When a line is refused, the message says why. **Right-click a big wheel or the desk** to set the lift up or take it down: the ground comes back as it was. If the game closes during the works, the ground is restored and the kit given back.

### Build it piece by piece

1. Place a **Bullwheel** at each end, on whatever structure you like: the mod adds no building.
2. Place **Pylon Heads** in between, on top of any pillar: the **Pylon Tube** goes as high as you want. The **Compression Pylon Head** holds the cable down from above, in a hollow. At most 96 supports.
3. For an **intermediate station**, place **Guide Wheels** instead of a head. Riders get on and off there, and the line may change direction.
4. With the **Haul Cable**, click the first bullwheel, each support, then the last bullwheel. The lift starts at once.
5. **Right-click a bullwheel** to set it up. The *Vehicles* page chooses the kind, seats, colour, doors, spacing and speed; the *Operation* page sets opening, hours, slow running, wind limit, the pass required and the garage.
6. Put snow on the ground in chairlift and drag-lift stations: riders arrive and leave with their skis on.

Only whoever laid the lift, their staff and operators can change its settings.

| Kind | Seats | Span between two supports | Wind limit |
| --- | --- | --- | --- |
| Rope tow | 1 | 60 m | 90 km/h |
| Platter lift, detachable, with reels | 1 | 120 m | 85 km/h |
| T-bar lift | 2 | 120 m | 85 km/h |
| Magic carpet | — | 96 m | 120 km/h |
| Fixed-grip chairlift | 1 to 4 | 300 m | 65 km/h |
| Detachable chairlift | 2 to 10 | 300 m | 60 km/h |
| Chondola (chairs and cabins) | 4 to 10 | 300 m | 60 km/h |
| Gondola lift | 4 to 16 | 350 m | 70 km/h |
| Pulsed gondola | 4 to 10 | 300 m | 65 km/h |
| Funitel | 16 to 30 | 500 m | 110 km/h |
| 2S gondola | 10 to 20 | 800 m | 80 km/h |
| 3S gondola | 20 to 38 | 1,500 m | 108 km/h |
| Cable car | 20 to 200 | 1,500 m | 80 km/h |
| Funicular | 40 to 200 | 64 m, on the ground | 150 km/h |
| Inclined elevator | 6 to 24 | 64 m, on the ground | 150 km/h |
| Rack railway | 40 to 160 | 64 m, on the ground | 130 km/h |

### Getting on and off

- **Chairlift, drag lift, carpet**: keep your skis on, move onto the **Boarding Mat**, the seat picks you up.
- **Cabin**: walk in through the open doors, or click the gate. Your skis are stowed once your seat is certain, and you leave on the side of the doors.
- **Lift Gate**: it gives you a number in the queue, per station and per direction.
- **Sneak** to jump off. High above the ground, a protection prevents a deadly fall.
- An obstacle on the line or a redstone signal on a bullwheel **stops the lift**.

### Passes, breakdowns and maintenance

Two server options, off at first:

- `passes`: the gates ask for a **Ski Pass**, bought with emeralds at a **Ticket Machine** (day, week, season, pedestrian, beginner, multi-resort).
- `breakdowns`: wear, ice, power cuts. Repair with the **Lift Toolbox** and iron nuggets by clicking a station. The backup engine brings the riders in.

### For Minecraft Transit Railway

The mod no longer uses MTR. The vehicles made for it are in a separate resource pack: `out/mountain-mtr-cable-cars-5.1.0.zip`.

It goes in the `resourcepacks` folder of a **1.20.4 game with MTR 4**, without this mod. It adds 72 vehicles to the **cable car** list of the depot:

- Chairlifts with 2, 4, 6, 8 or 10 seats. If the seats face backwards on your line, take the model marked *turned round*.
- Gondolas for 4, 6, 8, 10 or 12, with doors on the left, on the right or on both sides.
- Double-deck cable cars for 80 or 120. The cabin hangs about 8 blocks under the cable: raise the line or dig the platform to match.

## Resorts

Villages lie between 1,200 and 3,800 m, half of them around 2,150 m.

| Resort | Season | Character |
| --- | --- | --- |
| Beginners | Winter | Snow garden, carpets, rope tow, pocket park and very gentle slopes |
| Family | Winter | Gentle slopes, sled run, mini park |
| Nordic | Winter | Ski jumps, cross-country loops, snowmobiles |
| Ski resort | Winter | The most complete: runs of every colour, slaloms, ski jump |
| Freestyle | Winter | Snowparks, halfpipes, big air, ski cross |
| Freeride | Winter | Black runs, faces and couloirs |
| Glacier | Winter | More than 1,000 m of drop, cable car, super-G, speed skiing |
| Summer resort | Summer | Panorama cable car, trails, cliffs, mountain biking, canyon and rafting |
| Bike park | Summer | Nine mountain bike runs, from green to black |
| White-water massif | Summer | Canyons, rivers, cliffs and trails |
| Giant | Both | One huge mountain with camps and huts up to its summit |

Runs, canyons, rivers and trails always lead somewhere: back to a village, to a lift, or out by a path or a ladder. Stadiums, luges, zip lines and crags have a lift or a path up, and a run or a path back down to the village: follow the “Way to” signs.

**Slalom.** Pass red poles on the right, blue ones on the left. You may knock them with a shoulder. A missed gate costs 2 seconds.

**Competitions.** The **Competition Board** starts slalom, giant, super-G, downhill, cross, half-pipe, slopestyle, big air, jumping, speed skiing, biathlon, sled, downhill bike or judged freeride. Your best run comes down beside you, and the rankings keep the records.

**Alpine coaster.** Most ski resorts have a sled track on rails: click the desk, push forward to speed up, back to brake.

**Mountain biking.** Lay your bike down at the top of a dirt run: banked turns, jumps and rollers down to the village. The rental is at the foot of the lifts.

**Zip line.** Click the desk on the upper platform. Sprint to tuck in, back to brake. Found in the summer resorts and in some ski resorts.

**Biathlon.** Ski to the range, stand still for a moment, then shoot the targets.

## Weather and snow

The world is cut into zones: one around each resort, and squares of 1,024 blocks elsewhere. Each zone has its own weather, which melts into the next one. Fourteen kinds of weather follow one another, from the sea of clouds to the blizzard.

**Weather tablet.** Right-click: you see the weather and the forecast of your zone, and you change them. Pick a sky, adjust rain, thunder, wind, direction, gusts, temperature, fog and sea of clouds, then how long it lasts. Everybody can use it; `sharedWeather: false` keeps it for operators. It works in the overworld too, where a snowy sky really makes it snow and freeze, even on plains.

Wind closes the lifts, each at its own limit. Snow packs down under traffic and turns hard, icy, heavy or bumpy, and the resorts groom at night. Away from the runs a steep, loaded slope can go: read the **bulletin** first.

| Command | What it does |
| --- | --- |
| `/mountain bulletin` | Weather, wind, fresh snow and avalanche danger |
| `/mountain snow` | State of the snow under your feet |
| `/mountain weather <name>` or `auto` | Forces a weather everywhere, or gives it back to the mod and clears what the tablets set (operators) |

**Rescue.** Take a **transceiver**, a **probe** and a **shovel** to find somebody under the snow. The **Mountain Phone** calls the ski patrol, and shows the plan, lifts, runs, route, weather, webcams and friends. The **Avalanche Charge** and the **Avalanche Exploder** release a slope before the skiers do.

## Controls

| Gear | Forward / back | Left / right | Jump | Sprint |
| --- | --- | --- | --- | --- |
| Skis, snowboard | push / brake | turn | hold, then release | tuck |
| — in the air | flips | spins | hold to grab | |
| Snowmobile | throttle / brake | turn | hop | |
| Sled | push / brake | turn | hop | lie down |
| Groomer | forward / back | turn | tiller | blade |
| Snowplough | forward / back | turn | plough | |
| Quad, shuttle, truck | throttle / brake | turn | | |
| Mountain bike | pedal / brake | turn | jump | |
| Helicopter | forward / back | turn | up | down |
| Raft (up to 4) | paddle / hold back | turn | | |
| Paraglider | speed bar / brakes | turn | | spiral |
| Wingsuit | dive or glide with your view | turn | open the parachute | |
| Climbing | next hold | next hold | hold, release **in the green**: leap | |
| Abseiling | up / down | swing | bounce off the wall | |

Machines run on fuel: click them with a **Jerrycan** or coal.

Canyons need a harness for their abseils: right-click the anchor. To climb, right-click the auto belay at the foot of a route; holds of the same colour make up the route.

## Your own course

Place a start, gates and a finish. With the **tracer**, click them in order (64 gates at most). For a run sign, hold a direction board or a spruce sign and type `/piste red 12 The Wall`.

## In the overworld

| Thing | How |
| --- | --- |
| Lift | The kit, two clicks on the ground |
| Snow | The weather tablet, and snow guns and lances when it is cold |
| Run | Groomed snow, markers, nets, signs, gates, rails, start and finish; the groomer works too |
| Buildings | `/mountain build <building>` in front of you, `/mountain build undo` to take the last one down (operators): `chalet`, `hut`, `chapel`, `igloo`, `castle`, `garage`, `helipad`… |
| Sports and machines | Skis, sled, snowmobile, paraglider, wingsuit, bikes, climbing with holds and a belay |

Only in the mountains: avalanches, snow that changes, the contests of the resorts, sleds on rails and zip lines.

## Settings and performance

| File | Content |
| --- | --- |
| `config/mountain-server.json` | Weather (with `sharedWeather`), booklet at the start (`guideAtStart`), living snow, grooming, avalanches, fatigue, bindings, passes, breakdowns, fuel, rights over the lifts |
| `config/mountain-client.json` | Drawing distances, swing, fog, particles, ghosts, lighter graphics |

| Command | What it does |
| --- | --- |
| `/mountainview modest` | Lighter graphics, for modest machines |
| `/mountainview performance` | Time the mod spends drawing on your computer |
| `/mountainview reload` | Reads the client settings again |
| `/mountain performance` | Time spent on generation, light and writing on the server |
| `/mountain pregen resort` or `radius <chunks>` | Prepares the terrain in advance; `pause`, `resume`, `status` |
| `/mountain reload` | Reads the server settings again |
| `/mountain inspect` | Looks for blocks in the way of the lifts around |
| `/mountain building <kind>` | Finds a given building or fitting |

## Limits

- To go above y = 2031 the mod repacks block positions. In exchange **every world** is limited to ±16.7 million blocks in X and Z instead of ±30 million.
- A world made with this mod must be opened with this mod.
- New areas take a few seconds to load the first time. `/mountain pregen` does it in advance.
- **Compatibility**: 5.1 has only been tried on its own, with NeoForge. Rendering and optimisation mods are untested. The dimension is 5,888 blocks high: Distant Horizons may not show it.

## Build

`docker compose up --build` writes the JAR and the MTR pack to `out`. With Java 25 on the machine, `./gradlew build` does the same.

## Recipes

`/` separates rows and `·` is an empty slot.

- **Lift Kit** × 1 — `CIC / IRI / PPP` where C = `iron_chain`, I = `iron_block`, R = `redstone_block`, P = `#planks`
- **Weather Tablet** × 1 — `CGC / GRG / CGC` where C = `copper_ingot`, G = `glass_pane`, R = `redstone`
- **Mountain Guide** × 1 — `book`, `snowball`
- **Abseil Anchor** × 2 — `iron_ingot`, `iron_chain`
- **All-Mountain Piste Skis** × 1 — `spruce_planks`, `spruce_planks`, `stick`, `stick`, `iron_ingot`
- **All-Mountain Skis** × 1 — All-Mountain Piste Skis, `lime_dye`, `iron_nugget`
- **Alpine navigator** × 1 — `compass`, `copper_ingot`, `glass`
- **Alpine street lamp** × 2 — `·I· / NGN / ·I·` where I = `iron_ingot`, N = `iron_nugget`, G = `glowstone`
- **Anemometer** × 1 — `W·W / ·R· / ·I·` where W = `white_dye`, R = `redstone`, I = `iron_ingot`
- **Auto-belay** × 1 — `iron_ingot`, `redstone`, `string`, `string`
- **Automatic run gate** × 2 — `IRI / I·I` where I = `iron_ingot`, R = `redstone`
- **Avalanche charge** × 2 — `S· / TR` where S = `string`, T = `tnt`, R = `red_dye`
- **Avalanche exploder** × 1 — `RTR / IPI / ·I·` where R = `redstone`, T = `tnt`, I = `iron_ingot`, P = `piston`
- **Avalanche Probe** × 1 — `stick`, `stick`, `iron_nugget`, `red_dye`
- **Avalanche Shovel** × 1 — `·I / I· / S·` where I = `iron_ingot`, S = `stick`
- **Avalanche Transceiver** × 1 — `·O· / IRI / ·C·` where O = `orange_dye`, I = `iron_ingot`, R = `redstone`, C = `compass`
- **Baggy Trousers** × 1 — `XYX / X·X / X·X` where X = `#wool`, Y = `leather`
- **Biathlon rifle** × 1 — `··I / ·IP / P··` where I = `iron_ingot`, P = `spruce_planks`
- **Biathlon target** × 1 — `WBW / IBI` where W = `white_dye`, B = `black_concrete`, I = `iron_ingot`
- **Blue Giant Slalom Gate** × 2 — `stick`, `stick`, `stick`, `stick`, `blue_wool`
- **Blue run stake** × 4 — `D / S / S` where D = `blue_dye`, S = `stick`
- **Blue Slalom Pole** × 2 — `stick`, `stick`, `blue_wool`
- **Boarding Mat** × 6 — `WWW / SRS` where W = `black_wool`, S = `stone`, R = `redstone`
- **Bobble Hat** × 1 — `XYX / X·X` where X = `#wool`, Y = `leather`
- **Boundary rope** × 4 — `string`, `string`, `stick`, `orange_dye`
- **Brazier** × 1 — `ICI / ·I·` where I = `iron_ingot`, C = `campfire`
- **Bullwheel** × 1 — `III / IPI / IRI` where I = `iron_ingot`, P = `piston`, R = `redstone_block`
- **Carving board** × 1 — `spruce_planks`, `spruce_planks`, `leather`, `copper_ingot`
- **Chalet cladding** × 12 — `SSS / PPP` where S = `stripped_spruce_log`, P = `spruce_planks`
- **Chimney pot** × 2 — `S·S / S·S / SFS` where S = `stone_bricks`, F = `campfire`
- **Cleared Paving** × 4 — `stone_bricks`, `andesite`, `cobblestone`, `gravel`
- **Climbing Helmet and Headlamp** × 1 — `XYX / X·X` where X = `leather`, Y = `iron_ingot`
- **Climbing Hold** × 8 — `clay_ball`, `clay_ball`, `stone_button`
- **Climbing Shoes** × 1 — `leather`, `leather`, `rabbit_hide`
- **Coaster desk** × 1 — `ISI / ·R· / ·I·` where I = `iron_ingot`, S = `glass_pane`, R = `redstone`
- **Competition board** × 1 — `PPP / PGP / S·S` where P = `spruce_planks`, G = `gold_ingot`, S = `stick`
- **Compression pylon head** × 2 — `·B· / III` where I = `iron_ingot`, B = `iron_bars`
- **Control Room Screens** × 1 — `GGG / IRI / III` where I = `iron_ingot`, G = `glass_pane`, R = `redstone_block`
- **Course setter** × 1 — `stick`, `amethyst_shard`, `redstone`
- **Crampon Boots** × 1 — `X·X / XYX` where X = `leather`, Y = `iron_ingot`
- **Deck chair** × 2 — `W·· / SWS / S·S` where W = `#wool`, S = `stick`
- **Direction Board** × 2 — `stick`, `stick`, `#planks`, `black_dye`
- **Distance marker** × 4 — `WB / I·` where W = `white_dye`, B = `blue_dye`, I = `iron_ingot`
- **Downhill Bike** × 1 — `O·L / III / SLS` where O = `orange_dye`, L = `leather`, I = `iron_ingot`, S = `iron_nugget`
- **Drive unit** × 1 — `IRI / PDP / III` where I = `iron_ingot`, R = `redstone_block`, P = `piston`, D = `iron_block`
- **Electric cabinet** × 1 — `IRI / ICI / IRI` where I = `iron_ingot`, R = `redstone`, C = `comparator`
- **Electric Mountain Bike** × 1 — Downhill Bike, `redstone_block`, `copper_ingot`
- **Evacuation Sled** × 1 — Spruce sled, `orange_dye`, `white_wool`
- **Expedition Down Jacket** × 1 — `X·X / XYX / XXX` where X = `leather`, Y = `iron_ingot`
- **Finish arch** × 1 — `clock`, `red_dye`, `stone`
- **First aid station** × 1 — `golden_apple`, `red_dye`, `iron_ingot`
- **Freestyle Skis** × 1 — All-Mountain Piste Skis, `lime_dye`, `slime_ball`
- **Freestyle Snowboard** × 1 — Carving board, `lime_dye`, `slime_ball`
- **Garage rail** × 6 — `III / ·C·` where I = `iron_ingot`, C = `iron_chain`
- **Giant Slalom Skis** × 1 — All-Mountain Piste Skis, `pink_dye`, `iron_ingot`
- **Groomed snow** × 4 — `snow_block`, `snow_block`, `iron_nugget`
- **Groomed Snow Layer** × 6 — `CCC` where C = Groomed snow
- **Guide Wheels** × 1 — `III / PBP / III` where I = `iron_ingot`, P = `piston`, B = `iron_block`
- **Harness and Rope** × 1 — `string`, `string`, `string`, `iron_ingot`, `leather`
- **Haul Cable** × 1 — `CCC / CSC / CCC` where C = `iron_chain`, S = `slime_ball`
- **Helicopter** × 1 — `III / GBR / IMI` where I = `iron_ingot`, G = `glass`, B = `iron_block`, R = `red_dye`, M = `minecart`
- **Helipad** × 1 — `YYY / YRY / YYY` where Y = `yellow_concrete`, R = `redstone_lamp`
- **Hiking Boots** × 1 — `leather_boots`, `leather`, `string`
- **Ice axes** × 1 — `iron_pickaxe`, `leather`, `stick`
- **Icicles** × 6 — `III / ·I·` where I = `ice`
- **Icy In-run** × 6 — `PPP` where P = `packed_ice`
- **Inclined pylon tube** × 3 — `I·· / ·I· / ··I` where I = Pylon tube
- **Information post** × 1 — `copper_ingot`, `redstone`, `compass`
- **Jerrycan** × 1 — `bucket`, `coal`, `coal`, `coal`
- **Lauze roof** × 8 — `T·· / PT· / PPT` where T = `cobbled_deepslate`, P = `spruce_planks`
- **Lauze roof slab** × 6 — `TTT / PPP` where T = `cobbled_deepslate`, P = `spruce_planks`
- **Life Jacket** × 1 — `O·O / OSO / OOO` where O = `orange_wool`, S = `string`
- **Lift Control Desk** × 1 — `GLG / IRI / III` where G = `glass_pane`, L = `lever`, I = `iron_ingot`, R = `redstone`
- **Lift Gate** × 1 — `III / ·R· / I·I` where I = `iron_ingot`, R = `redstone`
- **Lift Toolbox** × 1 — `N·N / IRI / III` where N = `iron_nugget`, I = `iron_ingot`, R = `red_dye`
- **Light beacon** × 2 — `O / G / I` where O = `orange_dye`, G = `glowstone_dust`, I = `iron_ingot`
- **Maintenance stairs** × 8 — `B·· / BB· / IBB` where B = `iron_bars`, I = `iron_ingot`
- **Maintenance Truck** × 1 — `YCG / III / M·M` where Y = `yellow_dye`, C = `chest`, G = `glass_pane`, I = `iron_block`, M = `minecart`
- **Metal railing** × 8 — `III / B·B` where I = `iron_ingot`, B = `iron_bars`
- **Metal walkway** × 8 — `BBB / I·I` where B = `iron_bars`, I = `iron_ingot`
- **Mountain bench** × 2 — `··P / PPP / S·S` where P = `spruce_planks`, S = `stick`
- **Mountain Pass** × 1 — `paper`, `compass`, `snowball`
- **Mountain Phone** × 1 — `IGI / IRI / ICI` where I = `iron_nugget`, G = `glass_pane`, R = `redstone`, C = `compass`
- **Mountaineering Bib** × 1 — `XYX / X·X / X·X` where X = `leather`, Y = `iron_ingot`
- **Natural Slide** × 4 — `prismarine_shard`, `smooth_stone`, `slime_ball`
- **Night marker** × 1 — `lantern`, `copper_ingot`, `snowball`
- **Nordic Skis** × 1 — `birch_planks`, `birch_planks`, `stick`, `stick`, `string`
- **Ornate railing** × 6 — `PSP / S·S` where P = `stripped_spruce_log`, S = `stick`
- **Oxygen Mask** × 1 — `LGL / LCL` where L = `leather`, G = `glass_pane`, C = `copper_ingot`
- **Paraglider** × 1 — `OWB / SSS / ·L·` where O = `orange_wool`, W = `white_wool`, B = `light_blue_wool`, S = `string`, L = `leather`
- **Parasol** × 1 — `WRW / ·S· / ·S·` where W = `white_wool`, R = `red_wool`, S = `stick`
- **Piste Marker** × 4 — `stick`, `stick`, `white_dye`, `blue_dye`
- **Piste Performance Skis** × 1 — All-Mountain Piste Skis, `blue_dye`, `iron_nugget`
- **Powder board** × 1 — Carving board, `purple_dye`, `feather`
- **Powder skis** × 1 — All-Mountain Piste Skis, `purple_dye`, `feather`
- **Protection mattress** × 4 — `WWW / WDW` where W = `#wool`, D = `red_dye`
- **Pylon Head** × 4 — `III / ·B·` where I = `iron_ingot`, B = `iron_bars`
- **Pylon tube** × 16 — `I·I / I·I / I·I` where I = `iron_ingot`
- **Quad** × 1 — `L·S / III / M·M` where L = `lever`, S = `saddle`, I = `iron_ingot`, M = `minecart`
- **Queue barrier** × 6 — `IRI / I·I` where I = `iron_ingot`, R = `red_wool`
- **Red Giant Slalom Gate** × 2 — `stick`, `stick`, `stick`, `stick`, `red_wool`
- **Red run stake** × 4 — `D / S / S` where D = `red_dye`, S = `stick`
- **Red Slalom Pole** × 2 — `stick`, `stick`, `red_wool`
- **Rescue Snowmobile** × 1 — Snowmobile, `yellow_dye`, `white_wool`, `red_dye`
- **Resort Plan** × 1 — `map`, `snowball`, `red_dye`
- **Resort Shuttle** × 1 — `GGG / WIW / M·M` where W = `white_dye`, I = `iron_block`, G = `glass_pane`, M = `minecart`
- **Rider Hoodie** × 1 — `X·X / XYX / XXX` where X = `#wool`, Y = `leather`
- **Roller assembly** × 2 — `ISI / KKK` where I = `iron_ingot`, S = `iron_bars`, K = `dried_kelp`
- **Safety Net** × 6 — `string`, `string`, `string`, `stick`, `stick`
- **Savoyard balcony** × 6 — `LLL / PPP / P·P` where L = `stripped_spruce_log`, P = `spruce_planks`
- **Shop sign** × 2 — `III / PPP` where I = `iron_chain`, P = `spruce_planks`
- **Sign workshop** × 1 — `crafting_table`, `spruce_sign`, `ink_sac`
- **Ski Boots** × 1 — `X·X / XYX` where X = `leather`, Y = `blue_wool`
- **Ski Helmet and Goggles** × 1 — `XYX / X·X` where X = `leather`, Y = `blue_wool`
- **Ski Jacket** × 1 — `X·X / XYX / XXX` where X = `leather`, Y = `blue_wool`
- **Ski Jumping Skis** × 1 — All-Mountain Piste Skis, `light_blue_dye`, `spruce_planks`
- **Ski locker** × 4 — `III / ICI / III` where I = `iron_ingot`, C = `ender_chest`
- **Ski Pass** × 1 — `paper`, `blue_dye`, `iron_nugget`
- **Ski rack** × 1 — `SSS / S·S / PPP` where S = `stick`, P = `spruce_planks`
- **Ski Trousers** × 1 — `XYX / X·X / X·X` where X = `leather`, Y = `blue_wool`
- **Slalom board** × 1 — Carving board, `red_dye`, `iron_nugget`
- **Slalom fence** × 4 — `spruce_fence`, `red_dye`, `snowball`
- **Slalom skis** × 1 — All-Mountain Piste Skis, `red_dye`, `iron_nugget`
- **Snow Groomer** × 1 — `GRG / III / BPB` where G = `glass_pane`, R = `red_dye`, I = `iron_block`, B = `minecart`, P = `piston`
- **Snow gun** × 1 — `IFI / IBI / RIR` where I = `iron_ingot`, F = `snow_block`, B = `water_bucket`, R = `redstone`
- **Snow lance** × 1 — `·F· / ·I· / RBR` where I = `iron_ingot`, F = `snow_block`, B = `water_bucket`, R = `redstone`
- **Snowboard Boots** × 1 — `X·X / XYX` where X = `#wool`, Y = `leather`
- **Snowmobile** × 1 — `R·G / IFI / SCS` where R = `red_dye`, G = `glass_pane`, I = `iron_ingot`, F = `furnace`, S = All-Mountain Piste Skis, C = `chest`
- **Snowpark Rail** × 4 — `III / Y·Y` where I = `iron_ingot`, Y = `yellow_dye`
- **Snowplough** × 1 — `ODG / III / M·M` where O = `orange_dye`, D = `iron_door`, G = `glass_pane`, I = `iron_block`, M = `minecart`
- **Snowy Roof** × 4 — `S·· / PS· / PPS` where S = `snow_block`, P = `#planks`
- **Snowy Roof Slab** × 6 — `SSS / PPP` where S = `snow_block`, P = `#planks`
- **Snowy Slate Roof** × 4 — `S·· / PS· / PPS` where S = `snow_block`, P = `deepslate_tiles`
- **Snowy Slate Slab** × 6 — `SSS / PPP` where S = `snow_block`, P = `deepslate_tiles`
- **Snowy Tile Roof** × 4 — `S·· / PS· / PPS` where S = `snow_block`, P = `bricks`
- **Snowy Tile Slab** × 6 — `SSS / PPP` where S = `snow_block`, P = `bricks`
- **Speed pad** × 1 — `powered_rail`, `snowball`, `redstone`
- **Speed Skis** × 1 — All-Mountain Piste Skis, `yellow_dye`, `iron_ingot`
- **Spruce sled** × 1 — `spruce_slab`, `spruce_slab`, `iron_ingot`, `iron_ingot`
- **Start arch** × 1 — `clock`, `lime_dye`, `stone`
- **Tension unit** × 1 — `IPI / I·I / IBI` where I = `iron_ingot`, P = `piston`, B = `iron_block`
- **Terrace table** × 2 — `PPP / S·S` where P = `spruce_planks`, S = `stick`
- **Ticket Machine** × 1 — `III / GRG / IPI` where I = `iron_ingot`, G = `glass_pane`, R = `redstone`, P = `paper`
- **Touring Skis (Skins)** × 1 — All-Mountain Piste Skis, `leather`, `string`
- **Warning sign** × 4 — `·Y· / YBY / ·I·` where Y = `yellow_dye`, B = `black_dye`, I = `iron_ingot`
- **Waste bin** × 2 — `I·I / IGI / III` where I = `iron_nugget`, G = `green_dye`
- **Wetsuit Boots** × 1 — `X·X / XYX` where X = `dried_kelp`, Y = `slime_ball`
- **Wetsuit Jacket** × 1 — `X·X / XYX / XXX` where X = `dried_kelp`, Y = `slime_ball`
- **Wetsuit Trousers** × 1 — `XYX / X·X / X·X` where X = `dried_kelp`, Y = `slime_ball`
- **White Water Helmet** × 1 — `XYX / X·X` where X = `dried_kelp`, Y = `slime_ball`
- **Whitewater raft** × 1 — `spruce_boat`, `leather`, `string`
- **Winch Groomer** × 1 — Snow Groomer, `iron_chain`, `iron_chain`, `piston`
- **Windsock** × 1 — `RWR / I··` where R = `red_wool`, W = `white_wool`, I = `iron_ingot`
- **Wingsuit and Parachute** × 1 — `yellow_wool`, `yellow_wool`, `leather`, `leather`, `phantom_membrane`
- **Wooden shutters** × 4 — `PGP / PGP` where P = `spruce_planks`, G = `green_dye`
