package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.compat.HorseMod;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 이웃 마을의 말 상인. 마구간의 말은 마을이 깨어 있는 동안만 나와 있고, 그 모습은 장부에 적어 두어 언제 가도 같은 말이다.
 * 사기 전에는 누구도 만지거나 끌고 갈 수 없다. 팔린 칸은 며칠 뒤에 다시 찬다.
 */
public final class Horses {
    /** 언제 말 상인이 있는지. */
    public enum Trade {
        /** 말 모드가 있을 때만. */
        MOD,
        /** 언제나. 말 모드가 없으면 바닐라의 말을 판다. */
        ALWAYS,
        NEVER
    }

    private static final String SALE = "colonydynasty_sale";
    /** 팔린 칸이 다시 차는 날수. */
    private static final int RESTOCK = 4;
    /** 칸의 가운데에서 이보다 멀어지면 제자리로 돌려놓는다. */
    private static final double STRAY = 2.4;
    private static final double REACH = 8;

    /** 지금 나와 있는 말. 열쇠는 장부의 것과 같다. */
    private static final Map<String, AbstractHorse> OUT = new HashMap<>();
    /** 플레이어가 마지막으로 살펴본 말. */
    private static final Map<UUID, UUID> LOOKED = new HashMap<>();

    private Horses() {
    }

    static void clear() {
        OUT.clear();
        LOOKED.clear();
    }

    /** 이 마을에 말 상인이 있을 수 있는지. */
    public static boolean trades(Land land) {
        Trade trade = ModConfig.horseTrade();
        return (land.start || land.scale.compareTo(Scale.TOWN) >= 0) && (trade == Trade.ALWAYS || trade == Trade.MOD && HorseMod.loaded());
    }

    private static boolean open(Land land) {
        return trades(land) && land.stable != null && land.stable.level > 0 && !land.ruined;
    }

    private static int stalls(Land land) {
        return land.start || land.scale.compareTo(Scale.CITY) >= 0 ? Stable.STALLS : Stable.STALLS - 1;
    }

    private static String key(Land land, int stall) {
        return land.id + "/" + stall;
    }

    // ---- 마구간 ----

    /** 말 상인이 설 자리. 지금은 설 수 없으면 null. */
    static BlockPos desk(ServerLevel level, Land land) {
        return open(land) && Villages.loaded(level, land.stable.x, land.stable.z, land.stable.width, land.stable.depth) ? Stable.desk(land.stable) : null;
    }

    /** 깨어 있는 마을의 마구간을 돌본다. */
    public static void tick(ServerLevel level, Land land) {
        if (!open(land)) {
            sleep(land);
            return;
        }
        if (!Villages.loaded(level, land.stable.x, land.stable.z, land.stable.width, land.stable.depth)) {
            return;
        }
        for (int stall = 0; stall < stalls(land); stall++) {
            BlockPos pos = Stable.stall(land.stable, stall);
            AbstractHorse horse = OUT.get(key(land, stall));
            if (horse == null || horse.isRemoved() || !horse.isAlive()) {
                enter(level, land, stall, pos);
            } else if (horse.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > STRAY * STRAY || horse.isPassenger() || horse.isLeashed()) {
                horse.stopRiding();
                horse.ejectPassengers();
                horse.dropLeash(true, false);
                horse.getNavigation().stop();
                horse.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            }
        }
    }

    /** 마을이 잠들거나 문을 닫았다. 말은 장부에만 남는다. */
    public static void sleep(Land land) {
        for (int stall = 0; stall < Stable.STALLS; stall++) {
            AbstractHorse horse = OUT.remove(key(land, stall));
            if (horse != null) {
                horse.discard();
            }
        }
    }

    private static void enter(ServerLevel level, Land land, int stall, BlockPos pos) {
        WorldData data = WorldData.get(level.getServer());
        String key = key(land, stall);
        CompoundTag saved = data.stalls.get(key);
        long today = Stories.day(level.getServer());
        if (saved != null && !saved.contains("horse") && today < saved.getLong("back")) {
            return;
        }
        AbstractHorse horse = saved != null && saved.contains("horse") && EntityType.create(saved.getCompound("horse"), level).orElse(null) instanceof AbstractHorse known ? known : null;
        if (horse == null) {
            horse = pick(level, land, stall, pos);
            if (horse == null) {
                return;
            }
            CompoundTag tag = new CompoundTag();
            horse.save(tag);
            saved = new CompoundTag();
            saved.put("horse", tag);
            data.stalls.put(key, saved);
            data.setDirty();
        }
        horse.getPersistentData().putString(SALE, key);
        horse.setInvulnerable(true);
        horse.setPersistenceRequired();
        horse.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        if (level.addFreshEntity(horse)) {
            OUT.put(key, horse);
        }
    }

    /** 새로 들여온 말. 크고 발전한 마을일수록 여러 마리 가운데 나은 말을 골라 온다. */
    private static AbstractHorse pick(ServerLevel level, Land land, int stall, BlockPos pos) {
        RandomSource random = level.random;
        HorseMod.Kind kind = stall == 0 || stall == 2 && random.nextInt(3) > 0 ? HorseMod.Kind.HORSE : random.nextInt(3) == 0 ? HorseMod.Kind.MULE : HorseMod.Kind.DONKEY;
        EntityType<?> type = HorseMod.breed(level, pos, kind, random);
        if (type == null) {
            if (ModConfig.horseTrade() != Trade.ALWAYS) {
                return null;
            }
            type = switch (kind) {
                case HORSE -> EntityType.HORSE;
                case DONKEY -> EntityType.DONKEY;
                case MULE -> EntityType.MULE;
            };
        }
        AbstractHorse best = null;
        int tries = 1 + land.scale.ordinal() + (land.growth > 60 ? 1 : 0);
        for (int i = 0; i < tries; i++) {
            if (!(type.create(level) instanceof AbstractHorse horse)) {
                return null;
            }
            horse.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            horse.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
            horse.setAge(0);
            horse.setHealth(horse.getMaxHealth());
            if (best == null || quality(horse) > quality(best)) {
                best = horse;
            }
        }
        return best;
    }

    // ---- 값 ----

    /** 1초에 달리는 칸 수. */
    private static double speed(AbstractHorse horse) {
        return horse.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 42.16;
    }

    /** 뛰어넘는 높이. */
    private static double jump(AbstractHorse horse) {
        double power = horse.getAttributeBaseValue(Attributes.JUMP_STRENGTH);
        return Math.max(0, -0.1817584952 * power * power * power + 3.689713992 * power * power + 2.128599134 * power - 0.343930367);
    }

    /** 바닐라 말의 범위에서 0은 가장 못한 말, 1은 가장 좋은 말. */
    private static double quality(AbstractHorse horse) {
        return (part(horse.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), 0.1125, 0.3375) + part(horse.getAttributeBaseValue(Attributes.JUMP_STRENGTH), 0.4, 1)
                + part(horse.getAttributeBaseValue(Attributes.MAX_HEALTH), 15, 30)) / 3;
    }

    private static double part(double value, double low, double high) {
        return Math.max(0, Math.min(1.2, (value - low) / (high - low)));
    }

    /** 금괴로 센 값. */
    public static int price(AbstractHorse horse) {
        double quality = quality(horse);
        return (int) Math.round(6 + 34 * quality * quality);
    }

    // ---- 사기 ----

    /** 아직 팔리지 않은 매물인지. */
    public static boolean forSale(Entity entity) {
        return entity instanceof AbstractHorse && entity.getPersistentData().contains(SALE);
    }

    /** 매물을 만졌다. 어떤 말인지 알려 주고 살 수 있게 한다. */
    public static void look(ServerPlayer player, AbstractHorse horse) {
        LOOKED.put(player.getUUID(), horse.getUUID());
        Land land = seller(player.server, horse);
        player.sendSystemMessage(Component.translatable("text.colonydynasty.horse", horse.getType().getDescription(), number(speed(horse)), number(jump(horse)),
                Math.round(horse.getMaxHealth() / 2), land == null ? Money.gold(price(horse)) : Money.at(player.server, land).text(price(horse) * Money.GOLD)).withStyle(ChatFormatting.GOLD).append(Texts.button("horse_buy", "/dynasty horse")));
    }

    /** 이 매물을 파는 마을. */
    private static Land seller(MinecraftServer server, AbstractHorse horse) {
        String key = horse.getPersistentData().getString(SALE);
        return WorldData.get(server).lands.get(UUID.fromString(key.substring(0, key.indexOf('/'))));
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** 마지막으로 살펴본 말을 산다. */
    public static boolean buy(ServerPlayer player) {
        UUID looked = LOOKED.get(player.getUUID());
        AbstractHorse horse = looked == null || !(player.serverLevel().getEntity(looked) instanceof AbstractHorse found) ? null : found;
        if (horse == null || !horse.isAlive() || !forSale(horse) || horse.distanceTo(player) > REACH) {
            return fail(player, Component.translatable("why.colonydynasty.horse_gone"));
        }
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        String key = horse.getPersistentData().getString(SALE);
        Land land = seller(server, horse);
        if (land == null || OUT.get(key) != horse) {
            return fail(player, Component.translatable("why.colonydynasty.horse_gone"));
        }
        Relation relation = land.relation(player.getUUID());
        if (relation.hostile()) {
            return fail(player, Component.translatable("why.colonydynasty.land_hates"));
        }
        if (Villages.folk(land).stream().noneMatch(t -> t.job == Folk.WRANGLER)) {
            return fail(player, Component.translatable("why.colonydynasty.horse_nobody"));
        }
        int price = price(horse);
        Money.Tender tender = Money.at(server, land);
        long cost = tender.money().charge(price * Money.GOLD);
        if (tender.purse(player) < cost) {
            return fail(player, Component.translatable("why.colonydynasty.gold", tender.text(cost)));
        }
        horse.getPersistentData().remove(SALE);
        horse.tameWithName(player);
        if (!horse.isTamed()) {
            // 말 모드가 길들이기를 막았다. 값을 받지 않는다
            horse.getPersistentData().putString(SALE, key);
            return fail(player, Component.translatable("why.colonydynasty.horse_refuses"));
        }
        Money.take(player, cost, tender);
        OUT.remove(key);
        LOOKED.remove(player.getUUID());
        horse.setInvulnerable(false);
        horse.setLeashedTo(player, true);
        CompoundTag empty = new CompoundTag();
        empty.putLong("back", Stories.day(server) + RESTOCK + player.getRandom().nextInt(3));
        data.stalls.put(key, empty);
        land.wealth += price;
        relation.change(1);
        data.setDirty();
        horse.playSound(SoundEvents.VILLAGER_YES, 1, 1);
        player.sendSystemMessage(Component.translatable("text.colonydynasty.horse_bought", horse.getType().getDescription(), tender.text(cost)).withStyle(ChatFormatting.GREEN));
        return true;
    }

    private static boolean fail(ServerPlayer player, Component why) {
        player.sendSystemMessage(why.copy().withStyle(ChatFormatting.RED));
        return false;
    }
}
