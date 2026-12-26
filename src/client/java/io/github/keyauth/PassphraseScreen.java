package io.github.keyauth;

import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** A text, hidden input fields and buttons below each other. */
abstract class PassphraseScreen extends Screen {
	private static final int WIDTH = 240;
	private static final int ROW_HEIGHT = 20;
	private static final int SPACING = 8;
	private static final int MAX_LENGTH = 256;

	private final Component[] labels;
	protected final String[] values;
	private Component message;
	private boolean working;
	private int nextY;

	protected PassphraseScreen(Component title, Component message, Component... labels) {
		super(title);
		this.message = message;
		this.labels = labels;
		this.values = new String[labels.length];
		Arrays.fill(this.values, "");
	}

	/** Adds the buttons with {@link #addButton}. */
	protected abstract void addButtons();

	protected abstract int buttonCount();

	@Override
	protected void init() {
		Component text = this.working ? Component.translatable("pumpkin_key_auth.passphrase.working") : this.message;
		MultiLineTextWidget description = new MultiLineTextWidget(text, this.font).setMaxWidth(WIDTH).setCentered(true);
		int rows = this.labels.length + this.buttonCount();
		int top = Math.max(SPACING, (this.height - description.getHeight() - rows * (ROW_HEIGHT + SPACING)) / 2);
		description.setPosition((this.width - description.getWidth()) / 2, top);
		this.addRenderableWidget(description);
		this.nextY = top + description.getHeight() + SPACING;

		for (int i = 0; i < this.labels.length; i++) {
			int index = i;
			EditBox box = new HiddenBox(this, this.nextRow(), this.labels[i]);
			box.setMaxLength(MAX_LENGTH);
			box.setHint(this.labels[i]);
			box.setValue(this.values[i]);
			box.setResponder(value -> this.values[index] = value);
			box.setEditable(!this.working);
			this.addRenderableWidget(box);

			if (i == 0) {
				this.setInitialFocus(box);
			}
		}

		this.addButtons();
	}

	private int nextRow() {
		int y = this.nextY;
		this.nextY += ROW_HEIGHT + SPACING;
		return y;
	}

	protected void addButton(String key, Runnable action) {
		Button button = Button.builder(Component.translatable(key), pressed -> action.run())
				.bounds((this.width - WIDTH) / 2, this.nextRow(), WIDTH, ROW_HEIGHT).build();
		button.active = !this.working;
		this.addRenderableWidget(button);
	}

	protected void showMessage(Component message) {
		this.message = message;
		this.rebuildWidgets();
	}

	/** Runs the slow {@code work} in the background, then {@code done} or {@code failed} on the client thread. */
	protected void run(Callable<?> work, Runnable done, Consumer<Throwable> failed) {
		this.working = true;
		this.rebuildWidgets();
		CompletableFuture.runAsync(() -> {
			try {
				work.call();
			} catch (Exception e) {
				throw new CompletionException(e);
			}
		}).whenCompleteAsync((result, error) -> {
			this.working = false;

			if (error == null) {
				done.run();
			} else {
				failed.accept(error instanceof CompletionException ? error.getCause() : error);
			}
		}, this.minecraft);
	}

	protected boolean isWorking() {
		return this.working;
	}

	private static final class HiddenBox extends EditBox {
		private HiddenBox(PassphraseScreen screen, int y, Component label) {
			super(screen.font, (screen.width - WIDTH) / 2, y, WIDTH, ROW_HEIGHT, label);
			this.addFormatter((text, offset) -> FormattedCharSequence.forward("*".repeat(text.length()), Style.EMPTY));
		}

		/** The narrator must not read the passphrase out. */
		@Override
		protected MutableComponent createNarrationMessage() {
			return this.getMessage().copy();
		}
	}
}
