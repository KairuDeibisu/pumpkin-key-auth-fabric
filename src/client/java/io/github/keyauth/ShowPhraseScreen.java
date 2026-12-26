package io.github.keyauth;

import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Shows the recovery phrase so the player can write it down. */
public final class ShowPhraseScreen extends Screen {
	private static final int WORDS_PER_LINE = 4;
	private static final int BUTTON_WIDTH = 200;
	private static final int BUTTON_HEIGHT = 20;
	private static final int MARGIN = 20;

	private final Screen parent;
	private final Component text;

	public ShowPhraseScreen(Screen parent, List<String> words) {
		super(Component.translatable("pumpkin_key_auth.phrase.show.title"));
		this.parent = parent;
		StringBuilder lines = new StringBuilder();

		for (int i = 0; i < words.size(); i++) {
			lines.append(i + 1).append(". ").append(words.get(i)).append((i + 1) % WORDS_PER_LINE == 0 ? "\n" : "   ");
		}

		this.text = Component.translatable("pumpkin_key_auth.phrase.show.description", lines.toString());
	}

	@Override
	protected void init() {
		MultiLineTextWidget description = new MultiLineTextWidget(this.text, this.font).setMaxWidth(this.width - 2 * MARGIN).setCentered(true);
		int top = Math.max(MARGIN, (this.height - description.getHeight() - BUTTON_HEIGHT - MARGIN) / 2);
		description.setPosition((this.width - description.getWidth()) / 2, top);
		this.addRenderableWidget(description);
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds((this.width - BUTTON_WIDTH) / 2, top + description.getHeight() + MARGIN, BUTTON_WIDTH, BUTTON_HEIGHT).build());
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
