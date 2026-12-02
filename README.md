# Hitpoint bar recolor

Recolor NPC health bars with custom colors.

![Plugin panel with synthetic example NPCs](docs/sidebar.png)

## Features

- Set separate colors for remaining and missing HP for each NPC name.
- Manage NPCs in compact, collapsible sidebar entries.
- Enable or disable each entry using its eye button.
- Choose colors with RuneLite's native color picker, with live previews and recent colors.
- Retain your NPC names and colors across restarts and RuneLite configuration profiles.

## Usage

Once approved and available in RuneLite's Plugin Hub, search for **Hitpoint bar recolor** and install it.
Open the blue/purple healthbar icon in the sidebar. Use **+** to add an NPC, enter its exact name, and
press Enter. Expand an entry to change its name or either color. The eye button toggles the entry;
the trash button removes it. Changes save automatically; picker changes save when the picker closes.

Names are case-insensitive. All NPCs with the same name share the same rule.

## Supported bars

This plugin recolors the game's existing standard, solid, five-pixel green/red overhead health bars.
It preserves their native position, fill and visibility and does not add bars to NPCs that do not have one.
Players and NPCs without an enabled rule keep their original bars.

Sprite-based replacements, including Interface Styles healthbar sprites, translucent bars, and partially
clipped bars are left unchanged. Disable healthbar sprite replacements to use this plugin.

The implementation brackets each NPC's native UI draw with RuneLite render callbacks and recolors
only a newly drawn standard bar in a small region around that NPC. It does not modify health values,
game actions, NPC definitions or shared sprite caches.

## Development

Requires JDK 11. The default build uses RuneLite's latest release.

```shell
./gradlew clean check assemble
./gradlew run
```

On Windows, use `gradlew.bat`. To check against a specific client release, pass
`-PruneliteVersion=1.13.8`. The Plugin Hub manifest uses `build=standard`: no additional runtime
dependencies, custom launcher, reflection or private client APIs are required.

Tests cover rule migration and persistence, per-NPC toggles, picker lifecycle and live preview,
profile changes, stale callbacks, native bar detection, projection rounding and unrelated pixels.
The panel illustration is rendered from synthetic test fixtures, not a personal game session.

## Privacy and license

Settings use RuneLite's configuration manager. The plugin does not make network requests, collect
account information, or read account/session files. RuneLite may sync your plugin settings if you
enable its configuration sync.

BSD 2-Clause. See [LICENSE](LICENSE).
