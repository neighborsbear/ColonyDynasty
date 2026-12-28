package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.items.ModTags;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingStable;
import com.minecolonies.core.entity.other.cavalry.CavalryHorseEntity;
import com.neighborsbear.colonydynasty.compat.HorseMod;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.core.Coin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MineColonies의 마구간지기가 군마만이 아니라 모든 말을 돌보게 한다. 주인이 있는 말은 군마로 만들지 않고,
 * 다친 말과 새끼를 먹이고, 군마로 쓰지 않는 말은 하루에 한 마리씩 판다.
 */
public final class StableCare {
    /** 마구간지기의 일에 더하는 상태. */
    public enum State implements IAIState {
        TEND, SELL;

        @Override
        public boolean isOkayToEat() {
            return true;
        }
    }

    /** 먹이 하나로 새끼가 자라는 초. */
    private static final int GROWTH = 60;
    /** 같은 새끼를 다시 먹일 때까지의 틱. */
    private static final int HUNGRY = 1200;
    private static final String FED = "colonydynasty_fed";

    /** 마구간마다 마지막으로 말을 판 날. */
    private static final Map<BlockPos, Long> SOLD = new HashMap<>();

    private StableCare() {
    }

    static void clear() {
        SOLD.clear();
    }

    public static boolean on() {
        return switch (ModConfig.stableCare()) {
            case MOD -> HorseMod.loaded();
            case ALWAYS -> true;
            case NEVER -> false;
        };
    }

    /** 마구간지기가 끌고 가거나 군마로 만들면 안 되는 말인지. */
    public static boolean kept(Entity horse) {
        return Horses.forSale(horse) || on() && horse instanceof AbstractHorse one && !(horse instanceof CavalryHorseEntity)
                && (one.isTamed() && one.getOwnerUUID() != null || HorseMod.undead(one));
    }

    /** 군마가 될 수 없는 말인지. 말 모드의 당나귀와 노새는 말의 한 종류라 그냥 두면 군마가 된다. */
    public static boolean unfit(Entity horse) {
        return kept(horse) || on() && HorseMod.donkey(horse);
    }

    /** 먹이가 필요한 말. 군마는 MineColonies가 따로 돌본다. 없으면 null. */
    public static AbstractHorse needy(List<? extends Animal> animals) {
        for (Animal animal : animals) {
            if (animal instanceof AbstractHorse horse && !(horse instanceof CavalryHorseEntity) && !Horses.forSale(horse) && horse.isAlive()
                    && (horse.getHealth() < horse.getMaxHealth() || horse.isBaby() && horse.level().getGameTime() >= horse.getPersistentData().getLong(FED))) {
                return horse;
            }
        }
        return null;
    }

    /** 손에 든 먹이 하나를 먹인다. 먹이가 없으면 false. */
    public static boolean feed(IItemHandler bag, LivingEntity keeper, AbstractHorse horse) {
        int slot = 0;
        while (slot < bag.getSlots() && !bag.getStackInSlot(slot).is(ModTags.feed)) {
            slot++;
        }
        if (slot == bag.getSlots() || bag.extractItem(slot, 1, false).isEmpty()) {
            return false;
        }
        horse.heal(horse.getMaxHealth() * 0.2F);
        if (horse.isBaby()) {
            horse.ageUp(GROWTH);
        }
        horse.getPersistentData().putLong(FED, horse.level().getGameTime() + HUNGRY);
        keeper.swing(InteractionHand.MAIN_HAND);
        horse.level().broadcastEntityEvent(horse, (byte) 18);
        horse.playSound(SoundEvents.HORSE_EAT, 1, 1);
        return true;
    }

    /** 팔 말. 아직 군마를 더 둘 수 있으면 군마가 될 말은 남긴다. 없으면 null. */
    public static AbstractHorse surplus(BuildingStable stable, List<? extends Animal> animals, boolean full) {
        if (SOLD.getOrDefault(stable.getPosition(), -1L) >= today(stable)) {
            return null;
        }
        for (Animal animal : animals) {
            if (animal instanceof AbstractHorse horse && !(horse instanceof CavalryHorseEntity) && !kept(horse) && !horse.isTamed() && horse.isAlive() && !horse.isBaby()
                    && !horse.hasCustomName() && !horse.isVehicle() && !horse.isLeashed() && (full || unfit(horse))) {
                return horse;
            }
        }
        return null;
    }

    /** 지나가는 상인에게 판다. 값은 말 상인에게서 살 때의 절반이고 마구간지기가 받는다. */
    public static void sell(BuildingStable stable, IItemHandler bag, AbstractHorse horse) {
        int price = Math.max(1, Horses.price(horse) / 2);
        List<ItemStack> coins = Money.stacks(price * (long) Coin.GOLD.value);
        if (coins.stream().anyMatch(stack -> !ItemHandlerHelper.insertItemStacked(bag, stack, true).isEmpty())) {
            return;
        }
        coins.forEach(stack -> ItemHandlerHelper.insertItemStacked(bag, stack, false));
        SOLD.put(stable.getPosition(), today(stable));
        Component told = Component.translatable("message.colonydynasty.horse_sold", horse.getType().getDescription(), Money.gold(price));
        CourtService.managers(stable.getColony()).forEach(player -> player.sendSystemMessage(told));
        horse.discard();
    }

    private static long today(BuildingStable stable) {
        return Stories.day(((ServerLevel) stable.getColony().getWorld()).getServer());
    }
}
