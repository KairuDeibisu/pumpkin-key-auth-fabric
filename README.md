# Pumpkin Key Auth: Fabric mod

Client mod for Minecraft 26.4.1. Lets you join an online-mode Pumpkin server without a Minecraft account
that Mojang can verify, by proving who you are with a personal Ed25519 key.

The server needs the [Pumpkin Key Auth plugin](https://github.com/KairuDeibisu/pumpkin-key-auth).

## Build

```bash
./gradlew build # needs JDK 25
```

The jar is written to `build/libs/`.

GitHub builds every push to `main` and every pull request. The jar is attached to each run on the
[Actions page](https://github.com/KairuDeibisu/pumpkin-key-auth-fabric/actions) (you need to be signed in to GitHub).

To publish a release, set `version` in `gradle.properties`, then push a tag with the same version, such as `v0.5.0`.

## Use

Put the mod and Fabric API in `mods/`. The first time the title screen shows, you choose a passphrase
of at least 8 characters. It encrypts your private key in `config/pumpkin-key-auth/identity.key`
(PBKDF2 and AES-256-GCM), and you enter it each time you start the game. A key from an older version
of the mod is kept and encrypted the same way.

Next you see 24 words. Write them down: they are your private key as a BIP-39 phrase, and the only way
back in if you forget the passphrase or lose the file. The passphrase does not protect the words, so
anyone who has them can join as you.

The settings in Mod Menu (optional) copy your public key, show the words, export them to a file, and
restore a key from either. Restoring asks for a new passphrase and keeps the replaced key as
`identity-replaced-<time>.key`, still encrypted with its old one. The public key is also in the kick
message of a server that does not know it yet.
