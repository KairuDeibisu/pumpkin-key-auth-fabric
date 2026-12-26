package io.github.keyauth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.EdECPrivateKey;
import java.security.spec.NamedParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/** The player's Ed25519 key. */
public final class Identity {
	private static final String ALGORITHM = "Ed25519";
	private static final int RAW_KEY_LENGTH = 32;
	private static final int MAX_FILE_SIZE = 4096;
	/** What the X.509 encoding puts before the raw public key. */
	private static final byte[] X509_PREFIX = HexFormat.of().parseHex("302a300506032b6570032100");

	private final PrivateKey privateKey;
	private final byte[] publicKey;

	private Identity(PrivateKey privateKey, byte[] publicKey) {
		this.privateKey = privateKey;
		this.publicKey = publicKey;
	}

	public static Identity create() throws GeneralSecurityException {
		return fromKeyPair(KeyPairGenerator.getInstance(ALGORITHM).generateKeyPair());
	}

	private static Identity fromKeyPair(KeyPair pair) {
		// The raw key is the end of the X.509 encoding.
		byte[] encoded = pair.getPublic().getEncoded();
		byte[] publicKey = Arrays.copyOfRange(encoded, encoded.length - RAW_KEY_LENGTH, encoded.length);
		return new Identity(pair.getPrivate(), publicKey);
	}

	/** The key that belongs to the 32 secret bytes of a recovery phrase. */
	public static Identity fromSecret(byte[] secret) throws GeneralSecurityException {
		KeyPairGenerator generator = KeyPairGenerator.getInstance(ALGORITHM);
		// Java cannot derive the public key directly, but the generator uses its random bytes as the secret.
		generator.initialize(NamedParameterSpec.ED25519, new SecureRandom() {
			@Override
			public void nextBytes(byte[] bytes) {
				System.arraycopy(secret, 0, bytes, 0, bytes.length);
			}
		});
		KeyPair pair = generator.generateKeyPair();

		if (!Arrays.equals(secretOf(pair.getPrivate()), secret)) {
			throw new GeneralSecurityException("This Java version cannot restore keys");
		}

		return fromKeyPair(pair);
	}

	private static byte[] secretOf(PrivateKey key) {
		return ((EdECPrivateKey) key).getBytes().orElseThrow();
	}

	byte[] secret() {
		return secretOf(this.privateKey);
	}

	public List<String> recoveryPhrase() {
		return RecoveryPhrase.encode(this.secret());
	}

	/** Reads an exported recovery phrase or the unencrypted key file of older versions, and checks that the key is intact. */
	public static Identity read(Path file) throws IOException, GeneralSecurityException {
		if (Files.size(file) > MAX_FILE_SIZE) {
			throw new IOException(file + " is not a key file");
		}

		String text = Files.readString(file).strip();
		String[] lines = text.split("\\R");

		try {
			if (lines.length != 2) {
				return fromSecret(RecoveryPhrase.decode(text));
			}

			KeyFactory factory = KeyFactory.getInstance(ALGORITHM);
			PrivateKey privateKey = factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(lines[0])));
			Identity identity = new Identity(privateKey, HexFormat.of().parseHex(lines[1]));

			if (!identity.isConsistent(factory)) {
				throw new IOException("The public key in " + file + " does not match its private key");
			}

			return identity;
		} catch (IllegalArgumentException e) {
			throw new IOException(file + " is not a key file", e);
		}
	}

	private boolean isConsistent(KeyFactory factory) throws GeneralSecurityException {
		if (this.publicKey.length != RAW_KEY_LENGTH) {
			return false;
		}

		byte[] encoded = Arrays.copyOf(X509_PREFIX, X509_PREFIX.length + RAW_KEY_LENGTH);
		System.arraycopy(this.publicKey, 0, encoded, X509_PREFIX.length, RAW_KEY_LENGTH);
		byte[] message = "key check".getBytes(StandardCharsets.UTF_8);
		Signature signature = Signature.getInstance(ALGORITHM);
		signature.initSign(this.privateKey);
		signature.update(message);
		byte[] signed = signature.sign();
		signature.initVerify(factory.generatePublic(new X509EncodedKeySpec(encoded)));
		signature.update(message);
		return signature.verify(signed);
	}

	/** Writes the recovery phrase, replacing {@code file}. */
	public void export(Path file) throws IOException {
		write(file, String.join(" ", this.recoveryPhrase()) + "\n");
	}

	static void write(Path file, String text) throws IOException {
		Files.createDirectories(file.getParent());
		// Temporary files are only readable by their owner where the file system supports it.
		Path temporary = Files.createTempFile(file.getParent(), "identity", ".tmp");

		if (temporary.getFileSystem().supportedFileAttributeViews().contains("posix")) {
			Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString("rw-------"));
		}

		Files.writeString(temporary, text);

		try {
			Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	public String publicKeyText() {
		return HexFormat.of().formatHex(this.publicKey);
	}

	/** The public key followed by the signature over {@code context} and the server hash. */
	public byte[] prove(String context, String serverHash) throws GeneralSecurityException {
		Signature signature = Signature.getInstance(ALGORITHM);
		signature.initSign(this.privateKey);
		signature.update((context + serverHash).getBytes(StandardCharsets.UTF_8));
		byte[] signed = signature.sign();
		byte[] answer = Arrays.copyOf(this.publicKey, this.publicKey.length + signed.length);
		System.arraycopy(signed, 0, answer, this.publicKey.length, signed.length);
		return answer;
	}
}
