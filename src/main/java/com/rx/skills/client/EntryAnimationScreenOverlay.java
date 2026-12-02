package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Keeps the cinematic on top even when a vanilla screen (chat, inventory, pause menu) is open.
 * The normal HUD path already sits above every HUD layer; this covers the screen layer as well.
 */
@Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EntryAnimationScreenOverlay {

    private EntryAnimationScreenOverlay() {
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!EntryAnimationsClient.isPlaying()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        EntryAnimationsClient.render(event.getGuiGraphics(),
                minecraft.getWindow().getGuiScaledWidth(),
                minecraft.getWindow().getGuiScaledHeight());
    }
}
