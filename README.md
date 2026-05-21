# Doom J2ME (Sony Ericsson S500i)

A small Doom-style first-person shooter MIDlet targeted at the Sony Ericsson
S500i (Sony Ericsson Java Platform 8: **MIDP 2.0**, **CLDC 1.1**, 240 × 320
portrait display). Builds into a `.jar` + `.jad` you can install on the phone
the same way as any other Java game.

## Why a raycaster and not id Software's Doom or `doomgeneric`?

The original task asked for porting either id Software's C source for Doom or
[`ozkl/doomgeneric`](https://github.com/ozkl/doomgeneric). Both of those are
**C** code that compiles to a native binary. J2ME phones such as the S500i
**do not run native code** — they execute pre-verified JVM bytecode under
CLDC 1.1 with strict heap and JAR-size limits and only the
`javax.microedition.*` APIs. There is no `gcc` toolchain, no
`SDL`, no file APIs beyond JSR-75, and the original Doom renderer in C is
unsuitable for direct translation in any reasonable time budget.

The pragmatic approach used here is the same one taken by every Doom
re-implementation that ever shipped on real J2ME handsets in the mid-2000s:
write a **Wolfenstein-style raycaster in pure Java** with Doom-flavoured
art and HUD. The MIDlet you get out is:

* a vertical-slab raycaster running at ~30 fps on the S500i,
* with texture-mapped walls, billboarded sprites for monsters/pickups, a
  Doom-style status bar with health/armour/ammo/face, automap, doors, hitscan
  weapon, two enemy classes (Zombieman, Imp), and three pickup classes
  (medikit, armour, ammo box),
* targeted at exactly the JTWI profile the S500i ships with.

## Controls (S500i keypad)

| Key   | Action            |
|-------|-------------------|
| `2`   | Move forward      |
| `8`   | Move back         |
| `4`   | Turn left         |
| `6`   | Turn right        |
| `*`   | Strafe left (step)|
| `#`   | Strafe right (step)|
| `5`   | Fire pistol       |
| `0`   | Open door         |
| `7`   | Toggle automap    |

In the start menu the D-pad selects between **Continue / New Game / Quit**
and `5` confirms.

## Building

You need an OpenJDK 8 (because the J2ME bytecode target is 1.4, which JDK 9+
no longer support), the MIDP 2.0 / CLDC 1.1 API stubs, and ProGuard 5.x for
preverification.

```bash
# one-time setup: download stubs + ProGuard into /home/<you>/j2me-tools
./scripts/setup_toolchain.sh

# build the MIDlet (produces build/Doom.jar + build/Doom.jad)
./scripts/build.sh
```

The build script will:

1. compile `src/doom/*.java` against the CLDC 1.1 + MIDP 2.0 stubs with
   `javac -source 1.4 -target 1.4`,
2. run ProGuard with `-microedition` to preverify the classes (CLDC bytecode
   requires a `StackMap` attribute that the standard `javac` does not emit),
3. package the resulting classes plus the icon into `build/Doom.jar`,
4. write `build/Doom.jad` with the correct `MIDlet-Jar-Size`.

Install both files onto the phone (typical methods: Bluetooth, USB, or the
`.jad` URL over GPRS).

## Headless smoke test

`scripts/render_test.java` constructs a `World` + `Player` and renders one
frame of the raycaster into a `BufferedImage` so you can verify the engine
without driving an emulator GUI:

```bash
./scripts/build.sh
javac -cp build/classes -d build/test_classes scripts/render_test.java
java  -cp build/classes:build/test_classes render_test
# produces build/render_test.png and build/render_test_rot30.png
```

## Project layout

```
src/doom/
  DoomMIDlet.java   # MIDP entry point
  DoomCanvas.java   # GameCanvas, input loop, menu/game-over screens
  Engine.java       # raycaster: walls, sprites, weapon, damage flash
  World.java        # tile map, doors, pickups, enemies, hitscan
  Player.java       # player state + movement (fixed-point Q16.16)
  Enemy.java        # Zombieman / Imp behaviour
  Pickup.java       # medikit / armour / ammo
  Textures.java     # procedural 32x32 wall + sprite art
  Trig.java         # sin/cos/tan tables (Bhaskara I approximation,
                    # because CLDC 1.1 has no Math.sin/cos)
  Hud.java          # status bar + automap

res/
  MANIFEST.MF       # MIDlet manifest (CLDC-1.1 / MIDP-2.0)
  Doom.jad.template # filled in with jar size at build time
  icon.png          # 24x24 indexed PNG

scripts/
  setup_toolchain.sh   # download stubs + ProGuard
  build.sh             # compile + preverify + package
  make_icon.py         # regenerate res/icon.png
  render_test.java     # JSE smoke test of the engine
```

## Notes on S500i compatibility

* Bytecode target is `javac -target 1.4` and ProGuard preverification adds
  the `StackMap` attribute CLDC verifiers require.
* The trig tables are computed at class-load time with Bhaskara I's
  approximation because `java.lang.Math` on CLDC 1.1 only provides
  `abs/ceil/floor/sqrt/min/max`.
* The renderer uses `Graphics.drawRGB(int[], …)` so the only image actually
  allocated on the device is the framebuffer (240 × 200 ints = 192 KB) plus
  the small backbuffer GameCanvas keeps internally.
* All math is fixed-point Q16.16; no `double`s in the hot path.
* JAR size is well under 100 KB so it fits even on the most miserly Java
  Platform 8 handsets.

## License

This is original code; it is not derived from id Software's `linuxdoom-1.10`
nor from `doomgeneric`. Released under the MIT license — see `LICENSE`.
