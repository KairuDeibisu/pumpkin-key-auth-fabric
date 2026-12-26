package io.github.keyauth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.List;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** The private key as it is stored on disk, encrypted with the player's passphrase. */
public record EncryptedKey(String publicKey, int iterations, byte[] salt, byte[] iv, byte[] encrypted) {
	private static final String HEADER = "pumpkin-key-auth encrypted key v1";
	/** What OWASP recommends for PBKDF2 with SHA-256. */
	private static final int ITERATIONS = 600_000;
	private static final int MAX_ITERATIONS = 10_000_000;
	private static final int SALT_LENGTH = 16;
	private static final int IV_LENGTH = 12;
	private static final int TAG_BITS = 128;
	private static final int KEY_BITS = 256;
	private static final int LINE_COUNT = 6;
	private static final int MAX_FILE_SIZE = 4096;

	/** Thrown by {@link #decrypt} when the passphrase is wrong. */
	public static final class WrongPassphraseException extends GeneralSecurityException {
	}

	/** Slow on purpose, so guessing passphrases is slow too. */
	public static EncryptedKey encrypt(Identity identity, String passphrase) throws GeneralSecurityException {
		SecureRandom random = new SecureRandom();
		byte[] salt = new byte[SALT_LENGTH];
		byte[] iv = new byte[IV_LENGTH];
		random.nextBytes(salt);
		random.nextBytes(iv);
		EncryptedKey unfinished = new EncryptedKey(identity.publicKeyText(), ITERATIONS, salt, iv, new byte[0]);
		byte[] encrypted = unfinished.cipher(Cipher.ENCRYPT_MODE, passphrase).doFinal(identity.secret());
		return new EncryptedKey(unfinished.publicKey, ITERATIONS, salt, iv, encrypted);
	}

	/** As slow as {@link #encrypt}. */
	public Identity decrypt(String passphrase) throws GeneralSecurityException {
		Identity identity;

		try {
			identity = Identity.fromSecret(this.cipher(Cipher.DECRYPT_MODE, passphrase).doFinal(this.encrypted));
		} catch (AEADBadTagException e) {
			throw new WrongPassphraseException();
		}

		if (!identity.publicKeyText().equals(this.publicKey)) {
			throw new GeneralSecurityException("The public key does not match the private key");
		}

		return identity;
	}

	private Cipher cipher(int mode, String passphrase) throws GeneralSecurityException {
		// The same characters can be typed in different ways on different systems.
		char[] normalized = Normalizer.normalize(passphrase, Normalizer.Form.NFKC).toCharArray();
		PBEKeySpec spec = new PBEKeySpec(normalized, this.salt, this.iterations, KEY_BITS);
		byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
		spec.clearPassword();
		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, this.iv));
		cipher.updateAAD((HEADER + this.publicKey).getBytes(StandardCharsets.UTF_8));
		return cipher;
	}

	public static boolean isEncrypted(Path file) throws IOException {
		return Files.size(file) <= MAX_FILE_SIZE && Files.readString(file).startsWith(HEADER);
	}

	public static EncryptedKey read(Path file) throws IOException {
		List<String> lines = Files.readAllLines(file);

		if (lines.size() != LINE_COUNT || !lines.getFirst().equals(HEADER)) {
			throw new IOException(file + " is not an encrypted key");
		}

		try {
			HexFormat hex = HexFormat.of();
			int iterations = Integer.parseInt(lines.get(2));

			if (iterations < 1 || iterations > MAX_ITERATIONS) {
				throw new IOException(file + " has an invalid iteration count");
			}

			return new EncryptedKey(lines.get(1), iterations, hex.parseHex(lines.get(3)), hex.parseHex(lines.get(4)), hex.parseHex(lines.get(5)));
		} catch (IllegalArgumentException e) {
			throw new IOException(file + " is not an encrypted key", e);
		}
	}

	public void write(Path file) throws IOException {
		HexFormat hex = HexFormat.of();
		Identity.write(file, String.join("\n", HEADER, this.publicKey, Integer.toString(this.iterations), hex.formatHex(this.salt), hex.formatHex(this.iv), hex.formatHex(this.encrypted)) + "\n");
	}
}
