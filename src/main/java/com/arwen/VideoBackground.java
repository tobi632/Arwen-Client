package com.arwen;

import net.minecraft.client.gui.DrawContext;

public final class VideoBackground {
	private VideoBackground() {
	}

	public static void render(DrawContext context, int width, int height, int tickCounter) {
		context.fill(0, 0, width, height, 0xE60B0E14);
	}
}
