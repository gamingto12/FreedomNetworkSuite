[Google GSON]: https://github.com/google/gson "Google GSON"

[Jetbrains Annotations]: https://github.com/JetBrains/JetBrains.Annotations "JetBrains Annotations"

[Apache Commons]: https://github.com/apache/commons-lang "Apache Commons"

[SLF4J]: https://github.com/qos-ch/slf4j "SLF4J"

[Paper]: https://github.com/PaperMC/Paper "Paper"

[Kyori Adventure]: https://github.com/KyoriPowered/adventure "Kyori Adventure"

[TotalFreedomMod]: https://github.com/AtlasMediaGroup/TotalFreedomMod "TotalFreedomMod"

#####

<p align="center">
  <img src="https://simplexdev.app/images/fns-content/fnslogo-icon.png" width=175 height=175 alt="FNS Logo">
</p>

###

[<img src="https://img.shields.io/static/v1?label=%20&message=Help%20Wanted&color=red&style=for-the-badge">](https://discord.gg/4PdtmrVNRx)
![GitHub contributors](https://img.shields.io/github/contributors/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge)
![GitHub code size in bytes](https://img.shields.io/github/languages/code-size/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge)
[<img src="https://img.shields.io/github/issues/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge">](https://github.com/SimplexDevelopment/FreedomNetworkSuite/issues)
[<img src="https://img.shields.io/github/issues-pr/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge">](https://github.com/SimplexDevelopment/FreedomNetworkSuite/pulls)
![GitHub last commit](https://img.shields.io/github/last-commit/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge)
![Codacy grade](https://img.shields.io/codacy/grade/176b8003312c4602afb9be7706aef146?style=for-the-badge)

###

[<img src="https://img.shields.io/static/v1?label=Roadmap&message=Google%20Docs&color=4285F4&style=for-the-badge&logo=googledrive">](https://docs.google.com/document/d/197fwNo076RsCiPW6e6QWaGEzTGnDcRuf5FBA6lNeiPE)
[<img src="https://img.shields.io/github/license/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge">](https://github.com/SimplexDevelopment/FreedomNetworkSuite/blob/kitchen-sink/LICENSE.md)
![GitHub top language](https://img.shields.io/github/languages/top/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge&logo=github)
![GitHub release (latest by date including pre-releases)](https://img.shields.io/github/v/release/SimplexDevelopment/FreedomNetworkSuite?include_prereleases&style=for-the-badge&logo=github)
![Snyk Vulnerabilities for GitHub Repo](https://img.shields.io/snyk/vulnerabilities/github/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge)
![Libraries.io dependency status for GitHub repo](https://img.shields.io/librariesio/github/SimplexDevelopment/FreedomNetworkSuite?style=for-the-badge)
![TFM Used](https://img.shields.io/static/v1?label=TFM%20Code%20Used&message=0%25&color=red&style=for-the-badge&logo=tensorflow)

#

<p align="center">
  <img src="https://simplexdev.app/images/fns-content/fnslogo.png" alt="FNS Banner">
</p>

#

This project is a collection of plugins supported by a common library designed for creative-based freedom servers (servers which grant generous amounts of permission nodes to all players.)
This is designed to encompass the ideologies of a Freedom server, while maintaining full customization through modules.
Most modules are designed to be either optional or interchangeable, except Patchwork (API) and Datura (Data Manager). These two are required to run any of the other modules.
This is NOT a ground up rewrite of [TotalFreedomMod]. This is a completely new project designed to be entirely ambiguous.
<br>
<br>
Honorable mention:
<br>
[<img src="https://img.shields.io/static/v1?label=Plex&message=A%20New%20Freedom%20Plugin&color=4285F4&style=flat-square&logo=plex)">](https://github.com/plexusorg/Plex)

This plugin suite also uses the following libraries:

- [Google GSON] for JSON interpretation
- [JetBrains Annotations] for additional compiler annotations
- [Apache Commons] for various utilities
- [SLF4J] for logging
- [Paper] for the server implementation
- [Kyori Adventure] for chat formatting

# Maintainer

[<img src="https://img.shields.io/static/v1?label=Maintainer&message=gamingto12&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/gamingto12)
<br />
Since the original Developers are not actively working on this project anymore due to the spike in popularity in Plex and TotalFreedomMod as well as other things happening within the FreeOP scene in 2023, I am the sole maintainer of this project as I am the only person working on FNS since I started this continuation. The original Developers are more than welcome to contribute again if they wish. 

# Original Project Contributors

[<img src="https://img.shields.io/static/v1?label=Team%20Lead&message=Patches&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/Paldiu)
<br />
[<img src="https://img.shields.io/static/v1?label=Project%20Advisor&message=Video&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/VideoGameSmash12)
<br />
[<img src="https://img.shields.io/static/v1?label=Developer&message=Allink&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/allinkdev)
<br />
[<img src="https://img.shields.io/static/v1?label=Developer&message=EnZaXD&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/FlorianMichael)
<br />
[<img src="https://img.shields.io/static/v1?label=Developer&message=Eva&color=blueviolet&style=for-the-badge&logo=intellijidea">](https://github.com/evallll)

# Continuation Roadmap

These are follow-up items based on gaps found while bringing the suite back to life, rather than a repeat of the original project checklist.

- [x] Run Datura schema setup and player-data reads asynchronously; bound MySQL connection and socket waits.
- [ ] Add automated tests for Datura's database-backed user, punishment, and report flows, including expiry and restart persistence.
- [ ] Coordinate asynchronous database readiness with dependent modules so they cannot use Datura before it is ready.
- [ ] Harden report handling against spam across restarts and multiple server instances; add pagination or an archive workflow for staff.
- [ ] Audit permission defaults and document a safe LuckPerms setup, especially keeping staff-only permissions out of Cladis's pseudo-op group.
- [ ] Document a clean Paper 26.3 installation and verify module startup, shutdown, and database behavior on a test server.
- [ ] Velocity proxy server support. See **Network data architecture** for more information.

Datura now defaults to SQLite and stores its database at `plugins/Datura/datura.db`; no separate database service is required. Existing `database.toml` files without a `backend` setting also default to SQLite. To continue using MySQL, set `database.backend = "mysql"` and configure the MySQL connection fields. Switching backends does not migrate existing data.

## Network data architecture

The `NetworkDataAPI` module defines platform-neutral player-data and punishment-store contracts. Datura currently provides JDBC-backed implementations and remains authoritative in standalone mode. This API is the foundation for **Nexus**, the planned optional Velocity module: in network mode Nexus is intended to become authoritative, with Datura delegating data operations rather than maintaining competing local state. Nexus and proxy transport are not implemented yet; installing the API does not enable network mode.

Nexus has an initial Velocity implementation: it provides MySQL-backed implementations of the shared player/punishment store interfaces and checks bans at the proxy before login. Configure `plugins/Nexus/nexus.properties` and set Datura to use the same MySQL database (`database.backend = "mysql"` in `plugins/Datura/database.toml`). Nexus fails closed when it cannot verify a login. SQLite remains the Datura standalone default. This is the first network slice, not the finished authority handoff: Datura still accesses its configured store directly, and Redis transport, cross-server live punishment propagation, and network-mode selection/delegation remain future work.

The [original development roadmap](https://docs.google.com/document/d/197fwNo076RsCiPW6e6QWaGEzTGnDcRuf5FBA6lNeiPE) is an archived design reference rather than a current checklist. Its emphasis on asynchronous SQL, keeping synchronous services lightweight, and Patchwork as the common communication layer remains useful; its module statuses and old implementation details are not current.
