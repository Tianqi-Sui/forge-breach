package com.rx.skills;

import java.util.List;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 音效播放执行器（v1.6.10）。
 * <p>
 * 不在地面生成固定坐标的声音源，而是使用 {@link ClientboundSoundEntityPacket}
 * 把声音绑定到目标实体。目标玩家移动时，客户端的声音实例会实时跟随该玩家。
 */
public final class SoundPlayService {

    private SoundPlayService() {
    }

    /**
     * 按目标选择器播放跟随音效。
     *
     * @return 实际发出的声音包数量；0 表示没有可播放目标，-1 表示音效未注册。
     */
    public static int playFollowing(CommandSourceStack source, String target, SoundPlayRegistry.SoundEntry entry)
            throws CommandSyntaxException {
        ResourceLocation location = ResourceLocation.tryParse(entry.eventId());
        Holder<SoundEvent> holder = location == null
                ? null
                : ForgeRegistries.SOUND_EVENTS.getHolder(location).orElse(null);
        if (holder == null) {
            return -1;
        }

        EntitySelector selector = new EntitySelectorParser(new StringReader(target)).parse();
        List<? extends Entity> targets = selector.findEntities(source);
        if (targets.isEmpty()) {
            return 0;
        }

        int packets = 0;
        for (Entity targetEntity : targets) {
            if (targetEntity instanceof ServerPlayer targetPlayer) {
                // 目标玩家自己就是声音载体：只发给他本人，移动时声音跟随他。
                send(targetPlayer, targetPlayer, holder);
                packets++;
                continue;
            }

            // @e 可能选中非玩家实体：发给同一维度内的所有玩家，让声音跟随该实体。
            for (ServerPlayer listener : source.getServer().getPlayerList().getPlayers()) {
                if (listener.level() == targetEntity.level()) {
                    send(listener, targetEntity, holder);
                    packets++;
                }
            }
        }
        return packets;
    }

    private static void send(ServerPlayer listener, Entity soundEntity, Holder<SoundEvent> sound) {
        listener.connection.send(new ClientboundSoundEntityPacket(
                sound,
                SoundSource.MASTER,
                soundEntity,
                1.0F,
                1.0F,
                soundEntity.level().random.nextLong()));
    }
}
