# ValkyriaCombat

## Downloads and compatibility

| Server target | Java | Final JAR name | Download |
| --- | --- | --- | --- |
| **Paper 1.18.2** | 17 | `MiraCombat_1.18.2.jar` | [Download 1.18.2 JAR](https://github.com/FiveSOCE/Valkyria-Combat/releases/download/dev-1.18.2/MiraCombat_1.18.2.jar) |
| **Paper 1.21.11–26.3** | Java 21 baseline; Paper 26.3 requires Java 25 | `ValkyriaCombat_1.21.11-26.3.jar` | [Download modern JAR](https://github.com/FiveSOCE/Valkyria-Combat/releases/download/valkyria-modern-1.21.11-26.3/ValkyriaCombat_1.21.11-26.3.jar) |


**Build status:** Source `ade7301e` passed [CI run 47676807275](https://github.com/FiveSOCE/Valkyria-Combat/actions/runs/47676807275); published asset SHA-256: `5867e23192df64776b29f9e3a1d2ae5f46ae880d70ddbed402f6f8f1aec19078`.

**Installation:** Back up the plugin's data directory, remove older copies of this plugin and install only the JAR matching your server version. Never install both builds together.

[Legacy source](https://github.com/FiveSOCE/Valkyria-Combat/tree/compat/1.18.2) · [Modern source](https://github.com/FiveSOCE/Valkyria-Combat) · [All releases](https://github.com/FiveSOCE/Valkyria-Combat/releases)

## Project Valkyria migration

The modern plugin identity is **ValkyriaCombat**, with `provides: [MiraCombat]` for dependent plugins not yet migrated. Its new Java entrypoint lives under `com.valkyria` while original `com.mira` API classes remain available as a compatibility bridge.

- Missing files are copied from `plugins/MiraCombat/` to `plugins/ValkyriaCombat/` on first startup; existing destination files are never overwritten and the legacy folder is kept for rollback.
- Old permission and command aliases remain available during migration. Server item metadata and external plugin integrations require staging verification before production deployment.
- Modern release JAR: `ValkyriaCombat_1.21.11-26.3.jar`. The CI workflow replaces this README's modern download row with a direct asset link only after independently downloading and verifying the published JAR.
- The original Paper 1.18.2 JAR is a separate legacy build, **not** an internally rebranded Valkyria plugin. Do not run both versions together.

## Dependencies and permissions

- **Required:** Matching Paper/Java runtime and version-matched **MiraCore**.
- **Not required:** Vault, LuckPerms, EssentialsX or MiraFactions.
- `miracombat.admin` (OP): Admin diagnostics, apply/reload combat settings and manage PvP dummies.
- `miracombat.restricted-items.bypass` (OP): Bypass configured restricted-item policy.

## Commands

| Command | Permission | Purpose |
| --- | --- | --- |
| `/mcombat status`, `/mcombat test` | `miracombat.admin` | View status and run diagnostics |
| `/mcombat reload`, `/mcombat apply` | `miracombat.admin` | Reload and apply combat configuration |
| `/mcombat dummy add`, `/mcombat dummy remove` | `miracombat.admin` | Manage protected PvP training dummies |
| `/mcombat help` | `miracombat.admin` | Show administration help |

Alias: `/miracombat`. Back up `plugins/MiraCombat/` before switching versions.

## How MiraCombat Works

MiraCombat applies a configurable legacy PvP profile to players, including effectively removing the modern attack cooldown, disabling sweep attacks and shield blocking, suppressing modern player attack sounds, resetting sprint after successful melee hits, and applying configurable player and projectile knockback. It also supports configurable hurt-resistance timing, zero/low ender-pearl cooldowns and legacy-style slow satiated regeneration.

The plugin can hide modern Attack Damage/Attack Speed tooltip lines while preserving the actual attributes. Configured restricted modern items are blocked from normal acquisition and continuously removed from non-bypassed player inventories. The default policy includes items such as Tridents, Maces, Shields, Wind Charges, Respawn Anchors, End Crystals, Totems and other modern-content items. Configured modern mobs and structures can also be blocked.

Administrators can place persistent indestructible PvP dummy ArmorStands for combo testing. MiraCombat registers its health with MiraCore and exposes a public `MiraCombatApi` focused strictly on combat-profile behavior. v0.1.5 removes the duplicate built-in bounty subsystem completely; MiraBounties is now the single bounty authority for the suite. Combat tagging is intentionally not implemented here and is reserved for the future standalone MiraCombatTag plugin.

## Commands

| Command | Permission | What it does |
| --- | --- | --- |
| `/mcombat status` | `miracombat.admin` | Shows the active combat profile/runtime state. |
| `/mcombat test` | `miracombat.admin` | Runs MiraCombat diagnostics/self-tests. |
| `/mcombat reload` | `miracombat.admin` | Reloads combat configuration. |
| `/mcombat apply` | `miracombat.admin` | Reapplies the configured combat profile to players. |
| `/mcombat dummy add` | `miracombat.admin` | Places a persistent PvP test dummy at the targeted location. |
| `/mcombat dummy remove` | `miracombat.admin` | Removes the targeted Mira PvP dummy. |
| `/mcombat help` | `miracombat.admin` | Shows MiraCombat command help. |

Alias: `/miracombat` for `/mcombat`.

## Permissions

| Permission | Default | What it does |
| --- | --- | --- |
| `miracombat.admin` | OP | Allows combat administration, diagnostics and PvP dummy management. |
| `miracombat.restricted-items.bypass` | OP | Allows possession/use of items disabled by MiraCombat's restricted-item policy. |

## Experimental legacy ender pearl collisions

Enable `combat.ender-pearls.legacy-collision.enabled` on a staging server. The `string`, `open-fence-gates` and `cobwebs` switches restore approximate passable-block impacts using Paper ray tracing and a conservative pre-impact landing point. Normal solid-block and entity impacts remain native. Custom impacts use the standard ENDER_PEARL teleport cause and fall damage; native endermite spawning and exact 1.8 hitboxes are not reproduced. Destination checks reject obstructed landings and border crossings. The existing cooldown setting is unchanged. Validate with Factions protections and compare against 1.8.8 before production activation.


## Latest modern update

Optional legacy ender-pearl collision handling is disabled by default; string, cobweb and open fence-gate handling can be configured.
