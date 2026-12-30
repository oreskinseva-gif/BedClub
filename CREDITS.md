# Credits

- **CrossSine** (https://github.com/shxp3/CrossSine, GPL-3.0) — the autosaving config
  approach, AutoClicker delay profiles (Normal / Jitter / Butterfly / Dynamic), ESP and
  BedESP rendering, WorldToScreen projection, the Interface HUD layout (Dynamic Island,
  ArrayList, hotbar stat bars, target HUD), and the SF / SF SemiBold / Urbanist fonts.

## Liquid Glass

- **Jacquesqwq/LiquidGlassShader** (https://github.com/Jacquesqwq/LiquidGlassShader, MIT,
  Copyright (c) 2026 Jack) — the real Liquid Glass implementation used by BedClub.
  It is a purpose-built legacy Minecraft 1.8.9 / OpenGL 1.2 (GLSL 1.20) liquid glass
  shader. `src/main/java/com/bedclub/util/LiquidGlass.java` ports its backdrop blur
  pipeline and glass shader math:
  - half-resolution FBO ping-pong blur pass, and the glass draw call structure from
    `LiquidGlass.java`;
  - refraction `f(dist)`, fresnel, chromatic dispersion, adaptive tint, micro grain
    and optical edge from `liquidGlassV2Tinted.frag`;
  - directional rim glow from `liquidGlassV2Clear.frag`.

  The only adaptation is the shape distance function: the original superellipse SDF
  is replaced by a pixel-space rounded-rectangle SDF so panels keep their exact corner
  radius at any aspect ratio. The full MIT notice is in `THIRD_PARTY_NOTICES.md`.

  The same shader is used everywhere: menu columns, search bar, info button, About
  window, and every Interface HUD panel (Dynamic Island, coordinates pill, ArrayList
  pills, hotbar stat-bar plates). Menu panes are neutral white glass; HUD panels are
  ice-blue tinted. If shaders/FBOs are unavailable, `RenderUtil.drawGlass` falls back
  to translucent gradient glass automatically.

## BedClub code

All other code, UI and assets in BedClub are original work for this project unless
noted above:

- the quad-only 2D drawing helpers in `RenderUtil` (rounded rectangles, outlines,
  circles, arcs, lines, chevrons — no GL_LINE primitives, so rims never break apart
  on mobile GL4ES/MobileGlues);
- the ClickGUI layout, spring animations, search, Configs tab and About window;
- the CrossSine-style Interface HUD implementation with spring morphs, delayed ghost
  bars and reveal animations;
- the TNT Timer module.

## License

BedClub is distributed under the GNU General Public License v3.0 (see `LICENSE`), because it
incorporates GPLv3-licensed code and assets from CrossSine. Any redistribution must keep the
same license and attribution. `Jacquesqwq/LiquidGlassShader` is MIT-licensed; its notice is
kept in `THIRD_PARTY_NOTICES.md`.
