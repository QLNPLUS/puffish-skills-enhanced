# Branch and build matrix

| Branch | Worktree path | Loader | Minecraft | JDK | Gradle | Build plugin |
|---|---|---|---|---:|---:|---|
| `forge-1.20.1` | `D:\projects\Pufferfish's Skills Enhanced` | Forge | 1.20.1 | 17 | 8.6 | Architectury Loom 1.6.422 |
| `neoforge-1.21.1` | `D:\projects\Pufferfish's Skills Enhanced-neoforge-1.21.1` | NeoForge | 1.21.1 | 21 | 9.4.0 | Architectury Loom 1.17.493 |
| `neoforge-26.1.2` | `D:\narrafork_workspace\MC_projects\puffish-skills-enhanced-26.1.2` | NeoForge | 26.1.2 | 25 | 9.4.0 | Architectury Loom 1.17.495 |

- The `forge-1.20.1` branch remains primary and this root worktree owns the `.git` directory; `neoforge-1.21.1` is a linked worktree.
- `neoforge-1.21.1` was created from `8075dcf`; check each branch's commit graph before propagation because subsequent commits may not be present on both.
- This is a new add-on project. The original Pufferfish's Skills repository is reference-only and has no remote configured here.
- The `Common` module contains data editing and client UI logic compiled into each branch's target; `Forge` and `NeoForge` contain loader-specific registration, networking, commands, and world data-pack I/O.
- `Common` is maintained per version branch, not as a cross-worktree aggregator; portable changes still move only through committed `git cherry-pick -x` after the user's test confirmation.
- Before adding another loader/version, decide whether shared sources are compiled across all targets and update this matrix for every branch.
- Cross-version changes must be committed on their originating branch and propagated with `git cherry-pick -x`; never hand-copy or independently rewrite shared changes. A user's test confirmation triggers propagation.
- For each propagation, state whether the change applies, does not apply for platform reasons, or needs adaptation. Cherry-pick API changes first, then resolve conflicts explicitly. Route bug fixes back through the primary branch.
- Release tags use `v<version>-<loader>-<mcversion>`, for example `v0.1.0-forge-1.20.1`.
- Use JDK 17 for Forge 1.20.1 (`C:\Program Files\Java\jdk-17`), JDK 21 for NeoForge 1.21.1 (`C:\Program Files\Java\jdk-21`), and JDK 25 for NeoForge 26.1.2.
- Forge development uses Pufferfish's Skills `0.18.3` (CurseForge file `8547668`); NeoForge 1.21.1 resolves `0.19.1` (file `8941352`), while NeoForge 26.1.2 resolves `0.19.2` (file `9101394`). The release mod requires Pufferfish's Skills `0.18.3+` externally and does not bundle it. The NeoForge JAR's `neoforge.mods.toml` currently advertises Minecraft range `[1.21,1.21.1)`, despite the CurseForge file tag; compile-time resolution is verified, but runtime compatibility must be rechecked before release.
- ApricityUI (`apricityui`, CurseForge project `1470115`) is a required client dependency for every release; keep Forge `mods.toml` and NeoForge `neoforge.mods.toml` declarations mandatory and CurseForge publishing dependencies required.
- The NeoForge 1.21.1 Loom/Yarn setup requires `mappings/neoforge-1.21.1.tiny` to disambiguate two patched Minecraft method names; retain and revalidate it when changing MC, NeoForge, Yarn, or Loom versions. Minecraft 26.1.2 is published unobfuscated, so that branch uses `dev.architectury.loom-no-remap` and has no Yarn mapping dependency.
- Recheck networking, event registration, mod metadata, and Minecraft API names before adding another loader/version; keep platform differences in loader modules.
