package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** v1.6.0：将 EntryAnims 的入场动画注册为最高层 HUD。 */
@Mod.EventBusSubscriber(modid = RxSkillsMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EntryAnimationClientSetup {

    private EntryAnimationClientSetup() {
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("forge_breach_entry_animation", new EntryAnimationOverlay());
    }
}
