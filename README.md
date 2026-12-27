# Pumpkin Key Auth

[![Build](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/KairuDeibisu/pumpkin-key-auth-fabric)](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/releases/latest)

Two-factor login for [Pumpkin](https://github.com/Pumpkin-MC/Pumpkin) Minecraft servers. Your account says who
you are, and a personal key that only you have proves it. It happens to work with offline accounts too.

**[Download the latest version](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/releases/latest)**

> [!IMPORTANT]
> **Two-factor for Minecraft accounts is planned for a future update.** For now, servers only ask for your key
> when you join with an offline account. A Minecraft account joins as usual, without the extra check.

## What works today

| You join with | First check | Second check | Status |
|---|---|---|---|
| A Minecraft account | Mojang | Your key | **Planned** |
| An offline account | Your key | None, Mojang can't check this account | **Available** |

The server needs the [Pumpkin Key Auth plugin](https://github.com/KairuDeibisu/pumpkin-key-auth). The mod changes
nothing on servers without it.

## What it doesn't do

The mod only handles login with the server. It doesn't include or download Minecraft, unlock paid accounts, or
get you into other servers that require one. It also doesn't bypass or change the launcher's check that you own
the game.

## Why a key?

- **A stolen account won't be enough.** Once two-factor is available, someone who gets into your Minecraft
  account still can't join as you without your key.
- **No password on the server.** The server only knows your public key, which is safe to share.
- **Encrypted on your computer.** Your private key is locked with a passphrase you choose.
- **24-word backup.** Write the words down to get your key back or move it to another computer.

## Install

You need:

| | Version |
|---|---|
| Minecraft: Java Edition | 26.4.1 |
| [Fabric Loader](https://fabricmc.net/use/) | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | for 26.4.1 |
| [Mod Menu](https://modrinth.com/mod/modmenu) | optional, adds the settings screen |

1. Install Fabric Loader.
2. Download `pumpkin-key-auth-<version>.jar` from the
   [latest release](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/releases/latest), not the "Source code" files.
3. Put it in your `mods` folder together with Fabric API, and Mod Menu if you want it.

## First start

1. **Choose a passphrase** of at least 8 characters. You enter it each time you start Minecraft.
2. **Write down your 24 words** on paper, in order. They are the only way back in if you forget the
   passphrase or lose the key file.
3. **Get approved.** Join the server once. It kicks you with a message that shows your public key. Send that
   to an admin, and join again after they approve you.

New to public and private keys? The [player guide](https://github.com/KairuDeibisu/pumpkin-key-auth#readme)
explains them in plain words.

## Settings

Open Mod Menu, select **Pumpkin Key Auth** and open its settings.

| Button | What it does |
|---|---|
| **Copy public key** | Copies the key an admin needs to approve you |
| **Show phrase** | Shows your 24 words |
| **Enter phrase** | Restores a key from its 24 words |
| **Export file...** | Saves your 24 words to a file, **not encrypted** |
| **Import file...** | Restores a key from an exported file |
| **Unlock key** | Replaces *Show phrase* while your key is locked |

Restoring a key asks for a new passphrase. The key it replaces is kept as a backup.

## Keep your key safe

> [!WARNING]
> Anyone who has your 24 words or your exported file can join as you, even without your passphrase.
> Never send them to anyone. An admin only ever needs your **public key**.

If someone else has seen your words, ask an admin to remove your key.

## Troubleshooting

| Problem | What to do |
|---|---|
| "Failed to verify username!" | Your key may be locked: restart Minecraft and enter your passphrase. Also check that the server runs the plugin. |
| "Your key is not approved yet" | Send the public key in the message to an admin. |
| "Your key belongs to the username ..." | Join with that username, or ask an admin to change it. |
| Forgot your passphrase | On the unlock screen, choose **Forgot it? Use your 24 words**. |
| "Your key could not be loaded" | Look for `pumpkin_key_auth` in `logs/latest.log`. |

Still stuck? [Open an issue](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/issues). Never include your
24 words or your key file.

## How it works

This is how an offline account joins today:

1. The game and the server encrypt the connection, as in any online-mode login. Both compute the same hash
   from that connection's keys.
2. Mojang does not recognize the offline account, so the plugin asks the mod for a key.
3. The mod signs the hash with your Ed25519 private key and sends the signature with your public key.
4. The plugin checks the signature, and that the key is approved for your username.

Two-factor will use the same key and signature, but after Mojang has accepted the account.

The mod signs the hash it computed itself, never one the server sent. The hash is different for every
connection, so a signature can't be used again on another one. Your private key is never sent.

The key is stored in `config/pumpkin-key-auth/identity.key`, encrypted with AES-256-GCM. The encryption key
comes from your passphrase through PBKDF2-HMAC-SHA256 with 600,000 iterations. The 24 words are the private
key itself as a BIP-39 phrase.

## Build from source

You need JDK 25. To reproduce the release byte for byte, use the exact Eclipse Temurin JDK version in
[`.java-version`](.java-version) (x64). CI uses the official [Temurin downloads](https://github.com/adoptium/temurin25-binaries/releases/tag/jdk-25.0.5.1%2B2)
and verifies their SHA-256 checksums before installation. Gradle and the direct dependency versions are also pinned.

```bash
git clone https://github.com/KairuDeibisu/pumpkin-key-auth-fabric.git
cd pumpkin-key-auth-fabric
./gradlew clean build --no-daemon --no-build-cache
```

The jar is written to `build/libs/`. GitHub independently builds every push to `main`, every pull request,
and every release tag on Linux and Windows. It compares the SHA-256 hashes of all built jars and only
publishes a release if they match. The verified `pumpkin-key-auth` build artifact includes `SHA256SUMS`.

### Verify a release

Check out the release tag (replace `v0.5.1` with the version you want to verify), use the exact JDK
listed in that tag's `.java-version`, and build from a clean checkout:

```bash
git checkout v0.5.1
./gradlew clean build --no-daemon --no-build-cache
```

Download `SHA256SUMS` from the matching GitHub release. From `build/libs/`, verify the locally built jars
against it (on Windows, use Git Bash):

```bash
sha256sum --check /path/to/SHA256SUMS
```

A matching hash means your local jar is byte-for-byte identical to the verified release jar. Older releases
published before these checks were introduced do not necessarily include a checksum file.

To publish a release, set `version` in `gradle.properties`, commit it, then push a tag with the same version,
such as `v0.5.1`.
