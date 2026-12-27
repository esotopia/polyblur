# PolyBlur (1.8.9 Ornithe)

Motion blur for Minecraft 1.8.9. Based on [Polyfrost PolyBlur](https://github.com/Polyfrost/PolyBlur),
by way of the `2.2.13-steadyblur` build.

## Build

Needs Python 3 and JDK 21 or newer.

    python3 build.py

The jar is written to `dist/`. Running it needs what the base mod needs: Fabric Loader 0.19.5+,
Fabric Language Kotlin and OneConfig 1.12.1+.

## Layout

This is not a Gradle project. The build edits a pinned base jar and adds new code to it.

| Path | Contents |
|---|---|
| `base/` | the steadyblur jar the build starts from (checked by SHA-256) |
| `tools/Patch.java` | every bytecode edit made to the base jar |
| `src/java/` | new and replaced classes, including the settings screen |
| `src/resources/` | new and replaced shaders |
| `src/stubs/` | compile-time stand-ins for Minecraft and libraries, never packaged |

Minecraft names are intermediary (`C_…`, `m_…`, `f_…`).

## Settings

Defaults apply only to options a player has never saved. Saved values are never overwritten.
To change a default, edit `PolyBlurConfig.java`.

## Before release

- **Source for the base jar.** The base jar contains changes that are not in upstream PolyBlur, and
  this repository has no source for them. The GPL expects source to ship with the binary, so get it
  from the steadyblur author, or port those changes onto upstream.
- **In-game testing.** Check: startup, the settings screen, all three blur types, nametags with
  "Blur Nametags" off (moving and still), third person, window resize, and shaders on.
- A port to upstream's Gradle build is the better long-term home.

## Licence

GPL-3.0 with a Minecraft linking exception (`LICENSE`). Includes code derived from MonkeyBlur, MIT
(`LICENSE-MonkeyBlur`).
