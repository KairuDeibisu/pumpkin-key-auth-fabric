package io.github.keyauth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.util.concurrent.CompletableFuture;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

public final class KeyAuth implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("pumpkin_key_auth");
	private static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("pumpkin_key_auth", "login");
	/** Must match {@code SIGNATURE_CONTEXT} in the plugin. */
	private static final String SIGNATURE_CONTEXT = "pumpkin-key-auth:v1\0";

	private static final Path KEY_FILE = FabricLoader.getInstance().getConfigDir().resolve("pumpkin-key-auth").resolve("identity.key");

	/** Read by the network thread. Null while the key is locked. */
	private static volatile @Nullable Identity identity;
	private static volatile @Nullable EncryptedKey stored;
	/** A new key, or one from an older version, that still needs a passphrase. */
	private static @Nullable Identity unprotected;
	private static boolean prompted;

	/** The player's key, or null if it is locked or could not be loaded. */
	public static @Nullable Identity identity() {
		return identity;
	}

	/** Known even while the key is locked. Null if there is no key. */
	public static @Nullable String publicKey() {
		EncryptedKey key = stored;
		Identity unlocked = identity;
		return unlocked != null ? unlocked.publicKeyText() : key != null ? key.publicKey() : null;
	}

	public static boolean isLocked() {
		return stored != null && identity == null;
	}

	/** Takes about a second. */
	public static void unlock(String passphrase) throws GeneralSecurityException {
		EncryptedKey key = stored;

		if (key != null) {
			identity = key.decrypt(passphrase);
		}
	}

	/** Encrypts {@code key} and uses it from the next login on. Takes about a second. */
	public static void store(Identity key, String passphrase) throws IOException, GeneralSecurityException {
		EncryptedKey encrypted = EncryptedKey.encrypt(key, passphrase);
		String previous = publicKey();

		// Keep a different key that this one replaces. The same key must not stay behind unencrypted.
		if (previous != null && !previous.equals(encrypted.publicKey()) && Files.exists(KEY_FILE)) {
			Path backup = KEY_FILE.resolveSibling("identity-replaced-" + System.currentTimeMillis() + ".key");
			Files.copy(KEY_FILE, backup, StandardCopyOption.COPY_ATTRIBUTES);
		}

		encrypted.write(KEY_FILE);
		stored = encrypted;
		identity = key;
		LOGGER.info("Your public key is {}", encrypted.publicKey());
	}

	private static void load() throws IOException, GeneralSecurityException {
		if (!Files.exists(KEY_FILE)) {
			unprotected = Identity.create();
		} else if (EncryptedKey.isEncrypted(KEY_FILE)) {
			stored = EncryptedKey.read(KEY_FILE);
		} else {
			identity = Identity.read(KEY_FILE);
			unprotected = identity;
		}
	}

	/** Asks for the passphrase once, as soon as the title screen shows. */
	private static void prompt(Minecraft minecraft) {
		if (prompted || !(minecraft.gui.screen() instanceof TitleScreen title)) {
			return;
		}

		prompted = true;
		Identity key = unprotected;

		if (key != null) {
			minecraft.gui.setScreen(CreatePassphraseScreen.forFirstLaunch(title, key));
		} else if (isLocked()) {
			minecraft.gui.setScreen(new UnlockScreen(title));
		}
	}

	@Override
	public void onInitializeClient() {
		try {
			load();
		} catch (IOException | GeneralSecurityException e) {
			LOGGER.error("Could not load the key, joining with it is disabled", e);
		}

		ClientTickEvents.END_CLIENT_TICK.register(KeyAuth::prompt);
		ClientLoginNetworking.registerGlobalReceiver(CHANNEL, (client, listener, request, callbacks) -> CompletableFuture.completedFuture(answer((LoginSession) listener)));
	}

	/** Signs the hash this client computed itself, never one the server sent. */
	private static @Nullable FriendlyByteBuf answer(LoginSession session) {
		Identity identity = KeyAuth.identity;

		if (identity == null) {
			LOGGER.warn("The server asked for your key, but it is locked or missing");
			return null;
		}

		String serverHash = session.keyauth$serverHash();

		if (serverHash == null) {
			LOGGER.warn("The server asked for a key before encrypting the connection");
			return null;
		}

		try {
			FriendlyByteBuf answer = FriendlyByteBufs.create();
			answer.writeBytes(identity.prove(SIGNATURE_CONTEXT, serverHash));
			return answer;
		} catch (GeneralSecurityException e) {
			LOGGER.error("Could not sign the login", e);
			return null;
		}
	}
}
