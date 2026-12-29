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
- **Players who join by `.iroh` appear to the server as `127.0.0.1`.** IP bans and per-IP
  limits do not tell them apart; ban by player name.
- **The jar contains native code.** iroh is written in Rust, and its compiled library for each
  supported system is inside the jar. That is most of the jar's 28 MB.

## Building

Needs a JDK and [just](https://github.com/casey/just). Gradle fetches everything else.

- `just build` — unit tests and both jars for the default Minecraft version, collected in
  `dist/`. Pick another with `just mc=1.21.1 build`.
- `just build-all` — the jars for every version in `versions/`.
- `just test` — the tunnel's unit tests, over loopback.
- `just selftest fabric` (or `neoforge`) — starts a real, hidden client with the packaged jar,
  opens a world to LAN and reads its status back through the `.iroh` address. Needs
  [gamescope](https://github.com/ValveSoftware/gamescope) and a network.
- `just dev` — run the game with the mod.

Layout: `core/` is the tunnel, with no Minecraft in it. `common/` is the mod itself, written
against vanilla Minecraft only. `fabric/` and `neoforge/` package it for each loader.
`versions/<version>.properties` holds what differs between Minecraft versions.

## Licence

MIT; see `LICENSE`. The libraries inside the jar are listed in `THIRD-PARTY-NOTICES.md`.
