package io.github.keyauth;

import java.security.GeneralSecurityException;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Lets the player type or paste a recovery phrase. */
public final class EnterPhraseScreen extends Screen {
	private static final int BOX_WIDTH = 280;
	private static final int BOX_HEIGHT = 70;
	private static final int BUTTON_WIDTH = 136;
	private static final int BUTTON_HEIGHT = 20;
	private static final int SPACING = 8;
	private static final int MAX_PHRASE_LENGTH = 1024;

	private final KeyAuthScreen parent;
	private String phrase = "";
	private Component message = Component.translatable("pumpkin_key_auth.phrase.enter.description");

	public EnterPhraseScreen(KeyAuthScreen parent) {
		super(Component.translatable("pumpkin_key_auth.phrase.enter.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = (this.width - BOX_WIDTH) / 2;
		MultiLineTextWidget description = new MultiLineTextWidget(this.message, this.font).setMaxWidth(BOX_WIDTH).setCentered(true);
		int top = Math.max(SPACING, (this.height - description.getHeight() - BOX_HEIGHT - BUTTON_HEIGHT - 2 * SPACING) / 2);
		description.setPosition((this.width - description.getWidth()) / 2, top);
		this.addRenderableWidget(description);

		int y = top + description.getHeight() + SPACING;
		MultiLineEditBox box = MultiLineEditBox.builder().setX(left).setY(y).build(this.font, BOX_WIDTH, BOX_HEIGHT, this.title);
		box.setCharacterLimit(MAX_PHRASE_LENGTH);
		box.setValue(this.phrase);
		box.setValueListener(value -> this.phrase = value);
		this.addRenderableWidget(box);
		this.setInitialFocus(box);

		y += BOX_HEIGHT + SPACING;
		this.addRenderableWidget(Button.builder(Component.translatable("pumpkin_key_auth.phrase.enter.use"), button -> this.use())
				.bounds(left, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose())
				.bounds(left + BUTTON_WIDTH + SPACING, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
	}

	private void use() {
		try {
			this.parent.confirmImport(Identity.fromSecret(RecoveryPhrase.decode(this.phrase)));
		} catch (IllegalArgumentException | GeneralSecurityException e) {
			this.message = Component.translatable("pumpkin_key_auth.phrase.enter.invalid", e.getMessage());
			this.rebuildWidgets();
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
