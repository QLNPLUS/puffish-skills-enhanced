# Branch and build matrix

| Branch | Worktree path | Loader | Minecraft | JDK | Gradle | Build plugin |
|---|---|---|---|---:|---:|---|
| `forge-1.20.1` | `D:\projects\Pufferfish's Skills Enhanced` | Forge | 1.20.1 | 17 | 8.6 | Architectury Loom 1.6.422 |

- The `forge-1.20.1` branch is the primary and only branch. This root worktree owns the `.git` directory.
- This is a new add-on project. The original Pufferfish's Skills repository is reference-only and has no remote configured here.
- The `Common` module contains data editing and client UI logic compiled into the Forge target; `Forge` contains loader registration, networking, commands, and world data-pack I/O.
- Before adding another loader/version, decide whether shared sources are compiled across all targets and update this matrix for every branch.
- Cross-version changes must be committed on their originating branch and propagated with `git cherry-pick -x`; never hand-copy or independently rewrite shared changes. A user's test confirmation triggers propagation.
- For each propagation, state whether the change applies, does not apply for platform reasons, or needs adaptation. Cherry-pick API changes first, then resolve conflicts explicitly. Route bug fixes back through the primary branch.
- Release tags use `v<version>-<loader>-<mcversion>`, for example `v0.1.0-forge-1.20.1`.
- Use JDK 17 for this target. On this machine it is installed at `C:\Program Files\Java\jdk-17`.
- The Forge development runtime uses Pufferfish's Skills `0.18.3` from CurseForge Maven file `8547668`; the release mod declares `0.18.3+` as a required external dependency and does not bundle it.
- ApricityUI (`apricityui`, CurseForge project `1470115`) is a required client dependency for every release; keep `mods.toml` mandatory and CurseForge publishing dependencies required in all future updates.
- Recheck Forge networking, event registration, mod metadata, and Minecraft API names before adding a NeoForge or Fabric target; keep those platform differences in loader modules.
