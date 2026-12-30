package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.world.Families;
import net.neoforged.neoforge.event.enchanting.EnchantmentLevelSetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.BushBlock;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.world.Skills;
import com.neighborsbear.colonydynasty.world.Lifestyle;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import com.neighborsbear.colonydynasty.world.KoreanNames;
import com.neighborsbear.colonydynasty.world.NameMigration;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import java.util.Objects;
import net.minecraft.core.Direction;
import com.neighborsbear.colonydynasty.world.Cradles;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.compat.Photos;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.Goods;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.Guilds;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Money;
import com.neighborsbear.colonydynasty.world.Portraits;
import com.neighborsbear.colonydynasty.world.Residents;
import com.neighborsbear.colonydynasty.world.Rivals;
import com.neighborsbear.colonydynasty.world.Unions;
import com.neighborsbear.colonydynasty.world.Rumors;
import com.neighborsbear.colonydynasty.world.Views;
import com.neighborsbear.colonydynasty.world.Villages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.minecraft.world.phys.EntityHitResult;
import com.neighborsbear.colonydynasty.world.Downing;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import com.neighborsbear.colonydynasty.world.Signets;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.loading.FMLEnvironment;

/** 로더 이벤트. */
public final class ModEvents {
    private static final ResourceLocation TRADE_POST = Ids.of("ruralroutes", "trade_station");

    private ModEvents() {
    }

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            ColonyEvents.register();
        }));
        modBus.addListener(Net::register);
        // 설정 파일은 다른 스레드에서 읽히므로 서버의 차례에 이름을 맞춘다
        modBus.addListener((ModConfigEvent.Reloading event) -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> NameMigration.refresh(server));
            }
        });
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((AddReloadListenerEvent event) -> event.addListener(new Goods.Loader()));
        bus.addListener((AddReloadListenerEvent event) -> event.addListener(new KoreanNames.Reloader()));
        bus.addListener((RegisterCommandsEvent event) -> DynastyCommand.register(event.getDispatcher()));
        bus.addListener(ModEvents::onInteract);
        // 쓰러지거나 붙잡힌 플레이어는 때리지도 쓰지도 못한다. 전투 중의 죽을 상처는 먼저 쓰러짐으로 바꾼다
        bus.addListener(EventPriority.HIGHEST, (LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && Downing.onDeath(player, event.getSource())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((AttackEntityEvent event) -> {
            if (Downing.out(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock event) -> {
            if (Downing.out(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (Downing.out(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.RightClickItem event) -> {
            if (Downing.out(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((PlayerInteractEvent.EntityInteract event) -> {
            if (event.getEntity() instanceof ServerPlayer player && (Downing.out(player)
                    || event.getHand() == InteractionHand.MAIN_HAND && Downing.interact(player, event.getTarget()))) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
        bus.addListener((ServerStoppedEvent event) -> PlayerService.clear());
        world(bus);
        Class<PlayerEvent> photo = Photos.taken();
        if (photo != null) {
            bus.addListener(EventPriority.NORMAL, false, photo, (PlayerEvent event) -> {
                if (event.getEntity() instanceof ServerPlayer player) {
                    Portraits.onPhoto(player, Photos.photo(event));
                }
            });
            bus.addListener((ItemTooltipEvent event) -> {
                Portraits.describe(event.getItemStack(), event.getToolTip());
            });
        }
        bus.addListener((ItemTooltipEvent event) -> Money.describe(event.getItemStack(), event.getToolTip()));
        bus.addListener((ItemTooltipEvent event) -> Wares.describe(event.getItemStack(), event.getToolTip()));
        bus.addListener((ItemTooltipEvent event) -> Kits.describe(event.getItemStack(), event.getToolTip()));
        // 마비 화살이 맞으면 약 기운을 준다
        bus.addListener((ProjectileImpactEvent event) -> {
            if (!event.getProjectile().level().isClientSide && event.getRayTraceResult() instanceof EntityHitResult hit) {
                Downing.arrowHit(event.getProjectile(), hit.getEntity());
            }
        });
        // 웅크리고 땅을 우클릭하면 안고 있던 아기를 내려놓는다
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity().isShiftKeyDown() && Cradles.carried(event.getEntity()) != null) {
                if (event.getEntity() instanceof ServerPlayer player) {
                    Cradles.putDown(player, event.getPos().relative(Objects.requireNonNullElse(event.getFace(), Direction.UP)).getCenter().subtract(0, 0.5, 0));
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
        // 묻기를 기다리지 않고 외형을 먼저 보낸다. 늦으면 시민이 잠깐 다른 모습으로 보인다
        bus.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Views.showLook(player, event.getTarget());
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Cradles.putDown(player, player.position());
            }
        });
        bus.addListener((EntityMountEvent event) -> {
            if (event.isDismounting()) {
                Cradles.onDismount(event.getEntityMounting(), event.getEntityBeingMounted());
            }
        });
        bus.addListener((ServerAboutToStartEvent event) -> NameMigration.refresh(event.getServer()));
        bus.addListener((ServerStartedEvent event) -> {
            // 마을이 다 불려 온 뒤에 한 번 더 맞춘다
            NameMigration.refresh(event.getServer());
            if (!ModConfig.mcaVillagers()) {
                McaBridge.keepBooks(false);
            }
        });
        KingdomEvents.register(bus);
        life(bus);
        // 다른 모드가 죽음을 취소할 수 있으므로 마지막에 듣는다
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && !event.isCanceled()) {
                PlayerService.onDeath(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PlayerService.onRespawn(player);
                Downing.login(player);
                CourtService.remind(player);
                Families.onLogin(player);
                Guilds.onLogin(player);
                Rivals.remind(player);
                Unions.remind(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PlayerService.onRespawn(player);
                Signets.returnAfterDeath(player);
            }
        });
        // 죽을 때 지금의 인장은 떨어지지 않게 빼 두고, 되살아날 때 돌려준다
        bus.addListener((LivingDropsEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Signets.keepForDeath(player, event.getDrops());
            }
        });
        bus.addListener((PlayerEvent.Clone event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getOriginal() instanceof ServerPlayer original) {
                Signets.carry(original, player);
            }
        });
        bus.addListener((PlayerEvent.NameFormat event) -> {
            String name = event.getEntity() instanceof ServerPlayer player
                    ? player.server == null ? null : PlayerService.displayName(player)
                    : event.getEntity().level().isClientSide ? ClientViews.nameOf(event.getEntity().getUUID()) : null;
            if (name != null) {
                event.setDisplayname(Component.literal(name));
            }
        });
        // 접속자 목록에는 누구인지 알 수 있게 원래 이름도 함께 쓴다
        bus.addListener((PlayerEvent.TabListNameFormat event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.server != null) {
                String name = PlayerService.displayName(player);
                if (name != null) {
                    event.setDisplayName(Component.literal(name + " (" + player.getGameProfile().getName() + ")"));
                }
            }
        });
        bus.addListener((ServerTickEvent.Post event) -> {
            PlayerService.everyTick(event.getServer());
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientEvents.register(modBus, container);
        }
    }

    /** 플레이어의 능력과 버릇이 되는 일. */
    private static void life(IEventBus bus) {
        bus.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Lifestyle.onWork(player);
                Skills.practice(player, Skill.Dexterity, 2);
            }
        });
        bus.addListener((LivingEntityUseItemEvent.Finish event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.getFoodData().getFoodLevel() > 0) {
                int nutrition = StackData.nutrition(event.getItem(), player);
                if (nutrition > 0) {
                    Lifestyle.onEat(player, nutrition);
                }
            }
        });
        bus.addListener((PlayerWakeUpEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Lifestyle.onWake(player);
            }
        });
        // 학식이 높으면 같은 일에서도 더 배우고, 마법 부여가 더 잘 된다
        bus.addListener((PlayerXpEvent.PickupXp event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                int value = event.getOrb().value;
                double more = value * 0.4 * Skills.merit(player, Aptitude.LEARNING);
                player.giveExperiencePoints((int) more + (player.getRandom().nextDouble() < more - (int) more ? 1 : 0));
                Skills.practice(player, Skill.Knowledge, value * 0.3);
            }
        });
        bus.addListener((EnchantmentLevelSetEvent event) -> {
            if (event.getEnchantLevel() > 0 && event.getLevel() instanceof ServerLevel level && level.getNearestPlayer(event.getPos().getX(), event.getPos().getY(), event.getPos().getZ(), 8, false) instanceof ServerPlayer player) {
                event.setEnchantLevel(Math.max(event.getEnchantLevel(), Math.min(30, event.getEnchantLevel() + (int) Math.round(6 * Skills.merit(player, Aptitude.LEARNING)))));
            }
        });
        bus.addListener((PlayerXpEvent.LevelChange event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getLevels() < 0) {
                Skills.practice(player, Skill.Mana, -6 * event.getLevels());
            }
        });
    }

    /** 이웃 마을을 찾고, 플레이어가 한 일을 알아챈다. */
    private static void world(IEventBus bus) {
        bus.addListener((ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                Lands.onChunk(level, event.getChunk());
            }
        });
        // Rural Routes의 무역소. 그 마을이 당신을 미워하면 열어 주지 않는다
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getEntity() instanceof ServerPlayer player && TRADE_POST.equals(BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock()))
                    && !Lands.serves(player, event.getPos())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    player.displayClientMessage(Component.translatable("why.colonydynasty.land_hates"), true);
                }
            }
        });
        bus.addListener((BlockEvent.EntityPlaceEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer) {
                Villages.onEdit(level, event.getPos(), true);
                Lifestyle.onWork((ServerPlayer) event.getEntity());
                Skills.practice((ServerPlayer) event.getEntity(), Skill.Creativity, 0.4);
            }
        });
        bus.addListener((BlockEvent.BreakEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level && event.getPlayer() instanceof ServerPlayer) {
                Villages.onEdit(level, event.getPos(), false);
                Lifestyle.onWork((ServerPlayer) event.getPlayer());
                Skills.practice((ServerPlayer) event.getPlayer(), event.getState().getBlock() instanceof BushBlock ? Skill.Focus : event.getPos().hashCode() % 2 == 0 ? Skill.Strength : Skill.Stamina, 0.5);
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (event.getSource().getEntity() instanceof ServerPlayer player) {
                Residents.onKill(player, event.getEntity());
                if (event.getEntity() instanceof Enemy) {
                    Lifestyle.onKill(player);
                }
                Skills.practice(player, Skill.Athletics, 4);
                Skills.practice(player, Skill.Agility, 3);
                if (event.getEntity() instanceof ServerPlayer victim) {
                    Rivals.onKill(player, victim);
                }
            }
        });
    }

    /** 시민은 우클릭하면 자기 화면을 연다. 그보다 먼저 가로챈다. */
    private static void onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player) {
            Rumors.onTalk(player, event.getTarget());
            Gaze.remember(player, event.getTarget());
        }
        if (Cradles.uses(event.getEntity(), event.getTarget())) {
            if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player) {
                Cradles.use(player, event.getTarget());
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!ItemActions.accepts(event.getItemStack(), event.getTarget())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            ItemActions.use(player, event.getItemStack(), event.getTarget());
        }
    }
}
