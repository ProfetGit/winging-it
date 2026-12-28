# Winging It — PRD

Status: draft (2026-12-24). Mod id `wingingit`, package `io.github.profetgit.wingingit`. Tracker: `STATUS.md`.
**Stale since 2026-12-26: the wind was removed (1.0.5). Flight is skim, then look up to soar, plus campfires; see `DECISIONS.md`.**
Art study so far: `media/Glider/` (November 2026).

## 1. Summary
**Promise:** jump off a cliff with a wool glider and stay up by reading the wind: cliffs, hot ground and campfires push
you higher, and you can see where.

**The moment (5 s, muted):** a player runs off a ridge, the glider snaps open, the body swings under it; pale wind
lines stream up the cliff face, the player leans into them, rises past the crest and the whole valley opens up.

**Edge:** Paragliders (39.6M downloads), Hang Glider (9.4M) and Gliders (1.7M on Modrinth) slow your fall, and some add
a boost over fire. None was found with wind that follows the terrain and that you can see. Vanilla's elytra is End-only,
fast and needs rockets; this is a day-two item, slow, and needs skill instead of fuel.

**Platform:** Minecraft 26.3 Fabric first; 26.4.1, 1.21.1 and 1.20.1 before 1.0 ships (M7). Client and server both
need the mod (new item, new flight state).

## 3. Decisions
| Topic | Choice | Date |
|---|---|---|
| Direction | Ride the wind: weighty glider plus visible ridge lift and warm-air columns | 2026-12-24 |
| Opening | Glider in the hand, press jump in mid-air; no new key | 2026-12-24 |
| Look | M1 flies a stand-in (November patched wool); then four new looks, the user picks | 2026-12-24 |
| Name | Winging It (store title "Winging It: Gliders") | 2026-12-24 |
| Earlier art notes | Wool, cozy and immersive, custom Aseprite textures, the user's skin in previews; no triangle shape, few sticks, underside not repainted lighter | 2026-11-27 |

My calls, open to veto:
- Flying never hurts you: a landing under an open glider costs no hearts, a wall means a bounce and a folded glider.
- The glider never breaks. Worn out, it is "torn": it can't be opened until mended with wool. It never tears in the air.
- Both hands are on the bar: no attacking, placing or eating while flying. Sneak lets go.
- The view leans a little into a turn and goes round with a barrel roll (setting "View leans in turns", 0 turns it off); the glider and the body do so fully.
- One glider in 1.0, dyeable in the 16 colours. No tiers, no speed upgrades: skill is the upgrade.
- Slower than the elytra on purpose, so the elytra stays worth the End trip.
- No storms that punish: thunder means stronger, gustier wind, never a lightning strike on the player.
- No stamina bar and no gauge on screen. The wind lines, the cloth and the sound tell you everything.
- The wind lines show only while you hold a glider, so other players' worlds stay as quiet as today.

## 4. Pillars
1. **You can read the air.** A new player finds lift and climbs at least 40 blocks above the launch point within
   3 minutes, untold. Measured: the user's M1 feel check, and scene `ridge` for the numbers.
2. **It has weight.** The glider opens in 0.25 s, the body swings under it and settles within 1.5 s, every turn banks.
   Measured: per-frame probe in scene `open` and `wb img flicker` clean.
3. **Skill beats fuel.** In a mountain biome a skilled flight covers 1,000 blocks with no landing; over flat ground with
   no lift a launch from 60 blocks up covers about 480. Measured: scenes `ridge` and `glide`.
4. **Nothing is lost.** No path deletes the glider except the ones that delete any item (lava, void, despawn).
   Measured: unit test on wear, scene `torn`.

## 5. Features (1.0)

### 5.1 Glider item
- Recipe: 3 wool on top (any colours), string, stick, string below that, stick at the bottom centre. Day-one materials.
- Mixed wool gives the cream glider; dyes recolour it like leather armour; a water cauldron washes it.
- Stack size 1, 480 wear points (guess, tune at M5), 1 point per 2 s of flight. Unbreaking and Mending apply.
- Wear is counted in the air and applied down to 1 point at most; at 1 it is torn after that flight ends.
- Torn: the icon and model show a rip, the tooltip says "Mend with wool", jump gives a cloth-flap sound and no opening.
- Mend: 1 wool in an anvil restores a quarter; two gliders combine as vanilla.
- In the hand on the ground it is a rolled bundle, not an open wing, so it never blocks the view.
- Works in item frames, on armour stands, in bundles and shulker boxes like any tool. Dispensers drop it.
- Drops on death like any item. Creative tab: tools. The recipe unlocks when the player first picks up wool.

### 5.2 Opening and closing
- Opens on a fresh jump press while airborne, glider in either hand, and at least 2 blocks of air below, or lift at the
  feet. Holding jump from the ground never opens it, so bunny hopping is safe.
- Jumping over a campfire and pressing jump again opens it in the rising air: a take-off from flat ground.
- Opening takes 0.25 s; the fall is caught over the next 0.35 s (guess, tune at M1). Fall distance resets once caught.
- Not while: swimming, in lava, riding, climbing, levitating, sleeping, in creative flight, spectating, elytra flying.
- With an elytra on and a glider in the hand, the glider opens. Empty hand: the elytra as in vanilla.
- Closes on: sneak, landing, touching water or lava, mounting, teleport, dimension change, death, the item leaving the
  hand. Changing the hotbar slot lets go too; it can be reopened after 0.3 s.
- Closing in the air starts a normal fall with fall distance 0.
- Under a roof: the wing does not collide with blocks, the player does. The cloth folds up smoothly when the space above
  is less than 1 block, and flight goes on.

### 5.3 Flight
All numbers are guesses, tuned at the M1 feel check, live in `config/wingingit.json`.
| Value | Start |
|---|---|
| Cruise speed / sink | 10 blocks/s forward, 1.2 blocks/s down (8 to 1) |
| Slow flight | 6 blocks/s, 1.6 down |
| Stall | below 5 blocks/s the nose drops and speed comes back; no spin, no tumble |
| Dive | it goes where you look; 45 degrees down reaches about 35 blocks/s |
| Turn | half round in 1.7 s at cruise, 1.2 s leaning |
| Skim | within 5 blocks of land or water the wing loses 55% less |
| Barrel roll | jump in flight, 0.75 s, slips about 3 blocks to the leaning side |
| Pull-out | gives back about 70% of the height the dive spent, less from a very steep one |
| Turn | up to 75 degrees/s at cruise, slower when fast; bank up to 40 degrees |

- The glider steers toward where you look, limited by the turn rate, so a glance to the side does not yank you around.
- Look down or hold forward: dive. Look up: climb and spend speed. Back: flare (brake). Left and right: lean, for a
  tighter turn into lift.
- Flare within 3 blocks of the ground: the body swings forward, the feet touch, a short run-out.
- Wall hit above 8 blocks/s: thud, bounce, the glider folds. No damage.
- Slow Falling halves the sink. Speed and Jump Boost change nothing. Rockets do nothing.
- No position or speed changes while the game is paused or under `/tick freeze`.

### 5.4 The wind
- One wind per dimension: a direction and a strength (3 to 9 blocks/s), from the world's wind seed and the game time. It
  turns slowly (at most 90 degrees in 10 minutes) and never jumps, also after `/time set`.
- Rain: 1.3 times stronger. Thunder: 1.6 times and gusts (2 to 4 s, felt as a push and a cloth snap).
- The wind drifts you at a quarter of its strength. It never blows a player who is not gliding.
- Nether: no wind, warm air above lava. The End: steady wind, no warm air; island edges give ridge lift.

### 5.5 Lift
| Source | Where | Strength | Reaches |
|---|---|---|---|
| Ridge | in front of any slope or cliff the wind blows against | up to 5 blocks/s, by steepness and wind | 24 blocks over the crest |
| Warm air | columns 12 to 18 wide over sand, terracotta, bare stone, farmland, savanna and badlands; clear days, 2 h after sunrise to sunset | 4 blocks/s in the middle | 96 above ground, at most y 256 |
| Campfire | above a lit campfire | 5.5 blocks/s (4 was too weak to take off, M1) | 12, with hay under it 28 |
| Lava, magma, fire | above it | 4 blocks/s | 16, over lava lakes 40 |

- Behind a crest the air sinks 1 block/s: a reason to stay on the windy side. Never more, so it can't slam anyone.
- Lifts don't add up; the strongest one counts. Edges fade over 3 blocks, so there is no kick on entering.
- Player-built walls and towers count as slopes: a launch cliff at home can be built.
- Slope is read from the ground height at 5 spots up to 24 blocks upwind; trees are smoothed out by averaging.
- Ground not loaded yet counts as flat: no lift, no sink, no jolt when it loads.
- Warm-air columns stand in fixed places for about 8 minutes, fade in and out over 20 s, and lean downwind.
- A roof stops lift. Campfire lift needs open air between the fire and the player.
- Block lists are tags, so packs can add blocks: `wingingit:warm_ground`, `wingingit:hot`.

### 5.6 Seeing the wind
- Wind lines: a few hair-thin pixel-art threads that bend with the terrain and draw themselves, never dots. They run along the
  wind and tilt up where air rises, so a cliff in the wind visibly streams upward.
- Warm-air columns: slow turning strokes that rise, readable from 128 blocks away in daylight.
- Rising air is marked by direction and movement, not colour, so it works for colour-blind players.
- Lines appear within 48 blocks while a glider is in the hand or open; at most 12 at once along the land, plus 2 a fire and 4 a warm column (user, 2026-12-25).
- In lift the cloth fills and the wing tips flex up; in sinking air the cloth goes slack.
- Lines are lit so that they stay visible at night and under shader packs, and never turn black.

### 5.7 Body, cloth and camera
- Opening: arms up, cloth unrolls from the middle, snap at the end, the body swings forward and back, settles.
- Flying: the body hangs from the bar like a pendulum, legs trail and sway, the body leans into turns before the wing.
- Cloth: 3 panels per side that billow with speed, ripple at stall, snap flat in a dive.
- First person: both hands on the bar, the front edge of the wing at the top of the view, at most 15% of the screen.
- Camera: leans 30% of the bank in your own eyes, 16% from outside; a spring presses the eyes down in a swoop. Field of view widens by up to 16% in a dive and follows the vanilla FOV effects slider.
- Other players see the same thing, driven by the synced flight state and their movement.
- Motion runs on the game's frame time and is interruptible: closing halfway through opening folds from there.

### 5.8 Sounds
- Vanilla first: wool and leather for opening and closing, the elytra wind loop, quieter, for speed.
- Climbing adds a soft rising tone, sinking lowers it. This lets a player circle in lift by ear.
- Player sound slider, subtitles for opening, folding and the bounce. Others hear opening and folding within 16 blocks.

### 5.9 Learning it
- Picking up the glider shows the vanilla-style hint once: "Jump in mid-air to open".
- Advancements, vanilla look: "Winging It" (first flight), "Free Lift" (climb 40 blocks in one flight), "No Rockets
  Needed" (1,000 blocks without landing).
- A flight longer than 200 blocks shows its distance and highest point above the hotbar once, on landing.

### 5.10 Settings
- In-game screen with live previews: wind lines (off, few, normal), hint, landing message, view widening, cloth in view.
- Server side: flight speed, lift strength, wear on or off. The server's values win and are sent on join.

## 6. Controls
| Input | Context | Action |
|---|---|---|
| Jump (fresh press) | airborne, glider in the hand | open |
| Look | flying | steer, dive, climb |
| Forward / Back | flying | dive / flare |
| Left / Right | flying | lean |
| Sneak | flying | let go |

No new keys. Works on a controller through the vanilla actions.

## 7. Multiplayer and security
- The player's own client flies, as vanilla does for elytra. The server keeps the "is gliding" state: it checks the item,
  the air below and the closing rules, and tells everyone nearby, including players who arrive later.
- Vanilla kicks players who don't fall for about 4 seconds. While the server says "gliding", that timer stays at zero.
- The server ends a glide that climbs faster than 8 blocks/s for 2 s, or where no lift can exist (Nether roof, no slope,
  no heat); it closes the glider and never teleports the player.
- Wind comes from a per-world seed sent on join, so every player sees and feels the same wind without constant traffic.
- PvP: a hit of 4 hearts or more folds the glider; it can be reopened after 1 s. The wind never touches other players.
- Lag: opening is shown at once; if the server refuses, the glider folds and the item is unchanged.

## 8. Data and persistence
- On the item: wear, colour, name, enchantments (vanilla components). Nothing else.
- On the world: the wind seed. On the player: whether the hint was shown, the current flight's distance.
- Leaving mid-flight: on rejoin the player is falling with fall distance 0 and can open again; 3 s without fall damage.
- Removing the mod: gliders vanish as unknown items do, the world loads, nothing placed in the world remains.
- Config carries a version number; unknown or missing values fall back to the defaults.

## 9. Compatibility
| Mod | Expected | Checked by | Milestone |
|---|---|---|---|
| Sodium, Iris + Complementary | wing, lines and cloth lit correctly, visible in both hands views | every scene; one shader sheet | M1, M6 |
| Fresh Animations Player, EMF | arms on the bar, legs hang; no jump or fall pose underneath | scene `open --addon fa` | M4 |
| Punchy, Punchy Moves | first-person hands are ours while flying, theirs after | sheet in first person | M4 |
| Skin Layers 3D | sleeves follow the arms | sheet | M4 |
| Distant Horizons | no lift from far fake ground, lines not hidden | sheet | M6 |
| Hot Air Balloons | both winds differ in 1.0; stated on the page, shared later | read | M6 |
| Profet's Backpack | backpack visible, does not clip the bar | sheet | M6 |
| Controlify | all actions work | the user's try | M6 |
| Better Combat, Shoulder Surfing | no swing while flying; steering follows the look direction | listed as untested | roadmap |

## 10. Performance
- Wind and lift for one flying player: 0.05 ms per client tick at most; 5 ground-height reads and one column lookup.
- Wind lines: 0.15 ms per frame at 60 lines; ground reads for lines spread over ticks, at most 40 per tick.
- Server: 0.02 ms per flying player per tick; checked with 50 simulated flyers.
- Holding no glider: no wind work at all on the client.
- Measured in scene `perf` (exclusive job), and by a unit benchmark for the lift maths.

## 11. Technical design
- Scaffold: `tools/Studio/new_mod.py` (Stonecutter, 26.3 Fabric). Closest mods: `HotAirBalloons` (wind, wind-line art,
  dedicated-server test), `Dragon` (momentum flight), `FinishingTouches` and `SnappyBlocks` (springs, live tuning).
- `flight/GlidePhysics`, `wind/Wind`, `wind/Lift`: plain Java with no Minecraft types beyond a height lookup, so unit
  tests cover them and every version shares them.
- Vanilla's glide flag is not used. In 26.3 it accepts an item in its own equipment slot only
  (`LivingEntity.canGlideUsing`), brings the flat elytra pose with a small hitbox, wall damage and rockets.
- Mixins: `LivingEntity.travel` (own movement while gliding), `LocalPlayer.aiStep` beside the
  `tryToStartFallFlying` call (opening), `ServerGamePacketListenerImpl` where `clientIsFloating` is set (kick timer),
  the player model's `setupAnim` and renderer `setupRotations` (pose and swing), first-person hands.
- Packets: open/close request (client to server), glide state (server to nearby), wind seed and settings (on join).
- Ground height on the client: `MOTION_BLOCKING`, which vanilla sends to clients (`Heightmap.Usage.CLIENT`); the server
  uses the same map, so both agree.
- State held per level and cleared on disconnect and server stop, no lasting static state between worlds.
- Tuning: `Config` with file re-read while running (SnappyBlocks pattern), hot swap on.
- Checked in the 26.3 source on 2026-12-24.

## 12. Risks and spikes
| Risk | Spike | Milestone | Fallback |
|---|---|---|---|
| Players can't see or find ridge lift | wind lines on real mountains, user flies untold | M1 | lift only from fires, lava and warm-air columns |
| Ridge lift is jerky over blocky terrain | probe of lift along a flight, change per tick capped | M1 | wider averaging, then the fallback above |
| The flight feels like a slow elytra | feel check on weight, turn and flare | M1 | tune live; body swing earlier |
| Kicked for floating on a server | two-client server run, allow-flight off, 60 s climb | M1 | invisible carrier entity |
| Another look rejection | four looks that differ in kind, before any rigging | M2 | second round with the user's notes |
| Arms and body clash with animation mods | FA and Punchy sheet | M4 | yield first person to them |

## 13. Milestones
Each milestone: build green, version bump, installed in the Fabric 26.3 profile, committed.

| | Milestone | Exit check |
|---|---|---|
| M0 | Scaffold | builds; `mt.py WingingIt quick` boots and passes |
| M1 | Spike: fly the ridge. Stand-in wool model, open and close, flight, wind, ridge and campfire lift, first wind lines, simple arms-up pose | unit tests: glide 8 to 1 within 10%, dive and pull-out never gain height; scene `glide`: 60-block launch covers 430 to 530 blocks, no damage on landing; scene `ridge`: climbs at least 40 blocks on the windy side, lift changes at most 0.3 blocks/s per tick; scene `campfire`: take-off from flat ground; `mp.py`: 60 s climb with allow-flight off, not kicked, second player sees the glider; feel check |
| M2 | Look: four gliders on the user's skin, one picked, then textured, item icon, rolled bundle, torn state | user picks on a sheet; z-fight, texel and palette checks clean; critic PASS |
| M3 | Full wind: warm-air columns, lava and fire, gusts, rain and thunder, night, Nether, End | scene `air`: each source reaches its listed height within 15%; scene `far`: a column is readable at 128 blocks (critic); user verdict on the clip |
| M4 | Body and cloth: swing, billow, flare, first person, sounds | scene `open` per-frame probe: swing settles within 1.5 s; `wb img flicker` clean; FA and Punchy sheets pass; user listens and flies |
| M5 | Survival: recipe, dyes, wear and mending, hint, advancements, settings screen | scene `torn`: never tears in the air, mends with wool; unit tests on wear; playtest of the first 10 minutes |
| M6 | Compatibility and performance | table in section 9 done; budgets in section 10 met in scene `perf` |
| M7 | 26.4.1, 1.21.1, 1.20.1, then release prep | `release.py test WingingIt` green on every target; page, icon and clips approved |

**Stop/go after M1:** go if the user, without being told where the lift is, climbs 40 blocks above the launch point within
3 minutes and says the flight feels good or needs numbers only. If lift can't be found after two rounds of better wind
lines, drop ridge lift and use the fallback in section 12. If the flight itself still feels wrong after three tuning
rounds, stop and rethink.

```
Feel check (M1, about 3 minutes, the play client puts you on a mountain):
1. Hold the glider, run off the edge, press jump in the air. Does it catch you with weight?
2. Fly around. Can you tell where the air goes up, without being told?
3. Try to get higher than where you started.
4. Dive, pull up, then flare to land. Does speed feel earned?
5. Stand by the campfire, jump over it and press jump again.
Judge: weight, turning, how clear the wind is. The glider's look is a stand-in; skip it.
Tunables: speed, sink, turn, lift, lines in config/wingingit.json, changed while you fly.
```

## 14. Release
- CurseForge only, title "Winging It: Gliders". Name checked by web search on 2026-12-24: no Minecraft mod called
  "Winging It" found; "Wing It!" exists for Beta 1.7.3. Check the CurseForge page address again before any art.
- House page layout, Ko-fi, BisectHosting, a line that an AI assistant helped, 60 fps clips. Hero clip: the ridge climb.
- Licence and credit as the other mods (Profet, not MIT).

## 15. Roadmap
- 1.1: one shared wind with Hot Air Balloons; banner patterns on the cloth; parrots circling in warm air.
- 1.2: NeoForge and Forge if players ask; Better Combat and Shoulder Surfing checks.
- Later: two-player glider, gliders found in mountain villages, race rings.

## 16. Cut
- Stamina, tiers and netherite gliders, rockets, bombs or shooting from the air: against "skill beats fuel".
- Lightning strikes on flyers, wind that pushes walking players or mobs: annoying, and a griefing risk.
- A height or speed gauge: the world shows it.
- Back slot or hotbar opening: declined on 2026-12-24.

## 17. Prior art
Checked 2026-12-24 on the store pages.
| Mod | Downloads | What it does | Gap |
|---|---|---|---|
| Paragliders | 39.6M | handheld, updrafts over fire, optional stamina; 26.3 NeoForge | no terrain wind |
| Hang Glider / Open Glider | 9.4M / 9.2M | random sideways wind, two tiers; Hang Glider on 26.4.1 Fabric | wind is a nuisance, not a tool |
| Gliders | 1.7M (Modrinth) | tiers, updraft over fire, lightning risk; up to 1.21.1 | fire boost only |
| Reliable Gliders | 150K | simple, dyeable, updraft blocks; 26.3 | no wind |
| Paragliding Simulator | not checked | wind system and warm air, realistic | realism over charm; look closer before M3 |
| Soarin' | 3K | warm air for elytra, 1.20.1 | elytra only, old version |

Techniques may be learned from them; no code or art is copied.

## 18. Coverage
| Dimension | Answered in |
|---|---|
| Sides | 1, 7 |
| Multiplayer | 7 |
| Persistence | 8 |
| Data safety | 4, 5.1 |
| Uninstall | 8 |
| Updates | 8 |
| Config | 5.10, 11 |
| Performance | 10 |
| Compatibility | 9 |
| Versions | 1, 13 (M7) |
| Controls | 6 |
| Discoverability | 5.6, 5.9 |
| Accessibility | 5.6 (no colour cues), 5.7 (view lean can be off), 5.8 (subtitles) |
| Localisation | all text in language files; hint fits 50% longer text |
| Game modes | 5.2; adventure flies as survival; creative has no wear |
| Dimensions | 5.4, 5.5 |
| Command bypass | 5.2 (teleport closes), 5.4 (`/time set`); `/give` with colour and wear works through vanilla components |

## 19. Open questions
- Should the wind lines also show faintly without a glider in the hand? Default: no.
- Is 8 to 1 far enough on flat land? Default: yes, decided at the M1 feel check.
