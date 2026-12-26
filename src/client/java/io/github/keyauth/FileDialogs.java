package io.github.keyauth;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.system.MemoryUtil;

/** The system's file dialogs. Only one can be open at a time. */
public final class FileDialogs {
	/** Called once per dialog, possibly on another thread. */
	public interface Listener {
		void chosen(Path file);

		void cancelled();

		void failed();
	}

	private static final AtomicReference<@Nullable Listener> OPEN = new AtomicReference<>();
	/** Never freed, because SDL may still be returning from it when the listener runs. */
	private static final SDL_DialogFileCallback CALLBACK = SDL_DialogFileCallback.create((userdata, files, filter) -> finish(files));

	private FileDialogs() {
	}

	/** Must be called on the main thread. */
	public static void open(long window, Listener listener) {
		if (OPEN.compareAndSet(null, listener)) {
			SDLDialog.SDL_ShowOpenFileDialog(CALLBACK, 0L, window, null, (CharSequence) null, false);
		}
	}

	/** Must be called on the main thread. */
	public static void save(long window, Path suggestion, Listener listener) {
		if (OPEN.compareAndSet(null, listener)) {
			SDLDialog.SDL_ShowSaveFileDialog(CALLBACK, 0L, window, null, suggestion.toString());
		}
	}

	/** {@code files} is null on errors, and otherwise a list that ends with a null pointer. */
	private static void finish(long files) {
		Listener listener = OPEN.getAndSet(null);

		if (listener == null) {
			return;
		}

		if (files == MemoryUtil.NULL) {
			listener.failed();
			return;
		}

		String file = MemoryUtil.memUTF8Safe(MemoryUtil.memGetAddress(files));

		// Cancelling Zenity gives an empty name instead of an empty list.
		if (file == null || file.isEmpty()) {
			listener.cancelled();
		} else {
			listener.chosen(Path.of(file));
		}
	}
}
