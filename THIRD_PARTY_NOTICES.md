# Third-party notices

BedClub includes code adapted from the following open-source projects.

## Jacquesqwq/LiquidGlassShader

- Source: https://github.com/Jacquesqwq/LiquidGlassShader
- Used in: `src/main/java/com/bedclub/util/LiquidGlass.java`
  (`LiquidGlass` renderer, backdrop blur pipeline, glass shader math adapted
  from `LiquidGlass.java`, `liquidGlassV2Tinted.frag` and
  `liquidGlassV2Clear.frag`; the original superellipse SDF was replaced with a
  pixel-space rounded-rectangle SDF for GUI panels).
- License: MIT

```
MIT License

Copyright (c) 2026 Jack

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## CrossSine

- Source: https://github.com/shxp3/CrossSine
- Used in: autosaving config approach, AutoClicker delay profiles, ESP and
  BedESP rendering, WorldToScreen projection, Interface HUD layout and the
  bundled SF / Urbanist fonts.
- License: GNU General Public License v3.0 (see `LICENSE`).
