package io.github.keyauth;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Writes 32 secret bytes as the 24 English words of BIP-39, the format crypto wallets use. */
public final class RecoveryPhrase {
	public static final int WORD_COUNT = 24;
	private static final int BITS_PER_WORD = 11;
	private static final int SECRET_LENGTH = 32;
	/** Sorted alphabetically. */
	private static final List<String> WORDS = loadWords();

	private RecoveryPhrase() {
	}

	public static List<String> encode(byte[] secret) {
		byte[] checked = Arrays.copyOf(secret, SECRET_LENGTH + 1);
		checked[SECRET_LENGTH] = checksum(secret);
		BigInteger bits = new BigInteger(1, checked);
		List<String> words = new ArrayList<>(WORD_COUNT);

		for (int i = WORD_COUNT - 1; i >= 0; i--) {
			words.add(WORDS.get(bits.shiftRight(i * BITS_PER_WORD).intValue() & (WORDS.size() - 1)));
		}

		return words;
	}

	/** Ignores case, numbering and line breaks. Throws {@link IllegalArgumentException} for a wrong phrase. */
	public static byte[] decode(String phrase) {
		String[] words = phrase.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ").strip().split(" ");

		if (words.length != WORD_COUNT) {
			throw new IllegalArgumentException("Expected " + WORD_COUNT + " words but got " + words.length);
		}

		BigInteger bits = BigInteger.ZERO;

		for (int i = 0; i < WORD_COUNT; i++) {
			int index = Collections.binarySearch(WORDS, words[i]);

			if (index < 0) {
				throw new IllegalArgumentException("Word " + (i + 1) + " is not in the word list");
			}

			bits = bits.shiftLeft(BITS_PER_WORD).or(BigInteger.valueOf(index));
		}

		byte[] checked = new byte[SECRET_LENGTH + 1];

		for (int i = 0; i < checked.length; i++) {
			checked[i] = bits.shiftRight((SECRET_LENGTH - i) * Byte.SIZE).byteValue();
		}

		byte[] secret = Arrays.copyOf(checked, SECRET_LENGTH);

		if (checked[SECRET_LENGTH] != checksum(secret)) {
			throw new IllegalArgumentException("The words do not belong together");
		}

		return secret;
	}

	private static byte checksum(byte[] secret) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(secret)[0];
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static List<String> loadWords() {
		try (InputStream stream = RecoveryPhrase.class.getResourceAsStream("/assets/pumpkin_key_auth/bip39_english.txt")) {
			return new String(stream.readAllBytes(), StandardCharsets.US_ASCII).lines().toList();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
