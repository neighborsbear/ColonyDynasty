package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Peace;
import com.neighborsbear.colonydynasty.core.Person;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Omen;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 플레이어와 이웃의 전쟁. 싸움은 하루에 한 번 숫자로 정하고, 플레이어가 있는 곳에서만 병사가 나온다. */
public final class Wars {
    /** 이보다 가까우면 국경을 맞댄 이웃이다. */
    static final double BORDER = 1500;
    private static final int TRUCE = 20;
    private static final Random RANDOM = new Random();

    private Wars() {
    }

    // ---- 힘 ----

    /** 플레이어가 싸움에 부를 수 있는 힘. */
    static double strength(ServerPlayer player) {
        return strength(player.server, player.getUUID());
    }

    static double strength(MinecraftServer server, UUID id) {
        WorldData data = WorldData.get(server);
        double power = 8;
        double marshal = 0;
        for (IColony colony : Nations.colonies(server, id)) {
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                power += citizen.isChild() ? 0 : citizen.getJob() != null && citizen.getJob().isGuard() ? 4 : 0.4;
            }
            marshal = Math.max(marshal, Offices.skill(DynastyData.get(server), colony, Office.MARSHAL));
        }
        for (Land land : data.lands.values()) {
            if (!land.ruined && id.equals(land.owner)) {
                power += land.army * (land.vassal ? 0.5 : land.tributary ? 0.2 : 0.6);
            } else if (!land.ruined && land.relations.containsKey(id) && (land.relations.get(id).allied || land.relations.get(id).homage)) {
                // 동맹이나 섬기는 이웃의 병사는 싸울 때 우리 편이다
                power += land.army * 0.35;
            }
        }
        return power * (1 + marshal);
    }

    /** 이웃의 힘. 섬기는 나라가 있으면 돕는다. */
    static double strength(WorldData data, Land land) {
        Land liege = land.liege == null ? null : data.lands.get(land.liege);
        return Math.max(1, land.army) + (liege == null || liege.ruined || liege.owner != null ? 0 : liege.army * 0.4);
    }

    // ---- 시작과 끝 ----

    static War.Cause cause(ServerPlayer player, Land land) {
        War.Cause base = land.relation(player.getUUID()).cause(Lands.distance(player, land), BORDER);
        // 잃은 땅이나 그 땅이 섬기는 이웃은 되찾을 명분이 있다. 다른 명분이 없을 때만 쓴다
        return base == War.Cause.NONE && claims(WorldData.get(player.server), player.getUUID(), land) ? War.Cause.LAND : base;
    }

    /** 이 플레이어가 이 땅을 되찾을 명분이 있는지. 잃은 땅 자신이나, 그 땅이 섬기는 이웃이다. */
    static boolean claims(WorldData data, UUID player, Land land) {
        return player.equals(land.former) || data.lands.values().stream().anyMatch(l -> land.id.equals(l.liege) && player.equals(l.former));
    }

    public static Result declare(ServerPlayer player, Land land, boolean defending) {
        WorldData data = WorldData.get(player.server);
        Relation relation = land.relation(player.getUUID());
        War.Cause cause = defending ? War.Cause.NONE : cause(player, land);
        relation.war = new War(cause, defending);
        relation.war.ticks = Life.DAY;
        relation.allied = false;
        // 이웃에게 싸움을 걸면 섬기기도 끝난다
        relation.homage = false;
        // 전쟁이 나면 동맹, 화친, 교역 약속은 모두 깨진다
        for (Treaties.Kind kind : Treaties.Kind.values()) {
            if (kind != Treaties.Kind.MARRIAGE) {
                Treaties.breakOff(player.server, kind, Signets.groupOf(player.server, player), Signets.groupOf(land));
            }
        }
        relation.change(-40);
        data.routes.removeIf(route -> route.player.equals(player.getUUID()) && route.stops.contains(land.id));
        if (!defending && cause == War.Cause.NONE) {
            relation.remember(Relation.Memory.UNJUST_WAR);
            Lands.gossip(data, player.getUUID(), land, -12, null);
        }
        data.setDirty();
        Stories.tell(player.server, defending ? "war_defend" : "war", land.name, PlayerService.nameOf(player));
        Component news = Component.translatable("message.colonydynasty." + (defending ? "war_defend" : "war"), land.name,
                Component.translatable("cause.colonydynasty." + cause.key())).withStyle(ChatFormatting.DARK_RED);
        everyone(player, news);
        return Result.ok("done");
    }

    /** 플레이어의 정착지 사람들과 플레이어에게 알린다. */
    static void everyone(ServerPlayer player, Component news) {
        List<IColony> colonies = Nations.colonies(player.server, player.getUUID());
        if (colonies.isEmpty()) {
            player.sendSystemMessage(news);
        } else {
            DynastyService.announce(colonies.get(0), news);
        }
    }

    /** 화평에 드는 금괴. 밀리고 있을수록 비싸다. 감옥에서 풀려날 때도 쓴다. */
    static int ransom(War war) {
        return war.score >= 30 ? 0 : 6 + Math.max(0, -war.score) / 5;
    }

    /** 싸움을 끝낸다. 날수만큼 다시 싸우지 않는다. */
    static void end(MinecraftServer server, Relation relation, int days) {
        relation.war = null;
        relation.truce = Stories.day(server) + days;
        WorldData.get(server).setDirty();
    }

    private static void end(MinecraftServer server, Relation relation) {
        end(server, relation, TRUCE);
    }

    // ---- 시간 ----

    /** PlayerService.INTERVAL마다 부른다. 접속한 플레이어의 전쟁만 흐른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            for (Land land : List.copyOf(data.lands.values())) {
                Relation relation = land.relations.get(player.getUUID());
                if (relation == null || relation.war == null || relation.war.fallen) {
                    continue;
                }
                if (land.ruined || land.owner != null) {
                    relation.war = null;
                    continue;
                }
                // 싸움 중에는 하루가 흐르지 않는다
                if (relation.war.battle != null) {
                    continue;
                }
                relation.war.ticks -= PlayerService.INTERVAL;
                data.setDirty();
                if (relation.war.ticks <= 0) {
                    battle(player, land, relation.war);
                } else if (player.level().dimension().location().toString().equals(land.dimension) && land.distance(player.getX(), player.getZ()) < Lands.RADIUS) {
                    defend(player, land);
                }
            }
        }
    }

    /** 하루의 싸움. */
    public static void battle(ServerPlayer player, Land land, War war) {
        WorldData data = WorldData.get(player.server);
        war.ticks = Life.DAY;
        if (ModConfig.distantBattles()) {
            War.Clash clash = war.fight(strength(player), strength(data, land), RANDOM);
            land.army *= 1 - clash.enemyLosses();
            everyone(player, Component.translatable("message.colonydynasty.battle_" + (clash.won() ? "won" : "lost"), land.name, String.format("%+d", war.score)).withStyle(clash.won() ? ChatFormatting.GOLD : ChatFormatting.RED));
            data.setDirty();
            if (!settle(player, land, war) && ModConfig.raids() && war.battles % 3 == 0) {
                raid(player, land);
            }
            return;
        }
        // 전장에 나가지 않으면 하루의 싸움은 점수만 3점 움직인다. 셋째 날마다 이웃이 쳐들어온다
        boolean won = RANDOM.nextDouble() < War.odds(strength(player), strength(data, land));
        war.score = Math.max(-War.END, Math.min(War.END, war.score + (won ? 3 : -3)));
        war.battles++;
        everyone(player, Component.translatable("message.colonydynasty.battle_" + (won ? "won" : "lost"), land.name, String.format("%+d", war.score)).withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED));
        data.setDirty();
        if (!settle(player, land, war) && ModConfig.raids() && war.battles % 3 == 0) {
            Result came = Battles.begin(player, land, Battle.Kind.DEFEND);
            if (came.success()) {
                everyone(player, Component.translatable("message.colonydynasty.raid", land.name, war.battle.start).withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    /** 전쟁이 끝났는지 본다. */
    static boolean settle(ServerPlayer player, Land land, War war) {
        if (war.won()) {
            war.fallen = true;
            WorldData.get(player.server).setDirty();
            Stories.tell(player.server, "land_fallen", land.name, PlayerService.nameOf(player));
            everyone(player, Component.translatable("message.colonydynasty.land_fallen", land.name).withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty world"))));
            Body.title(player, Component.translatable("message.colonydynasty.victory"), Component.literal(land.name));
            return true;
        }
        if (war.lost()) {
            lose(player, land);
            return true;
        }
        return false;
    }

    /** 졌다. 위신을 잃고, 다스리던 땅이 있으면 하나가 떨어져 나간다. */
    private static void lose(ServerPlayer player, Land land) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        end(server, land.relation(player.getUUID()));
        DynastyData dynasty = DynastyData.get(server);
        for (IColony colony : Nations.colonies(server, player.getUUID())) {
            House house = dynasty.state.houseOf(Citizens.key(colony));
            if (house != null) {
                DynastyService.lose(colony, dynasty, house, (int) Math.round(house.prestige * ModConfig.rules().crisisLoss() / 2), false);
                dynasty.setDirty();
            }
        }
        List<Land> held = data.lands.values().stream().filter(l -> player.getUUID().equals(l.owner)).toList();
        if (!held.isEmpty()) {
            Land lost = held.get(RANDOM.nextInt(held.size()));
            lost.owner = null;
            lost.tributary = false;
            lost.vassal = false;
            lost.former = player.getUUID();
            lost.liege = land.id;
            Stories.tell(server, "land_lost", lost.name, land.name);
        }
        land.wealth *= 1.3;
        Stories.tell(server, "war_lost", land.name, PlayerService.nameOf(player));
        everyone(player, Component.translatable("message.colonydynasty.war_lost", land.name).withStyle(ChatFormatting.DARK_RED));
    }

    /** 하루에 한 번. 사이가 아주 나쁜 이웃이 먼저 쳐들어올 수 있다. 접속한 플레이어만 겪는다. */
    static void newDay(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long today = Stories.day(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            homage(player, data, today);
            if (!ModConfig.raids() || Nations.colonies(server, player.getUUID()).isEmpty()
                    || data.lands.values().stream().anyMatch(l -> l.relations.containsKey(player.getUUID()) && l.relations.get(player.getUUID()).war != null)) {
                continue;
            }
            double own = strength(player);
            data.lands.values().stream().filter(l -> l.known && !l.ruined && !l.start && l.owner == null && l.relation(player.getUUID()).opinion <= -60
                    && !l.relation(player.getUUID()).homage && l.relation(player.getUUID()).truce <= today && Lands.distance(player, l) < 4000 && strength(data, l) > own * 0.5 && RANDOM.nextDouble() < 0.12)
                    .findFirst().ifPresent(l -> declare(player, l, true));
        }
    }

    /** 섬기는 이웃에게 열흘마다 금을 낸다. 접속한 플레이어만 겪는다. 밀려도 한 번만 낸다. 모자라면 마음이 준다. */
    public static void homage(ServerPlayer player, WorldData data, long today) {
        int citizens = Nations.colonies(player.server, player.getUUID()).stream().mapToInt(c -> c.getCitizenManager().getCurrentCitizenCount()).sum();
        for (Land land : data.lands.values()) {
            Relation relation = land.relations.get(player.getUUID());
            if (relation == null || !relation.homage || land.ruined || today - relation.homageDay < 10) {
                continue;
            }
            int due = Peace.tribute(citizens);
            int paid = Math.min(due, CourtService.gold(player));
            if (paid > 0) {
                CourtService.pay(player, paid);
                land.wealth += paid * 30.0;
            }
            if (paid < due) {
                relation.change(-10);
            }
            relation.homageDay = today;
            data.setDirty();
        }
    }

    /** 이웃이 무너지거나 다른 나라 땅이 되면 섬기기는 끝난다. */
    static void unhomage(Land land) {
        land.relations.values().forEach(r -> r.homage = false);
    }

    // ---- 이긴 뒤 ----

    /** 함락한 곳을 어떻게 할지. annex 다스린다, tribute 조공을 받는다, raze 파괴한다, spare 살려 준다. */
    public static Result decide(ServerPlayer player, Land land, String choice) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        UUID id = player.getUUID();
        Relation relation = land.relation(id);
        String name = PlayerService.nameOf(player);
        end(server, relation);
        long today = Stories.day(server);
        switch (choice) {
            case "annex" -> {
                take(server, land, id);
                land.loyalty = 20;
                // 섬기던 땅들도 함께 들어온다
                data.lands.values().stream().filter(l -> land.id.equals(l.liege)).forEach(l -> {
                    take(server, l, id);
                    l.loyalty = 30;
                });
                relation.remember(Relation.Memory.CONQUERED);
                relation.opinion = Math.max(-20, relation.opinion);
                Lands.gossip(data, id, land, -6, null);
            }
            case "tribute" -> {
                land.owner = id;
                land.tributary = true;
                land.vassal = false;
                land.former = null;
                land.taxed = today;
                land.liege = null;
                land.loyalty = 35;
                unhomage(land);
                relation.opinion = Math.max(-25, relation.opinion);
                Lands.gossip(data, id, land, -3, null);
            }
            case "vassal" -> {
                // 속국은 스스로 다스리고, 섬기던 땅은 그대로 그 땅을 섬긴다
                land.owner = id;
                land.tributary = true;
                land.vassal = true;
                land.liege = null;
                land.former = null;
                land.taxed = today;
                land.loyalty = 40;
                unhomage(land);
            }
            case "plunder" -> {
                // 금과 특산품만 가져가고 물러난다. 땅은 독립해 남는다
                gold(player, Peace.plunderGold(land.wealth));
                Map<String, Goods.Specialty> all = Goods.all(server);
                for (String good : land.goods.stream().limit(3).toList()) {
                    Goods.Specialty found = all.get(good);
                    if (found != null) {
                        ItemStack stack = found.lot().copyWithCount(2 + land.scale.ordinal());
                        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                            player.drop(stack, false);
                        }
                    }
                }
                land.wealth /= 2;
                land.army /= 2;
                relation.change(-35);
                Lands.gossip(data, id, land, -10, null);
            }
            case "raze" -> {
                land.ruined = true;
                land.owner = null;
                land.liege = null;
                land.vassal = false;
                unhomage(land);
                data.lands.values().stream().filter(l -> land.id.equals(l.liege)).forEach(l -> l.liege = null);
                gold(player, (int) Math.min(256, 8 + land.wealth / 12));
                List.copyOf(land.met.keySet()).forEach(person -> {
                    var known = dynasty.state.person(person);
                    if (known != null && known.alive && !known.player) {
                        dynasty.state.die(known, ModConfig.rules());
                    }
                });
                land.met.clear();
                dynasty.setDirty();
                Villages.folk(land).forEach(Townsman::discard);
                Lands.gossip(data, id, land, -25, Relation.Memory.BURNED_NEIGHBOR);
                data.omens.add(new Omen(Omen.Kind.AVENGER, today + 20 + RANDOM.nextInt(40), id, land.id, RANDOM.nextLong()));
                data.omens.add(new Omen(Omen.Kind.REFUGEE, today + 2 + RANDOM.nextInt(5), id, land.id, RANDOM.nextLong()));
            }
            case "spare" -> {
                relation.change(45);
                relation.remember(Relation.Memory.SPARED);
                Lands.gossip(data, id, land, 8, null);
                gold(player, (int) Math.min(64, 4 + land.wealth / 40));
                data.omens.add(new Omen(Omen.Kind.GRATEFUL, today + 15 + RANDOM.nextInt(40), id, land.id, RANDOM.nextLong()));
            }
            default -> {
                return Result.fail("not_now");
            }
        }
        for (IColony colony : Nations.colonies(server, id)) {
            House house = dynasty.state.houseOf(Citizens.key(colony));
            if (house != null) {
                DynastyService.addPrestige(colony, dynasty, house, 15 + 10 * land.scale.ordinal());
                Person head = dynasty.state.head(house);
                if (head != null) {
                    head.impress(4 + 2 * land.scale.ordinal());
                }
                break;
            }
        }
        data.setDirty();
        Stories.tell(server, "land_" + choice, land.name, name);
        everyone(player, Component.translatable("story.colonydynasty.land_" + choice, land.name, name).withStyle(ChatFormatting.LIGHT_PURPLE));
        return Result.ok("done");
    }

    /** 결정권을 얻는다. 다스리던 사람은 귀족 가문의 시조가 된다. */
    static void take(MinecraftServer server, Land land, UUID owner) {
        land.owner = owner;
        land.tributary = false;
        land.vassal = false;
        land.former = null;
        land.liege = null;
        unhomage(land);
        land.taxed = Stories.day(server);
        land.known = true;
        Lands.crown(DynastyData.get(server), land, Lands.ruler(server, land));
        WorldData.get(server).setDirty();
    }

    static void gold(ServerPlayer player, int amount) {
        Money.pay(player, amount * (long) Money.GOLD, Money.any(player));
    }

    // ---- 병사 ----

    private static int soldiers(MinecraftServer server, UUID enemy) {
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            count += level.getEntities(ModEntities.SOLDIER.get(), s -> enemy.equals(s.enemy)).size();
        }
        return count;
    }

    /** 플레이어의 정착지 가장자리에 병사가 나타난다. 플레이어가 그 정착지에 있을 때만이다. */
    public static int raid(ServerPlayer player, Land land) {
        IColony colony = Citizens.at(player.serverLevel(), player.blockPosition());
        if (colony == null || !Realm.isKing(player, colony)) {
            return 0;
        }
        BlockPos center = colony.getCenter();
        double angle = Math.atan2(land.z - center.getZ(), land.x - center.getX());
        int count = 3 + Math.min(7, (int) (land.army / 12));
        int out = 0;
        for (int distance = 72; distance >= 24 && out == 0; distance -= 16) {
            int x = center.getX() + (int) (Math.cos(angle) * distance);
            int z = center.getZ() + (int) (Math.sin(angle) * distance);
            for (int i = 0; i < count * 3 && out < count; i++) {
                BlockPos pos = Villages.open(player.serverLevel(), x + RANDOM.nextInt(13) - 6, z + RANDOM.nextInt(13) - 6);
                if (pos != null) {
                    spawn(player, land, pos, center, 90);
                    out++;
                }
            }
        }
        if (out > 0) {
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.raid", land.name, out).withStyle(ChatFormatting.DARK_RED));
        }
        return out;
    }

    /** 플레이어가 적의 마을에 직접 갔을 때 지키는 병사들. */
    private static void defend(ServerPlayer player, Land land) {
        if (Downing.out(player)) {
            return;
        }
        int most = 2 + Math.min(5, land.scale.ordinal() + (int) (land.army / 20));
        if (land.army < 1 || soldiers(player.server, player.getUUID()) >= most) {
            return;
        }
        BlockPos pos = Villages.spot(player.serverLevel(), land, 24, RANDOM);
        if (pos != null && pos.distSqr(player.blockPosition()) > 64) {
            spawn(player, land, pos, new BlockPos(land.x, pos.getY(), land.z), 60);
        }
    }

    static Soldier spawn(ServerPlayer enemy, Land land, BlockPos pos, BlockPos goal, int radius) {
        ServerLevel level = enemy.serverLevel();
        Soldier soldier = ModEntities.SOLDIER.get().create(level);
        if (soldier == null) {
            return null;
        }
        soldier.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, RANDOM.nextFloat() * 360, 0);
        soldier.land = land.id;
        soldier.enemy = enemy.getUUID();
        soldier.settleAt(goal, radius);
        soldier.setCustomName(Component.translatable("folk.colonydynasty.soldier_of", land.name));
        Item[] armor = land.scale.ordinal() < 2 ? new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS}
                : land.scale.ordinal() < 4 ? new Item[]{Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS}
                : new Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            soldier.setItemSlot(slots[i], new ItemStack(armor[i]));
            soldier.setDropChance(slots[i], 0);
        }
        soldier.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(land.scale.ordinal() < 2 ? Items.STONE_SWORD : Items.IRON_SWORD));
        soldier.setDropChance(EquipmentSlot.MAINHAND, 0);
        level.addFreshEntity(soldier);
        return soldier;
    }

    /** 병사를 쓰러뜨리면 전황이 기운다. 누가 쓰러뜨렸든 같다. */
    static void onSoldierDeath(MinecraftServer server, Land land, Soldier soldier) {
        Relation relation = soldier.enemy == null ? null : land.relations.get(soldier.enemy);
        ServerPlayer player = Realm.online(server, soldier.enemy);
        land.army = Math.max(0, land.army - 1);
        if (soldier.battle != null) {
            Battles.foeFell(server, land, soldier);
        } else if (relation != null && relation.war != null && !relation.war.fallen && player != null) {
            relation.war.score = Math.min(War.END, relation.war.score + 5);
            settle(player, land, relation.war);
        }
        WorldData.get(server).setDirty();
    }
}
