# MaceSMP FFA 1.0.0

Paper / Purpur **1.21.11**, Java 21. Package `com.macesmp.plugin`.

Build: `mvn clean package` -> `target/MaceSMP-1.0.0-FFA.jar`. GitHub Actions builds it and publishes the jar and the texture pack to the release **latest**:
https://github.com/n23dev-lol/macesmpffa/releases/tag/latest

## What it does
FFA version of MaceSMP. Any number of players can use the same ability, each player carries **one Mace**.

- **12 abilities**: Spear, Teleport, Shieldbreaker, Tomahawk, Tank, Thunder, Blast, Vampire, Anchor, Stonewall, Sovereign, Cursed Domain (passives, Shift+Right-Click ultimates, `/trust`, `/cooldown`).
- **Handing out Maces**: `/macesmp give <player> <ability>` gives a Mace and replaces the one the player already has. In PlayerKits2 add it as a kit command, for example `macesmp give %player% spear`, so players pick their ability by claiming a kit with `/kit`.
- **Death**: the Mace vanishes (never drops, never kept, even with keepInventory). The next kit gives a new one.
- **Rules**: a Mace cannot be dropped, stored in chests, ender chests, shulkers, hoppers, item frames, armor stands or bundles, and cannot be enchanted, renamed, repaired or modified. It is unbreakable. Extra copies are removed so a player never has two.
- **Thunder** only calls lightning on fully recharged hits (no autoclicker spam). **Blast** explosions never break blocks.
- **Cursed Domain** blocks wind charges in and into the dome. **Sovereign**'s Time Stop stops frozen players from placing anything (blocks, cobwebs, buckets, boats).
- **Admin**: `/macesmp give|remove|status|pack|reload`. `status` lists which online players use which ability.
- **Texture pack** (`resourcepack/`) with a custom model per ability, set in `config.yml` under `resource-pack`.

## Config
`config.yml`: ability numbers under `abilities`, `mace.damage-cap`, Density and Wind Burst toggles under `mace`, spear lunge limiter, Tank armor cap, texture pack settings.

## Optional plugins
LungeCooldown 3.2+ (proper spear lunge limiting), PlayerKits2 (kits).
