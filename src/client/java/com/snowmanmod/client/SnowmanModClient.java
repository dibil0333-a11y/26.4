package com.snowmanmod.client;

import com.snowmanmod.SnowmanMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

public class SnowmanModClient implements ClientModInitializer {
	private static final int WIDTH = 81;

	@Override
	public void onInitializeClient() {
		// Attached to the food bar, so it hides together with it (F1, creative, spectator).
		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, SnowmanMod.id("cold_bar"),
				SnowmanModClient::drawColdBar);
	}

	private static void drawColdBar(GuiGraphicsExtractor graphics) {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null || !player.getAttachedOrElse(SnowmanMod.SNOWMAN, false)) {
			return;
		}

		int cold = player.getAttachedOrElse(SnowmanMod.COLD, SnowmanMod.MAX_COLD);
		int x = graphics.guiWidth() / 2 + 10;
		// One row higher when the air bubbles are visible.
		int y = graphics.guiHeight() - (player.getAirSupply() < player.getMaxAirSupply() ? 58 : 48);
		int filled = (WIDTH - 2) * cold / SnowmanMod.MAX_COLD;
		int color = cold > SnowmanMod.MAX_COLD / 4 ? 0xFF7FD4FF : 0xFFFF5555;

		graphics.fill(x, y, x + WIDTH, y + 7, 0xFF000000);
		graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + 6, 0xFF2A3A4A);
		graphics.fill(x + 1, y + 1, x + 1 + filled, y + 6, color);
		graphics.text(Minecraft.getInstance().font, "\u2744", x - 9, y, 0xFFFFFFFF, true);
	}
}
