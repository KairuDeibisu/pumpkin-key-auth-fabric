package io.github.keyauth.mixin;

import java.util.UUID;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.exceptions.InvalidCredentialsException;
import com.mojang.authlib.minecraft.SessionService;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.util.crypto.SessionKeys;

import io.github.keyauth.KeyAuth;
import io.github.keyauth.LoginSession;

@Mixin(ClientHandshakePacketListenerImpl.class)
abstract class ClientHandshakePacketListenerImplMixin implements LoginSession {
	@Shadow
	private @Nullable SessionKeys pendingSessionKeys;

	/**
	 * An offline account fails here with invalid credentials. Going on lets the server decide; one
	 * without the plugin still rejects the player, because Mojang does not know the session.
	 */
	@WrapOperation(
			method = "authenticateServer",
			at = @At(value = "INVOKE", target = "Lcom/mojang/authlib/minecraft/SessionService;joinServer(Ljava/util/UUID;Ljava/lang/String;Ljava/lang/String;)V")
	)
	private void keyauth$continueWithoutAccount(SessionService service, UUID profileId, String accessToken, String serverHash, Operation<Void> original) {
		try {
			original.call(service, profileId, accessToken, serverHash);
		} catch (Throwable error) {
			if (!(error instanceof InvalidCredentialsException)) {
				throw error;
			}

			KeyAuth.LOGGER.info("This account has no valid session, continuing so the server can ask for a key");
		}
	}

	@Override
	public @Nullable String keyauth$serverHash() {
		SessionKeys keys = this.pendingSessionKeys;
		return keys == null ? null : keys.computeKeysAuthenticationDigest();
	}
}
