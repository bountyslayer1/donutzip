# DonutCore

Fabric mod project for Minecraft Java 26.3, targeting Java 25.

## Implemented in the current foundation

- Persistent player balances stored in `config/donutcore-economy.json`.
- `/money` and `/balance` show your balance.
- `/pay <player> <amount>` transfers money to an online player.
- `/stats` displays your balance and player kill count.
- `/sell` sells supported items from your inventory.
- `/shop` lists the current sell prices.

## Build

Requires Java 25 and Gradle 9.6.0:

```bash
gradle build
```

The JAR is written to `build/libs/`. GitHub Actions builds it on pushes to `main` or `master`, and on manual workflow runs.

## Current scope

This is the first functional foundation, not the complete DonutCore feature list. Custom inventory GUIs, homes, orders, simulated spawners, scoreboards, settings, and the remaining progression/economy systems are not implemented yet.


## Build validation note

The first GitHub Actions run exposed a Minecraft 26.3 stats API mismatch in the initial `/stats` command. That compile issue has been corrected in the source. The next workflow run is needed to confirm the correction before expanding the feature set.
