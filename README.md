# underlink

Play Minecraft together without port forwarding.

Open a world to LAN, or start a server, and underlink gives it an address ending in `.iroh`.
Friends type that address into the normal server address box and join, wherever they are. No
router settings, no account, no extra program.

## Using it

**To host**

1. Put the jar for your Minecraft version and loader in `mods/`.
2. Open your world to LAN, or start your dedicated server.
3. Share the address that appears in chat and in the log:
   `Friends with underlink can join at <52 letters>.iroh`

Run `/underlink` (or `underlink` in the server console) to see the address again. A world keeps
the same address every time.

**To join**

1. Put the same jar in `mods/`.
2. Multiplayer → Direct Connection or Add Server, and paste the `.iroh` address.

## Who needs the mod

| Player | Needs underlink |
|---|---|
| The host: the world or server to reach by `.iroh` address | Yes |
| Anyone joining by `.iroh` address | Yes |
| Anyone joining the same server by its normal address or over LAN | No |

underlink does not change how Minecraft talks. Players with and without it can be on the same
server at once.

## Supported versions

Fabric and NeoForge, one jar for each Minecraft version:

1.20.5 (Fabric only), 1.20.6, 1.21.1, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11, 26.1.2, 26.2,
26.3, 26.4.1.

Nothing else to install: no Fabric API, no Kotlin mod, and no Java beyond the one these
Minecraft versions already come with.

Runs on Windows (x86-64), Linux (x86-64 and arm64) and macOS on Apple silicon. Intel Macs and
Windows on ARM are not supported: iroh ships no library for them.

## Things to know

- **How it connects.** underlink uses [iroh](https://www.iroh.computer). The two machines
  connect directly when their networks allow it; otherwise the traffic goes through relay
  servers run by n0, the makers of iroh. It is encrypted between the two machines either way,
  so a relay cannot read it. Relays and n0's discovery service do see the IP addresses of the
  machines using them.
- **The address is the invitation.** Anyone who has it and the mod can reach the server, as
  with a public IP address. Use the whitelist if that matters.
- **`underlink.key`.** This file in the world folder is the server's identity, and is why the
  address stays the same. Whoever has a copy can pose as your server, so leave it out of
  worlds you share.
- **`underlink-player.key`.** This file in the game folder is a player's identity when they
  join by `.iroh` address. Leave it out of modpacks and shared instances: two players with the
  same one look like the same player to a server.
- **`prevent-proxy-connections` does not work with `.iroh` players.** That server setting asks
  Mojang whether a player logged in from the address the server sees, and for these players
  the two differ. Leave it off, which is the default.
- **The jar contains native code.** iroh is written in Rust, and its compiled library for each
  supported system is inside the jar. That is most of the jar's 28 MB.

## Players' addresses

A player who joins by `.iroh` address has no IP address the server can rely on: their
connection may come through a relay. So the server knows each one by an address made from
their underlink identity instead, such as `246.29.179.114`.

- It is the same every time that player joins, and different for each player, so the log,
  `/ban-ip` and anything else that goes by address tell these players apart.
- It is always in 240.0.0.0 to 255.255.255.254, a range that is never used on the internet. It
  is not where the player is, and means nothing to location or VPN lookups.
- A player can get a new one by deleting `underlink-player.key`, much as they could get a new
  IP address with a VPN. Ban by player name to make it stick.

The server log says which is which when a player connects:
`underlink: 0f3992af66 (246.98.121.135) connected`.

## Settings

`config/underlink.properties` is written the first time it is needed. Changes apply the next
time the game or server starts.

| Setting | Meaning |
|---|---|
| `relays` | The relay servers to use when two machines cannot connect directly, as addresses separated by commas, such as `https://relay.example.com`. Empty, the default, means iroh's public relays. |

**Running your own relay.** Set `relays` on the host to the address of an
[iroh-relay](https://github.com/n0-computer/iroh/tree/main/iroh-relay) server of yours. Players
need no setting: looking up the host's address tells them which relay it is on. Set it on a
player's game as well only to keep that player off the public relays entirely. Looking up an
address still goes through n0's discovery service either way.

## Building

Needs a JDK and [just](https://github.com/casey/just). Gradle fetches everything else.

- `just build` — unit tests and both jars for the default Minecraft version, collected in
  `dist/`. Pick another with `just mc=1.21.1 build`.
- `just build-all` — the jars for every version in `versions/`.
- `just test` — the tunnel's unit tests, over loopback. One more, a host on a relay of its own,
  runs when given a relay: `./gradlew :core:test -Punderlink_test_relay=http://localhost:3340`.
- `just selftest fabric` (or `neoforge`) — starts a real, hidden client with the packaged jar,
  opens a world to LAN and reads its status back through the `.iroh` address. Needs
  [gamescope](https://github.com/ValveSoftware/gamescope) and a network.
- `just dev` — run the game with the mod.

Every push is built by GitHub Actions (`.github/workflows/build.yml`), which attaches the jars
to the run. Pushing a tag `v<version>`, matching `version` in `gradle.properties`, publishes
them as a GitHub Release.

Layout: `core/` is the tunnel, with no Minecraft in it. `common/` is the mod itself, written
against vanilla Minecraft only. `fabric/` and `neoforge/` package it for each loader.
`versions/<version>.properties` holds what differs between Minecraft versions.

## Licence

MIT; see `LICENSE`. The libraries inside the jar are listed in `THIRD-PARTY-NOTICES.md`.
