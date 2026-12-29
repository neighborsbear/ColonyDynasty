package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.world.Horses;
import com.neighborsbear.colonydynasty.world.Kingdom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import com.neighborsbear.colonydynasty.world.PlayerService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;

import java.util.UUID;

/**
 * 시작 왕국을 만들고 지킨다. 부수거나 놓을 수 없고, 태그에 적힌 블록만 쓸 수 있다.
 * 벽에는 태그에 적힌 것을 걸 수 있고, 건 사람만 뗄 수 있다.
 */
final class KingdomEvents {
    /** 왕국에서 우클릭해 쓸 수 있는 블록. */
    private static final TagKey<Block> USABLE = TagKey.create(Registries.BLOCK, Ids.of(ColonyDynasty.MOD_ID, "kingdom_usable"));
    /** 왕국에 걸거나 놓을 수 있는 아이템. */
    private static final TagKey<Item> PLACEABLE = TagKey.create(Registries.ITEM, Ids.of(ColonyDynasty.MOD_ID, "kingdom_placeable"));
    private static final String OWNER = "colonydynasty_owner";
    private static final String GIVER = "colonydynasty_giver";

    /** 방금 벽에 무언가를 걸려고 한 사람. 같은 틱에 나타난 것이 그 사람의 것이다. */
    private static UUID hanger;
    private static long hung;

    private KingdomEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener((LevelEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                Kingdom.load(level);
            }
        });
        bus.addListener((SleepFinishedTimeEvent event) -> {
            // 잠으로 건너뛴 밤도 아이의 시간에 든다
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                PlayerService.slept(level.getServer(), event.getNewTime() - level.getDayTime());
            }
        });
        bus.addListener((LevelEvent.CreateSpawnPosition event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && Kingdom.create(level, event.getSettings())) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, (BlockEvent.BreakEvent event) -> {
            if (event.getPlayer() instanceof ServerPlayer player && guarded(player, event.getPos())) {
                event.setCanceled(true);
                refuse(player);
            }
        });
        bus.addListener(EventPriority.HIGH, (BlockEvent.EntityPlaceEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && guarded(player, event.getPos()) && !player.getMainHandItem().is(PLACEABLE) && !player.getOffhandItem().is(PLACEABLE)) {
                event.setCanceled(true);
                refuse(player);
            }
        });
        bus.addListener((BlockEvent.FarmlandTrampleEvent event) -> {
            if (event.getLevel() instanceof ServerLevel level && guarded(level, event.getPos())) {
                event.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGH, KingdomEvents::onUse);
        bus.addListener(EventPriority.HIGH, (PlayerInteractEvent.RightClickItem event) -> {
            // 양동이는 블록을 누르지 않고도 물을 놓는다
            if (event.getEntity() instanceof ServerPlayer player && event.getItemStack().getItem() instanceof BucketItem
                    && player.pick(8, 1, true) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && guarded(player, hit.getBlockPos())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                refuse(player);
            }
        });
        // 마구간의 말은 마을이 깨어날 때 장부에서 다시 나온다. 저장된 것까지 돌아오면 두 마리가 된다
        bus.addListener(EventPriority.HIGH, (EntityJoinLevelEvent event) -> {
            if (event.loadedFromDisk() && Horses.forSale(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        // 사기 전에는 먹이거나 타거나 끌 수 없다
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract event) -> {
            if (event.getEntity() instanceof ServerPlayer player && Horses.forSale(event.getTarget())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    Horses.look(player, (AbstractHorse) event.getTarget());
                }
            }
        });
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent event) -> {
            if (Horses.forSale(event.getTarget())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (hanger != null && event.getEntity() instanceof HangingEntity && event.getLevel() instanceof ServerLevel level && level.getGameTime() == hung) {
                event.getEntity().getPersistentData().putUUID(OWNER, hanger);
            }
        });
        bus.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract event) -> {
            if (event.getEntity() instanceof ServerPlayer player && !mayTouch(player, event.getTarget(), true)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                refuse(player);
            }
        });
        bus.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteractSpecific event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof ArmorStand && guarded(player, event.getTarget().blockPosition())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                refuse(player);
            }
        });
        bus.addListener(EventPriority.HIGH, (AttackEntityEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && !mayTouch(player, event.getTarget(), false)) {
                event.setCanceled(true);
                refuse(player);
            }
        });
        bus.addListener((ProjectileImpactEvent event) -> {
            if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof HangingEntity
                    && hit.getEntity().level() instanceof ServerLevel level && guarded(level, hit.getEntity().blockPosition())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((ExplosionEvent.Detonate event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                event.getAffectedBlocks().removeIf(pos -> guarded(level, pos));
                event.getAffectedEntities().removeIf(entity -> (entity instanceof HangingEntity || entity instanceof ArmorStand) && guarded(level, entity.blockPosition()));
            }
        });
        bus.addListener((EntityMobGriefingEvent event) -> {
            if (event.getEntity() != null && event.getEntity().level() instanceof ServerLevel level && guarded(level, event.getEntity().blockPosition())) {
                event.setCanGrief(false);
            }
        });
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !guarded(player, event.getPos()) && !guarded(player, event.getPos().relative(event.getFace()))) {
            return;
        }
        boolean usable = player.level().getBlockState(event.getPos()).is(USABLE);
        boolean placeable = event.getItemStack().is(PLACEABLE);
        if (!usable) {
            event.setUseBlock(TriState.FALSE);
        }
        if (!placeable) {
            event.setUseItem(TriState.FALSE);
        } else {
            hanger = player.getUUID();
            hung = player.level().getGameTime();
        }
        if (!usable && !placeable && event.getHand() == InteractionHand.MAIN_HAND && !event.getItemStack().isEmpty()) {
            refuse(player);
        }
    }

    /** 벽에 걸린 것과 갑옷 거치대를 건드려도 되는지. 그 밖의 것은 언제나 된다. */
    private static boolean mayTouch(ServerPlayer player, Entity target, boolean use) {
        if (!(target instanceof HangingEntity) && !(target instanceof ArmorStand) || !guarded(player, target.blockPosition())) {
            return true;
        }
        CompoundTag tag = target.getPersistentData();
        boolean owner = tag.hasUUID(OWNER) && tag.getUUID(OWNER).equals(player.getUUID());
        if (!(target instanceof ItemFrame frame)) {
            return owner || use && target instanceof HangingEntity;
        }
        if (use && frame.getItem().isEmpty()) {
            // 빈 액자에는 누구나 걸 수 있고, 건 것은 건 사람이나 액자의 주인만 뗀다
            tag.putUUID(GIVER, player.getUUID());
            return true;
        }
        return owner || !frame.getItem().isEmpty() && tag.hasUUID(GIVER) && tag.getUUID(GIVER).equals(player.getUUID());
    }

    /** 크리에이티브 모드의 운영자는 무엇이든 할 수 있다. */
    private static boolean guarded(ServerPlayer player, BlockPos pos) {
        return !(player.isCreative() && player.hasPermissions(2)) && guarded(player.serverLevel(), pos);
    }

    private static boolean guarded(ServerLevel level, BlockPos pos) {
        return ModConfig.startProtection() && Kingdom.holds(level, pos);
    }

    private static void refuse(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("why.colonydynasty.kingdom_guarded"), true);
    }
}
