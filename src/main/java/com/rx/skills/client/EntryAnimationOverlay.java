package com.rx.skills.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Registered with "above all", so it sits on top of hotbar, chat, player list and every other HUD layer. */
public final class EntryAnimationOverlay implements IGuiOverlay {

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        EntryAnimationsClient.render(graphics, screenWidth, screenHeight);
    }
}
