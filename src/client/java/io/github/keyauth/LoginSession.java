package io.github.keyauth;

import org.jspecify.annotations.Nullable;

/** Implemented by the login packet listener. */
public interface LoginSession {
	/** The hash of this connection's encryption keys, or null before the key exchange. */
	@Nullable
	String keyauth$serverHash();
}
