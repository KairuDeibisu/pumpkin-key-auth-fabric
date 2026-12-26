package io.github.keyauth;

import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Shows the public key, and copies, exports or replaces the key. */
public final class KeyAuthScreen extends Screen {
	private static final int BUTTON_WIDTH = 200;
	private static final int BUTTON_HEIGHT = 20;
	private static final int MARGIN = 20;
	private static final int SPACING = 8;
	private static final int ROW_HEIGHT = BUTTON_HEIGHT + SPACING;
	private static final int BUTTON_ROWS = 4;
	private static final String EXPORT_FILE_NAME = "pumpkin-key-auth.txt";

	private final @Nullable Screen parent;
	/** What the last import or export did. */
	private Component status = Component.empty();

	public KeyAuthScreen(@Nullable Screen parent) {
		super(Component.translatable("pumpkin_key_auth.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		Identity identity = KeyAuth.identity();
		String publicKey = KeyAuth.publicKey();
		Component text = publicKey == null
				? Component.translatable("pumpkin_key_auth.settings.no_key")
				: Component.translatable("pumpkin_key_auth.settings.description", publicKey);

		if (!this.status.getString().isEmpty()) {
			text = Component.empty().append(text).append("\n\n").append(this.status);
		}

		MultiLineTextWidget description = new MultiLineTextWidget(text, this.font).setMaxWidth(this.width - 2 * MARGIN).setCentered(true);
		int top = Math.max(SPACING, (this.height - description.getHeight() - BUTTON_ROWS * ROW_HEIGHT) / 2);
		description.setPosition((this.width - description.getWidth()) / 2, top);
		this.addRenderableWidget(description);

		int left = (this.width - BUTTON_WIDTH) / 2;
		int halfWidth = (BUTTON_WIDTH - SPACING) / 2;
		int y = top + description.getHeight() + SPACING;
		Button copy = Button.builder(Component.translatable("pumpkin_key_auth.settings.copy"), button -> {
			this.minecraft.keyboardHandler.setClipboard(publicKey);
			button.setMessage(Component.translatable("pumpkin_key_auth.settings.copied"));
		}).bounds(left, y, BUTTON_WIDTH, BUTTON_HEIGHT).build();
		copy.active = publicKey != null;
		this.addRenderableWidget(copy);

		y += ROW_HEIGHT;
		Button secret = KeyAuth.isLocked()
				? Button.builder(Component.translatable("pumpkin_key_auth.settings.unlock"), button -> this.minecraft.gui.setScreen(new UnlockScreen(this)))
						.bounds(left, y, halfWidth, BUTTON_HEIGHT).build()
				: Button.builder(Component.translatable("pumpkin_key_auth.settings.show_phrase"), button -> this.minecraft.gui.setScreen(new ShowPhraseScreen(this, identity.recoveryPhrase())))
						.bounds(left, y, halfWidth, BUTTON_HEIGHT)
						.tooltip(Component.translatable("pumpkin_key_auth.settings.show_phrase.tooltip")).build();
		secret.active = publicKey != null;
		this.addRenderableWidget(secret);
		this.addRenderableWidget(Button.builder(Component.translatable("pumpkin_key_auth.settings.enter_phrase"), button -> this.minecraft.gui.setScreen(new EnterPhraseScreen(this)))
				.bounds(left + halfWidth + SPACING, y, halfWidth, BUTTON_HEIGHT)
				.tooltip(Component.translatable("pumpkin_key_auth.settings.enter_phrase.tooltip")).build());

		y += ROW_HEIGHT;
		Button export = Button.builder(Component.translatable("pumpkin_key_auth.settings.export"), button -> this.chooseExportFile(identity))
				.bounds(left, y, halfWidth, BUTTON_HEIGHT)
				.tooltip(Component.translatable("pumpkin_key_auth.settings.export.tooltip")).build();
		export.active = identity != null;
		this.addRenderableWidget(export);
		this.addRenderableWidget(Button.builder(Component.translatable("pumpkin_key_auth.settings.import"), button -> this.chooseImportFile())
				.bounds(left + halfWidth + SPACING, y, halfWidth, BUTTON_HEIGHT)
				.tooltip(Component.translatable("pumpkin_key_auth.settings.import.tooltip")).build());

		y += ROW_HEIGHT;
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds(left, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
	}

	private void chooseExportFile(Identity identity) {
		Path suggestion = Path.of(System.getProperty("user.home"), EXPORT_FILE_NAME);
		FileDialogs.save(this.minecraft.getWindow().handle(), suggestion, this.whenChosen(file -> {
			try {
				identity.export(file);
				this.showStatus(Component.translatable("pumpkin_key_auth.settings.exported", file.toString()));
			} catch (IOException e) {
				KeyAuth.LOGGER.error("Could not export the key", e);
				this.showStatus(Component.translatable("pumpkin_key_auth.settings.export_failed"));
			}
		}));
	}

	private void chooseImportFile() {
		FileDialogs.open(this.minecraft.getWindow().handle(), this.whenChosen(file -> {
			Identity imported;

			try {
				imported = Identity.read(file);
			} catch (IOException | GeneralSecurityException e) {
				KeyAuth.LOGGER.error("Could not read the key to import", e);
				this.showStatus(Component.translatable("pumpkin_key_auth.settings.not_a_key"));
				return;
			}

			this.confirmImport(imported);
		}));
	}

	void confirmImport(Identity imported) {
		this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			this.minecraft.gui.setScreen(confirmed ? CreatePassphraseScreen.forImport(this, imported, this::imported) : this);
		}, Component.translatable("pumpkin_key_auth.settings.import.confirm"),
				Component.translatable("pumpkin_key_auth.settings.import.warning", imported.publicKeyText())));
	}

	private void imported() {
		this.status = Component.translatable("pumpkin_key_auth.settings.imported");
		this.minecraft.gui.setScreen(this);
	}

	private void showStatus(Component status) {
		this.status = status;
		this.rebuildWidgets();
	}

	/** Runs {@code action} on the client thread, unless the player left this screen meanwhile. */
	private FileDialogs.Listener whenChosen(Consumer<Path> action) {
		return new FileDialogs.Listener() {
			@Override
			public void chosen(Path file) {
				this.run(() -> action.accept(file));
			}

			@Override
			public void cancelled() {
			}

			@Override
			public void failed() {
				this.run(() -> KeyAuthScreen.this.showStatus(Component.translatable("pumpkin_key_auth.settings.no_dialog")));
			}

			private void run(Runnable task) {
				KeyAuthScreen.this.minecraft.execute(() -> {
					if (KeyAuthScreen.this.minecraft.gui.screen() == KeyAuthScreen.this) {
						task.run();
					}
				});
			}
		};
	}
}
