# BedClub

**BedClub** — a lightweight Minecraft **1.8.9 Forge** client with a real
**Liquid Glass** menu (transparent smoke-grey glass, white text, white specular
highlights; the ice-blue accent lives only in the Interface HUD).
The glass is not a flat tint: every menu and HUD panel runs a **real
backdrop-blur + refraction shader** ported from
[`Jacquesqwq/LiquidGlassShader`](https://github.com/Jacquesqwq/LiquidGlassShader)
(MIT, built for legacy Minecraft 1.8.9 / OpenGL 1.2 shaders), so the world
behind the panels is blurred, refracted near the rims, split into subtle
chromatic dispersion and lit with a fresnel rim and directional edge glow.
If a device cannot compile the shaders or render to FBOs, the renderer falls
back to smooth translucent gradient glass automatically.
It is a standalone project: the autosaving config system, the two AutoClickers, ESP,
BedESP and the fonts come from [CrossSine](https://github.com/shxp3/CrossSine); the
Liquid Glass menu, Interface HUD and TNT Timer are built for BedClub. The vanilla
Minecraft main menu is kept.

## Features

- **Liquid Glass menu** — larger rounded, transparent neutral glass columns
  (`Combat`, `Render`, `Configs`) placed side by side at the top-center of the screen.
  They are already tall by default (filling the available vertical space) so empty
  glass room remains for other modules and settings. Each pane is real liquid glass:
  the live world framebuffer is captured, blurred at half resolution through a
  separable Gaussian FBO ping-pong, then sampled through a rounded-rect refraction
  shader with fresnel rim, chromatic dispersion, adaptive neutral tint, micro grain
  and directional rim glow. Every rim and outline is built from GL_QUADS geometry
  (never GL_LINE primitives, which break apart on mobile GL4ES/MobileGlues), so the
  white rims are continuous all the way around. All menu text is white and there is
  no coloured accent. Animations are spring-driven and fully reworked: the window
  rises with a back-out overshoot, columns cascade up one after another, the search
  bar drops in from above, toggles/switches/chips bounce on springs, expansion and
  sliders use spring motion, root scrolling is spring-smoothed and the About window
  pops in with a scale overshoot. Each module row expands inline to show its settings
  (switches, sliders, mode chips), columns can be dragged by their header and scrolled,
  a glass search bar sits below the columns (`Ctrl+F`) and a glass info button sits in
  the bottom-right corner. Default key: **Right Shift**. The glass shader/FBO code is
  ported from [`Jacquesqwq/LiquidGlassShader`](https://github.com/Jacquesqwq/LiquidGlassShader)
  (MIT, see `THIRD_PARTY_NOTICES.md`); the drawing helpers, layout and animations are
  BedClub Java/OpenGL code built on GL_QUADS.
- **Two AutoClickers** (ported from [CrossSine](https://github.com/shxp3/CrossSine)):
  - `AutoClicker Left` — left mouse button, modes Normal / Jitter / Butterfly / Dynamic,
    1–40 CPS, Sword Only, Jitter Rotate.
  - `AutoClicker Right` — right mouse button (blocks/items), same delay modes, Blocks Only.
- **ESP** (ported from CrossSine): Box, OtherBox, 2D, Real2D, CSGO, CSGO-Old, Outline,
  HealthLine; health / held item / name toggles, Color Mode (Theme / Name / Armor / Custom),
  color palette with Theme (white) / White / Red / Green / Cyan / Health / Rainbow and range.
- **BedESP** (ported from CrossSine's BedESP): white glass boxes around beds within
  range (range, outline width, fill toggle).
- **Interface** — HUD reworked in the style of CrossSine's Interface, keeping the
  ice-blue main colour (the only place the blue accent is used) and drawing every
  panel with the same real liquid glass shader (ice-blue tinted backdrop blur +
  refraction, dispersion, fresnel rim, rim glow, quad-built rims). The HUD hides
  itself whenever any screen or menu is open. Enabled by default; toggles:
  - `Dynamic Island` — top-centre glass pill `BedClub | player | server | fps`, which
    spring-morphs into a target HUD (name + animated health bar) while attacking and
    drops in from above on enable.
  - `Target HUD` — show the attacked target inside the Dynamic Island.
  - `ArrayList` / `Values` — right-side glass module pills sorted by width, sliding
    in/out with back-out pop and spring re-ordering, ice-blue accent strip and active
    mode value.
  - `Coordinates` / `FPS` — glass coordinate pill under the island and FPS readout.
  - `Hotbar Bars` / `Hotbar Bars Text` — glass health (red) and hunger (orange) bars
    plus an armor bar (ice-blue) above the hotbar, with spring-filled values, a delayed
    400 ms ghost damage tail, slide/fade reveal and tiny SF labels; the vanilla health
    / armor / food / air / mount / XP overlays are replaced.
- **TNT Timer** — original BedClub module: white boxes around primed TNT entities
  and a live `TNT 2.4s` fuse countdown in a neutral glass pill above each one, turning
  red and flashing under 1.5 seconds (range, box, fill, timer toggles).
- **Autosaving configs** — every module or setting change marks the config dirty; pending
  changes are saved automatically every 5 seconds and flushed when the menu closes or the
  game shuts down. The Configs tab lets you create and switch named configs.
- **Fonts from CrossSine** — SF / SF SemiBold (interface text, Cyrillic support) and
  Urbanist Bold / SemiBold (logo and headings).

That is the whole module list: **AutoClicker Left**, **AutoClicker Right**, **ESP**,
**BedESP**, **Interface**, **TNT Timer**.

## Configs

Stored in `.minecraft/config/bedclub.properties` (active config id) and
`.minecraft/config/bedclub/config-N.properties` (module states and settings).

## Build

Requirements: JDK 8 (the project uses ForgeGradle 2.1 for Minecraft 1.8.9).

```bash
./gradlew build
```

The mod jar is written to `build/libs/BedClub-1.0.0.jar`.

### GitHub Actions

Pushing to the repository runs `.github/workflows/build.yml`, which builds the mod on
JDK 8 and uploads the jar as the workflow artifact **`bedclub-jar`**
(Actions → latest run → Artifacts). It can also be started manually with
*Run workflow* (`workflow_dispatch`).

## License

BedClub is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).

Third-party notices, including the MIT license of `Jacquesqwq/LiquidGlassShader`, are
in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
It includes code and fonts ported from [CrossSine](https://github.com/shxp3/CrossSine) (GPLv3).
See [CREDITS.md](CREDITS.md).
