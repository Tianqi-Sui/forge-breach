package com.rx.skills;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.rx.skills.gun.GunRefitNetworking;
import com.rx.skills.net.SkillsNetworking;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.event.TickEvent;

/**
 * Rx 技能模组主入口（Forge 1.20.1 移植版，服务端/通用侧）。
 * <p>
 * 负责注册内置技能、服务端技能分配管理、SCP-173 状态机与网络接收器。
 * 行为与 Fabric 版完全一致：
 * <ul>
 *   <li>注册 8 个技能（血怒/SCP-173/位置黑入/黑洞手雷/肘击/束缚/暴怒/武装）与黑洞实体；</li>
 *   <li>玩家加入时初始化默认技能/角色并广播同步，退出时清理状态；</li>
 *   <li>服务端每 tick 驱动 SCP-173 / 位置黑入 / 黑洞手雷 / 肘击 / 暴怒状态机，并保障 SCP-912 常驻力量 VIII；</li>
 *   <li>背包主存储区右上角格（slot 17）常驻角色纸保障。</li>
 * </ul>
 * 版本从 1.0.0 开始重新构建。
 */
@Mod(RxSkillsMod.MOD_ID)
public class RxSkillsMod {
    public static final String MOD_ID = "neoncmrx";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** 黑洞手雷落点黑洞实体类型：由客户端 BlackHoleEntityRenderer 渲染为黑色完整圆球 */
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final RegistryObject<EntityType<BlackHoleEntity>> BLACK_HOLE_ENTITY =
            ENTITY_TYPES.register("black_hole",
                    () -> EntityType.Builder.of(BlackHoleEntity::new, MobCategory.MISC)
                            .sized(0.01F, 0.01F)
                            .build(new ResourceLocation(MOD_ID, "black_hole").toString()));

    /** 炮台 GeckoLib 动画实体（v1.2.3 新增）：50 血量、80 米内检测非玩家生物每 5 tick 造成 15 伤害。 */
    public static final RegistryObject<EntityType<TurretEntity>> TURRET_ENTITY =
            ENTITY_TYPES.register("turret",
                    () -> EntityType.Builder.of(TurretEntity::new, MobCategory.MISC)
                            .sized(0.5F, 1.0F)
                            .build(new ResourceLocation(MOD_ID, "turret").toString()));

    /** 诡雷 GeckoLib 动画实体（v1.3.1 新增）：1 格范围触发、引信 4 tick 后爆炸、3 格内 50 伤/3~8 格 25 伤。 */
    public static final RegistryObject<EntityType<ClaymoreEntity>> CLAYMORE_ENTITY =
            ENTITY_TYPES.register("claymore",
                    () -> EntityType.Builder.of(ClaymoreEntity::new, MobCategory.MISC)
                            .sized(0.5F, 0.5F)
                            .build(new ResourceLocation(MOD_ID, "claymore").toString()));

    /** 音效注册（v1.3.1 新增诡雷触发音效）：assets/neoncmrx/sounds/guileimusic.ogg。 */
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);
    public static final RegistryObject<SoundEvent> GUILEI_MUSIC =
            SOUND_EVENTS.register("guileimusic", () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(MOD_ID, "guileimusic")));
    /** v1.6.0：支援刷新入场音乐。 */
    public static final RegistryObject<SoundEvent> ENTRY_CI =
            SOUND_EVENTS.register("entry_ci", () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(MOD_ID, "entry_ci")));
    public static final RegistryObject<SoundEvent> ENTRY_GOC =
            SOUND_EVENTS.register("entry_goc", () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(MOD_ID, "entry_goc")));
    /** v1.6.8：控制面板「音效播放」新增 SCP-079（v1.7.2 显示名改为 C-D-start）。 */
    public static final RegistryObject<SoundEvent> SCP079 =
            SOUND_EVENTS.register("scp079", () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(MOD_ID, "scp079")));
    /** v1.7.2：控制面板「音效播放」新增 MTF-start。 */
    public static final RegistryObject<SoundEvent> MTF_START =
            SOUND_EVENTS.register("mtf_start", () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(MOD_ID, "mtf_start")));

    /** 物品与方块注册：SCP-409 武器/物品、SCP-409 方块（可右键回收）与冰雕方块（击杀留痕）。 */
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);

    public static final RegistryObject<Block> SCP_409_BLOCK =
            BLOCKS.register("scp_409_block",
                    () -> new Scp409Block(BlockBehaviour.Properties.of()
                            .strength(1.5F, 6.0F)));
    public static final RegistryObject<Item> SCP_409_ITEM =
            ITEMS.register("scp_409",
                    () -> new Scp409WeaponItem());
    public static final RegistryObject<Item> SCP_409_BLOCK_ITEM =
            ITEMS.register("scp_409_block",
                    () -> new BlockItem(SCP_409_BLOCK.get(), new Item.Properties()));

    /** 冰雕方块：SCP-409 武器击杀生物时在死亡位置生成。 */
    public static final RegistryObject<Block> ICE_HUMAN_BLOCK =
            BLOCKS.register("ice_human_block",
                    () -> new Block(BlockBehaviour.Properties.of()
                            .strength(1.5F, 6.0F)));
    public static final RegistryObject<Item> ICE_HUMAN_BLOCK_ITEM =
            ITEMS.register("ice_human_block",
                    () -> new BlockItem(ICE_HUMAN_BLOCK.get(), new Item.Properties()));

    /** 门锁方块（v1.4.0 新增）：右键交互播放拉杆音效，v1.4.4 起联动相邻办公室门。 */
    public static final RegistryObject<Block> DOORLOCK_BLOCK =
            BLOCKS.register("doorlock",
                    () -> new DoorLockBlock(BlockBehaviour.Properties.of()
                            .strength(0.5F, 6.0F)));
    public static final RegistryObject<Item> DOORLOCK_BLOCK_ITEM =
            ITEMS.register("doorlock",
                    () -> new BlockItem(DOORLOCK_BLOCK.get(), new Item.Properties()));

    /** 办公室门方块（v1.4.4 新增）：两格高门，HALF/OPEN 属性，右键/红石/门锁联动开关。 */
    public static final RegistryObject<Block> OFFICE_DOOR_BLOCK =
            BLOCKS.register("office_door",
                    () -> new OfficeDoorBlock(BlockBehaviour.Properties.of()
                            .strength(2.0F, 6.0F)));
    public static final RegistryObject<Item> OFFICE_DOOR_BLOCK_ITEM =
            ITEMS.register("office_door",
                    () -> new BlockItem(OFFICE_DOOR_BLOCK.get(), new Item.Properties()));

    /**
     * Fumo 摆件（v1.7.6）：Steam 创意工坊 2242232335 的七个 Source 模型转成 Bedrock
     * {@code poly_mesh}，每个变体注册成一个类似箱子的可交互方块实体方块。
     * 方块本体不烘焙模型，由客户端 FumoBlockRenderer 直接绘制 1:1 三角面。
     */
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);

    public static final Map<FumoVariant, RegistryObject<Block>> FUMO_BLOCKS =
            new EnumMap<>(FumoVariant.class);
    public static final Map<FumoVariant, RegistryObject<Item>> FUMO_ITEMS =
            new EnumMap<>(FumoVariant.class);

    static {
        for (FumoVariant variant : FumoVariant.values()) {
            RegistryObject<Block> fumoBlock = BLOCKS.register(variant.blockId(),
                    () -> new FumoBlock(variant, BlockBehaviour.Properties.of()
                            .strength(0.6F, 1.0F)
                            .sound(SoundType.WOOL)
                            .noOcclusion()
                            .dynamicShape()));
            FUMO_BLOCKS.put(variant, fumoBlock);
            FUMO_ITEMS.put(variant, ITEMS.register(variant.blockId(),
                    () -> new BlockItem(fumoBlock.get(), new Item.Properties())));
        }
    }

    /** 七个 Fumo 方块共用一个方块实体类型。 */
    public static final RegistryObject<BlockEntityType<FumoBlockEntity>> FUMO_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("fumo",
                    () -> BlockEntityType.Builder.of(FumoBlockEntity::new,
                            FUMO_BLOCKS.values().stream().map(RegistryObject::get).toArray(Block[]::new))
                            .build(null));

    /** 炮台刷怪蛋：深灰主色 + 亮灰斑点。实体类型必须延迟引用（物品注册阶段实体注册表可能未就绪，直接 get() 会抛 Registry Object not present）。 */
    public static final RegistryObject<Item> TURRET_SPAWN_EGG =
            ITEMS.register("turret_spawn_egg",
                    () -> new ForgeSpawnEggItem(() -> TURRET_ENTITY.get(), 0x3A3A3A, 0x7A7A7A, new Item.Properties()));

    /** 创造模式标签页「McRx」：收纳本模组注册的全部物品与方块（SCP-409 物品/方块、冰雕方块、炮台刷怪蛋）。 */
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final RegistryObject<CreativeModeTab> MCRX_TAB =
            CREATIVE_TABS.register("mcrx_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.neoncmrx"))
                    .icon(() -> new ItemStack(SCP_409_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(SCP_409_ITEM.get());
                        output.accept(SCP_409_BLOCK_ITEM.get());
                        output.accept(ICE_HUMAN_BLOCK_ITEM.get());
                        output.accept(TURRET_SPAWN_EGG.get());
                        output.accept(DOORLOCK_BLOCK_ITEM.get());
                        output.accept(OFFICE_DOOR_BLOCK_ITEM.get());
                        for (RegistryObject<Item> fumoItem : FUMO_ITEMS.values()) {
                            output.accept(fumoItem.get());
                        }
                    })
                    .build());

    public RxSkillsMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITY_TYPES.register(modEventBus);
        SOUND_EVENTS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::onAttributeCreate);
        MinecraftForge.EVENT_BUS.register(this);

        // 注册技能池：1 号技能槽 = 血怒，2 号技能槽 = SCP-173，3 号技能槽 = 位置黑入，
        // 4 号技能槽 = 黑洞手雷，5 号技能槽 = 肘击，6 号技能槽 = 束缚，
        // 7 号技能槽 = 暴怒，8 号技能槽 = 武装（v1.2.1 新增），9 号技能槽 = 战场上的勇士（v1.2.2 新增）；
        // 技能池可超出玩家拥有上限
        SkillRegistry.getInstance().register(new RageSkill(1));
        SkillRegistry.getInstance().register(new Scp173Skill(2));
        SkillRegistry.getInstance().register(new PositionHackSkill(3));
        SkillRegistry.getInstance().register(new BlackHoleGrenadeSkill(4));
        SkillRegistry.getInstance().register(new ElbowStrikeSkill(5));
        SkillRegistry.getInstance().register(new BindingSkill(6));
        SkillRegistry.getInstance().register(new FurySkill(7));
        SkillRegistry.getInstance().register(new ArmedSkill(8));
        SkillRegistry.getInstance().register(new BattlefieldSkill(9));
        SkillRegistry.getInstance().register(new SentryTurretSkill(10));
        SkillRegistry.getInstance().register(new ClaymoreSkill(11));
        SkillRegistry.getInstance().register(new MonitorHackSkill(12));
        SkillRegistry.getInstance().register(new AbsoluteResistanceSkill(13));
        SkillRegistry.getInstance().register(new InvisibilityCloakSkill(14));
    }

    /**
     * 注册 /runwork 指令：/runwork &lt;time&gt; &lt;tex&gt; [title]。
     * <ul>
     *   <li>time：3~60 秒整数（读条总时长）；</li>
     *   <li>tex：读条内显示图片（技能 id，如 rage/binding/poshack 等，映射到对应技能图标贴图）；
     *       输入时 Tab 补全列出技能池全部技能的显示名（如“血怒”），补全值使用技能 id；</li>
     *   <li>title：可选。图片右侧显示的自定义文字（允许空格，贪婪字符串）；不填则读条不渲染文字，仅图片+进度条。</li>
     * </ul>
     * 输入后向执行者下发 S2C 读条包（seconds + tex + title），客户端触发指定时长的读条动画
     * （整条从左到右完整跑完，跑完自动隐藏）。
     */
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("runwork")
                .requires(src -> src.getPlayer() != null && src.hasPermission(2))
                .then(Commands.argument("time", IntegerArgumentType.integer(3, 60))
                        .then(Commands.argument("tex", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (Skill skill : SkillRegistry.getInstance().getSkills()) {
                                        builder.suggest(skill.getId(), Component.literal(skill.getName()));
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeRunWork(ctx, ""))
                                .then(Commands.argument("title", StringArgumentType.greedyString())
                                        .executes(ctx -> executeRunWork(ctx, StringArgumentType.getString(ctx, "title")))))));
        // v1.6.0：EntryAnims 指令移植
        event.getDispatcher().register(Commands.literal("entryanim")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("chaos").executes(ctx -> {
                    SkillsNetworking.sendEntryAnimation(ctx.getSource().getServer(), EntryAnimKind.CHAOS);
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已广播 CI 入场动画"), false);
                    return 1;
                }))
                .then(Commands.literal("goc").executes(ctx -> {
                    SkillsNetworking.sendEntryAnimation(ctx.getSource().getServer(), EntryAnimKind.GOC);
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已广播 GOC 入场动画"), false);
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    SkillsNetworking.stopEntryAnimation(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.literal("§a已停止入场动画"), false);
                    return 1;
                })));
        // v1.6.9：/startsound <目标选择器> <音效>
        event.getDispatcher().register(Commands.literal("startsound")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("@p");
                            builder.suggest("@s");
                            builder.suggest("@a");
                            builder.suggest("@e");
                            MinecraftServer server = ctx.getSource().getServer();
                            if (server != null) {
                                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                                    builder.suggest(player.getScoreboardName());
                                }
                            }
                            return builder.buildFuture();
                        })
                        .then(Commands.argument("sound", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (SoundPlayRegistry.SoundEntry entry : SoundPlayRegistry.getSounds()) {
                                        builder.suggest(entry.id(), Component.literal(entry.label()));
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(RxSkillsMod::executeStartSound))));
        LOGGER.info("[ForgeBreach] 指令已注册: /runwork、/entryanim chaos|goc|stop、/startsound");
    }

    /** /startsound 执行体：目标支持 @p/@s/@a/@e 或在线玩家名，音效支持 id/显示名。 */
    private static int executeStartSound(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String targetArg = StringArgumentType.getString(ctx, "target");
        String soundArg = StringArgumentType.getString(ctx, "sound");
        SoundPlayRegistry.SoundEntry entry = SoundPlayRegistry.findByInput(soundArg).orElse(null);
        if (entry == null) {
            ctx.getSource().sendFailure(Component.literal("§c未知音效：" + soundArg));
            return 0;
        }
        String target = SoundPlayRegistry.resolveTarget(ctx.getSource().getServer(), targetArg);
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("§c目标不在线或无效：" + targetArg));
            return 0;
        }
        try {
            int sent = SoundPlayService.playFollowing(ctx.getSource(), target, entry);
            if (sent < 0) {
                ctx.getSource().sendFailure(Component.literal("§c音效尚未注册：" + entry.eventId()));
                return 0;
            }
            if (sent == 0) {
                ctx.getSource().sendFailure(Component.literal("§c没有找到可播放的目标：" + target));
                return 0;
            }
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "§a音效播放（实时跟随目标）：" + entry.label() + " → " + target), false);
            LOGGER.info("[ForgeBreach] /startsound: sound={}, target={}, packets={}", entry.eventId(), target, sent);
            return 1;
        } catch (CommandSyntaxException e) {
            ctx.getSource().sendFailure(Component.literal("§c目标选择器无效：" + e.getMessage()));
            return 0;
        }
    }

    /** /runwork 执行体：title 为空表示不渲染文字（读条仅图片+进度条）。 */
    private static int executeRunWork(CommandContext<CommandSourceStack> ctx, String title) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int seconds = IntegerArgumentType.getInteger(ctx, "time");
        String tex = StringArgumentType.getString(ctx, "tex");
        SkillsNetworking.sendRunWorkStart(player, seconds, tex, title);
        ctx.getSource().sendSuccess(
                () -> Component.literal("§a读条动画已触发：" + seconds + " 秒，图标 " + tex
                        + (title == null || title.isEmpty() ? "" : "，标题 " + title)), false);
        return 1;
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // 注册网络通道与全部数据包（必须在 enqueueWork 中完成，避免注册表并发问题）
        event.enqueueWork(SkillsNetworking::register);
        // v1.7.3：任意地点枪械改装独立通道；仅整合包存在 TaCZ 时注册，避免缺少依赖时报错
        if (ModList.get().isLoaded("tacz")) {
            event.enqueueWork(GunRefitNetworking::register);
        }
        LOGGER.info("[ForgeBreach] 模组已加载 v1.7.9（Forge 1.20.1），技能槽固定 4 个（R/G/Z/B）、技能池 14 个；v1.7.9 技能槽由「一个技能一个按键、最多 14 个」收敛为固定 4 个，旧存档超出 4 个的技能会被截断；v1.7.8 修复 Fumo 摆件贴图 UV 岛外纯黑空隙在缩小采样时渗回岛内导致的黑色碎斑/拉丝（贴图岛外改为最近岛内颜色扩散填充）；v1.7.7 修复 1.7.6 的 Fumo 几何放在 geo/ 下被 GeckoLib 资源扫描解析导致整次资源重载失败（字体/音效全部丢失）的问题，几何改放 fumomesh/；v1.7.6 新增 7 个 Fumo 摆件方块（poly_mesh 1:1 三角面、碰撞箱按模型顶点范围、右键可交互暂无效果）；v1.7.3 新增任意地点枪械改装（X 键，全部已注册且该枪可安装的配件可直接装卸，不消耗背包配件）；v1.7.4 混沌分裂者指挥官自带全类型创造弹药箱；v1.7.5 补齐 YSM 模型映射（无对应模型角色回退 default，scp811 暂未启用，sci_speedwone 不启用）；控制面板支援刷新（CI/GOC）、观察者角色、死亡复活旁观者模式、EntryAnims 入场动画与阵营音乐；观察者回退正版皮肤，入场动画隐藏 HUD/聊天栏/物品栏与本地模型，动画全屏铺满且 CI 警告条始终居中；角色纸位于 slot 17；控制面板音效播放 + /startsound（音效实时跟随目标；新增 MTF-start，SCP-079 更名为 C-D-start）");
    }

    /** 注册炮台与诡雷实体属性：50 血量、不移动、免疫击退（MOD 总线事件，必须在实体类型注册后生效）。 */
    private void onAttributeCreate(EntityAttributeCreationEvent event) {
        event.put(TURRET_ENTITY.get(), TurretEntity.createAttributes().build());
        event.put(CLAYMORE_ENTITY.get(), ClaymoreEntity.createAttributes().build());
    }

    /** 服务端每 tick 驱动 SCP-173 定身/眨眼状态机、位置黑入心流状态机、黑洞手雷投掷物状态机、肘击定身/处决状态机与暴怒状态机。 */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        Scp173Manager.getInstance().tick(server);
        PositionHackManager.getInstance().tick(server);
        InvisibilityCloakManager.getInstance().tick(server);
        BlackHoleGrenadeManager.getInstance().tick(server);
        ElbowStrikeManager.getInstance().tick(server);
        BindingManager.getInstance().tick(server);
        FuryManager.getInstance().tick(server);
        // 每 tick 保障 SCP-912 角色常驻抗性提升 IV（无限时长；效果被覆盖/消失后立即补上；
        // 暴怒激活期间跳过，避免覆盖暴怒提供的强化状态，暴怒结束后的下一 tick 自动补回抗性提升 IV）
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if ("SCP-912".equals(PlayerRoleManager.getInstance().getRole(sp.getUUID()))
                    && !FuryManager.getInstance().isActive(sp.getUUID())) {
                MobEffectInstance cur = sp.getEffect(MobEffects.DAMAGE_RESISTANCE);
                if (cur == null || cur.getAmplifier() != 3 || cur.getDuration() != -1) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 3, false, false, true));
                }
            }
        }
        // 每 tick 保障「特异事故处 渗透者」角色常驻速度 II 与抗性提升 II（无限时长；效果被覆盖/消失后立即补上）
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if ("特异事故处 渗透者".equals(PlayerRoleManager.getInstance().getRole(sp.getUUID()))) {
                MobEffectInstance speed = sp.getEffect(MobEffects.MOVEMENT_SPEED);
                if (speed == null || speed.getAmplifier() != 1 || speed.getDuration() != -1) {
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, -1, 1, false, false, true));
                }
                MobEffectInstance res = sp.getEffect(MobEffects.DAMAGE_RESISTANCE);
                if (res == null || res.getAmplifier() != 1 || res.getDuration() != -1) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 1, false, false, true));
                }
                MobEffectInstance strength = sp.getEffect(MobEffects.DAMAGE_BOOST);
                if (strength == null || strength.getAmplifier() != 2 || strength.getDuration() != -1) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, -1, 2, false, false, true));
                }
            }
        }
        // 每 tick 保障「混沌分裂者 重装」角色常驻抗性提升 III（无限时长；效果被覆盖/消失后立即补上）
        // v1.5.1：绝对抗性技能（V，amplifier=4，持续120 tick）生效期间跳过保障，让其自然持续 6 秒不被覆盖
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if ("混沌分裂者 重装".equals(PlayerRoleManager.getInstance().getRole(sp.getUUID()))) {
                MobEffectInstance res = sp.getEffect(MobEffects.DAMAGE_RESISTANCE);
                if (res == null || (res.getAmplifier() == 2 && res.getDuration() != -1)
                        || (res.getAmplifier() != 2 && res.getAmplifier() != 4)) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 2, false, false, true));
                }
            }
        }
        // 每 tick 保障「GOC 重装士兵」常驻抗性提升 II（无限时长；绝对抗性 V 生效期间跳过，避免覆盖）
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if ("GOC 重装士兵".equals(PlayerRoleManager.getInstance().getRole(sp.getUUID()))) {
                MobEffectInstance res = sp.getEffect(MobEffects.DAMAGE_RESISTANCE);
                if (res == null || (res.getAmplifier() == 1 && res.getDuration() != -1)
                        || (res.getAmplifier() != 1 && res.getAmplifier() != 4)) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, -1, 1, false, false, true));
                }
            }
        }
        // 每 0.5 秒保障所有在线玩家背包主存储区右上角格（slot 17）常驻角色纸（被拿走/取出后自动恢复）
        if (server.getTickCount() % 10 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                ensureRolePaper(sp);
            }
        }
        // 每秒同步一次控制面板权限：只有服务器 OP 能在客户端按 M 打开管理页；技能快捷键不受影响
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                SkillsNetworking.sendPanelAccess(sp, sp.hasPermissions(2));
            }
        }
    }

    /** 玩家加入：初始化默认技能与默认角色分配，并广播技能/角色同步（含新玩家本人）。 */
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            // 先清除上次会话可能残留的技能分配（异常退出场景），避免重进世界自动继承暴怒(fury)等角色技能；
            // 「未分配」角色（进入世界默认角色）不再自动给予/保留技能（ensureDefault 按角色判断，未分配技能为空）；
            // 非未分配角色仍补默认血怒(rage)；管理面板手动设置的 fury（SetRolePacket）不经过登录事件，不受影响
            PlayerSkillManager.getInstance().remove(sp.getUUID());
            PlayerSkillManager.getInstance().ensureDefault(sp.getUUID());
            PlayerRoleManager.getInstance().ensureDefault(sp.getUUID());
            ensureRolePaper(sp);
            SkillsNetworking.broadcastSync(sp.server);
            SkillsNetworking.broadcastRoleSync(sp.server);
            SkillsNetworking.sendPanelAccess(sp, sp.hasPermissions(2));
            RxSkillsMod.LOGGER.info("[RxSkills] 玩家 {} 加入，默认分配技能/角色并广播同步",
                    sp.getName().getString());
        }
    }

    /**
     * v1.6.0：死亡并复活后立即转为「观察者」+ 旁观模式，参与「支援刷新」。
     * 末地传送门通关返回不属于死亡复活，不处理。
     */
    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer sp) {
            boolean assigned = RoleAssignmentService.assignRole(
                    sp.server, sp, RoleAssignmentService.OBSERVER_ROLE);
            if (assigned) {
                SkillsNetworking.broadcastSync(sp.server);
                SkillsNetworking.broadcastRoleSync(sp.server);
                sp.displayClientMessage(Component.literal(
                        "§e【观察者】你已死亡并复活，当前为旁观模式；可参与控制面板的支援刷新"), false);
                RxSkillsMod.LOGGER.info("[RxSkills] 玩家 {} 复活后转为观察者", sp.getScoreboardName());
            }
        }
    }

    /**
     * v1.6.0：观察者若离开旁观模式（手动切生存/创造等），角色纸自动改回「未分配」。
     * 支援刷新会先写角色再切生存，因此不会被这里误重置。
     */
    @SubscribeEvent
    public void onGameModeChange(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (event.getNewGameMode() == GameType.SPECTATOR) {
            return;
        }
        if (RoleAssignmentService.OBSERVER_ROLE.equals(
                PlayerRoleManager.getInstance().getRole(sp.getUUID()))) {
            PlayerRoleManager.getInstance().setRole(sp.getUUID(), PlayerRoleManager.UNASSIGNED);
            ensureRolePaper(sp);
            SkillsNetworking.broadcastRoleSync(sp.server);
            sp.displayClientMessage(Component.literal(
                    "§e【观察者】你已离开旁观模式，角色自动改为「未分配」"), false);
            RxSkillsMod.LOGGER.info("[RxSkills] 玩家 {} 离开旁观模式，角色重置为未分配",
                    sp.getScoreboardName());
        }
    }

    /** 玩家退出：清理技能分配、角色与 SCP-173/位置黑入/肘击/暴怒状态及冷却记录。 */
    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            UUID uuid = sp.getUUID();
            Scp173Manager.getInstance().remove(uuid);
            PositionHackManager.getInstance().remove(uuid);
            InvisibilityCloakManager.getInstance().remove(sp);
            ElbowStrikeManager.getInstance().remove(uuid);
            FuryManager.getInstance().remove(uuid);
            SentryTurretManager.getInstance().remove(uuid);
            ClaymoreManager.getInstance().remove(uuid);
            PlayerSkillManager.getInstance().remove(uuid);
            PlayerRoleManager.getInstance().remove(uuid);
            SkillCooldownManager.getInstance().remove(uuid);
        }
    }

    /**
     * v1.2.7 哨戒炮台拾取：拥有哨戒炮台技能且剩余次数为 0 的玩家右键炮台实体 → 移除炮台并恢复次数 1。
     * v1.3.1 诡雷回收：拥有诡雷技能且剩余次数小于上限（3）的玩家右键诡雷实体 → 移除诡雷并次数 +1（上限 3）。
     * 只在服务端处理并校验条件（客户端事件直接放行，避免重复拾取/重复加次）。
     */
    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // 哨戒炮台：拥有技能且剩余次数为 0 才允许拾取；成功拾取后取消原交互（避免再次触发实体交互）
        if (event.getTarget() instanceof TurretEntity turret) {
            if (SentryTurretManager.getInstance().tryPickup(player, turret)) {
                event.setCanceled(true);
            }
            return;
        }
        // 诡雷：拥有技能且剩余次数小于上限（3）才允许回收；成功回收后取消原交互
        if (event.getTarget() instanceof ClaymoreEntity claymore) {
            if (ClaymoreManager.getInstance().tryPickup(player, claymore)) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * 角色纸保障：确保玩家背包主存储区右上角格子（PlayerScreenHandler slot 17，
     * 主背包第 1 行第 9 列）常驻一张原版“纸”，自定义物品名 = 玩家当前角色名（未分配玩家为「未分配」）；
     * 纸被拿走/取出（槽位为空）后自动重新放入；槽内为纸时同步刷新角色名。
     */
    public static void ensureRolePaper(ServerPlayer player) {
        if (player == null) {
            return;
        }
        String role = PlayerRoleManager.getInstance().getRole(player.getUUID());
        Slot roleSlot = player.inventoryMenu.getSlot(17); // 主背包第1行第9列（右上角）
        ItemStack stack = roleSlot.getItem();
        if (stack.isEmpty()) {
            ItemStack paper = new ItemStack(Items.PAPER);
            paper.setHoverName(Component.literal(role));
            roleSlot.set(paper);
        } else if (stack.getItem() == Items.PAPER) {
            boolean nameMatches = stack.hasCustomHoverName() && role.equals(stack.getHoverName().getString());
            if (!nameMatches) {
                stack.setHoverName(Component.literal(role));
                // 仅改 ItemStack NBT 不会触发槽位同步，必须标记 Slot 脏，
                // ScreenHandler 下一轮 sendContentUpdates 才会把新纸名推送给客户端。
                roleSlot.setChanged();
            }
        }
    }
}
