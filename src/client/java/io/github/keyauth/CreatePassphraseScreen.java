package io.github.keyauth;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Lets the player choose the passphrase that encrypts {@code key} on this computer. */
public final class CreatePassphraseScreen extends PassphraseScreen {
	private static final int MIN_LENGTH = 8;

	/** Where cancelling leads, or null while a passphrase is required. */
	private @Nullable Screen cancelTo;
	private final Screen parent;
	private final Identity key;
	private final Runnable done;

	private CreatePassphraseScreen(Screen parent, @Nullable Screen cancelTo, Identity key, Runnable done) {
		super(Component.translatable("pumpkin_key_auth.passphrase.create.title"), Component.translatable("pumpkin_key_auth.passphrase.create.description"),
				Component.translatable("pumpkin_key_auth.passphrase.field"), Component.translatable("pumpkin_key_auth.passphrase.repeat"));
		this.parent = parent;
		this.cancelTo = cancelTo;
		this.key = key;
		this.done = done;
	}

	/** Cannot be skipped. Shows the recovery phrase afterwards, because nothing else can restore the key. */
	static CreatePassphraseScreen forFirstLaunch(Screen title, Identity key) {
		return new CreatePassphraseScreen(title, null, key, () -> Minecraft.getInstance().gui.setScreen(new ShowPhraseScreen(title, key.recoveryPhrase())));
	}

	static CreatePassphraseScreen forImport(Screen settings, Identity key, Runnable done) {
		return new CreatePassphraseScreen(settings, settings, key, done);
	}

	@Override
	protected int buttonCount() {
		return this.cancelTo == null ? 1 : 2;
	}

	@Override
	protected void addButtons() {
		this.addButton("pumpkin_key_auth.passphrase.create.done", this::submit);

		if (this.cancelTo != null) {
			this.addButton("gui.cancel", this::onClose);
		}
	}

	private void submit() {
		String passphrase = this.values[0];

		if (passphrase.length() < MIN_LENGTH) {
			this.showMessage(Component.translatable("pumpkin_key_auth.passphrase.create.too_short", MIN_LENGTH));
		} else if (!passphrase.equals(this.values[1])) {
			this.showMessage(Component.translatable("pumpkin_key_auth.passphrase.create.different"));
		} else {
			this.run(() -> {
				KeyAuth.store(this.key, passphrase);
				return null;
			}, this.done, error -> {
				KeyAuth.LOGGER.error("Could not store the key", error);
				// Nobody should be locked out of the game because the key cannot be saved.
				this.cancelTo = this.parent;
				this.showMessage(Component.translatable("pumpkin_key_auth.passphrase.failed"));
			});
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return this.cancelTo != null && !this.isWorking();
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.cancelTo);
	}
}
