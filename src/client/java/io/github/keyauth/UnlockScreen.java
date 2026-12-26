package io.github.keyauth;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asks for the passphrase of the stored key. */
public final class UnlockScreen extends PassphraseScreen {
	private final Screen parent;

	public UnlockScreen(Screen parent) {
		super(Component.translatable("pumpkin_key_auth.passphrase.unlock.title"), Component.translatable("pumpkin_key_auth.passphrase.unlock.description"),
				Component.translatable("pumpkin_key_auth.passphrase.field"));
		this.parent = parent;
	}

	@Override
	protected int buttonCount() {
		return 3;
	}

	@Override
	protected void addButtons() {
		this.addButton("pumpkin_key_auth.passphrase.unlock.done", this::submit);
		this.addButton("pumpkin_key_auth.passphrase.unlock.forgot", () -> this.minecraft.gui.setScreen(new EnterPhraseScreen(new KeyAuthScreen(this.parent))));
		this.addButton("pumpkin_key_auth.passphrase.unlock.later", this::onClose);
	}

	private void submit() {
		String passphrase = this.values[0];
		this.run(() -> {
			KeyAuth.unlock(passphrase);
			return null;
		}, this::onClose, error -> {
			this.values[0] = "";

			if (error instanceof EncryptedKey.WrongPassphraseException) {
				this.showMessage(Component.translatable("pumpkin_key_auth.passphrase.unlock.wrong"));
			} else {
				KeyAuth.LOGGER.error("Could not unlock the key", error);
				this.showMessage(Component.translatable("pumpkin_key_auth.passphrase.failed"));
			}
		});
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return !this.isWorking();
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
