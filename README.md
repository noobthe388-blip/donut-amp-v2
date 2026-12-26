# Donut AMP 2.0

A client-side Fabric mod for Donut SMP. It reads money text from the right-hand scoreboard and shows a tiered HUD cutscene when the player enters a new money tier.

## Money tiers

- Low cutscene: $1,000,000 up to (but not including) $30,000,000.
- Middle cutscene: $30,000,000 up to (but not including) $90,000,000.
- Full-screen cutscene: $90,000,000 and above.

The detector looks for currency text such as `$33.5m`, `$750k`, or `$1.2b` in visible sidebar rows. `$33.5m` is interpreted as $33,500,000 and belongs to the middle tier.

## Toggle

Press **Z** in-game to turn Donut AMP on or off. You can change this key in Options → Controls → Key Binds → Donut AMP.

## Build

This project targets Minecraft Java 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, and Java 25.

Push the files to the `main` branch of GitHub. The included GitHub Actions workflow builds the mod and uploads an artifact named `donut-amp-jar`. Download that artifact and extract the `.jar` into your Modrinth profile's `mods` folder.

## Notes

- The cutscenes are in-game HUD overlays, not pre-rendered video files.
- The mod triggers when it first detects a balance in a tier and whenever the balance moves into a different tier.
- This source project has not been compiled in this workspace. GitHub Actions is configured to compile it using Java 25.
