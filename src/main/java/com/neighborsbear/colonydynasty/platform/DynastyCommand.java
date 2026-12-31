package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import com.neighborsbear.colonydynasty.core.Law;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Townsman;
import com.neighborsbear.colonydynasty.world.Whereabouts;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.world.Adoptions;
import com.neighborsbear.colonydynasty.world.Horses;
import com.neighborsbear.colonydynasty.world.Portraits;
import com.neighborsbear.colonydynasty.world.Battles;
import com.neighborsbear.colonydynasty.world.Downing;
import com.neighborsbear.colonydynasty.world.Board;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.Goods;
import com.neighborsbear.colonydynasty.world.Realm;
import com.neighborsbear.colonydynasty.world.Rivals;
import com.neighborsbear.colonydynasty.world.Schooling;
import com.neighborsbear.colonydynasty.world.SocialService;
import com.neighborsbear.colonydynasty.world.Suitors;
import com.neighborsbear.colonydynasty.world.Texts;
import com.neighborsbear.colonydynasty.world.WorldData;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** /dynasty 명령어. */
public final class DynastyCommand {
    private static final int MAX_NAME = 32;

    /** 정착지와 왕조가 필요한 명령의 내용. 성공하면 1, 실패하면 0. */
    private interface Body {
        int run(ServerPlayer player, IColony colony, DynastyData data, House house);
    }

    private DynastyCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var law = Commands.literal("law");
        Arrays.stream(Law.values()).forEach(value -> law.then(Commands.literal(value.key())
                .executes(c -> run(c.getSource(), true, (player, colony, data, house) -> {
                    house.law = value;
                    data.setDirty();
                    return ok(player, "law_set", Component.translatable("law.colonydynasty." + value.key()));
                }))));

        // 사건을 바로 일으키는 것은 시험이나 진행자용이다
        var start = Commands.literal("start").requires(source -> source.hasPermission(2));
        Arrays.stream(CourtEvent.values()).forEach(event -> start.then(Commands.literal(event.key())
                .executes(c -> run(c.getSource(), false, (player, colony, data, house) ->
                        CourtService.open(data, colony, house, event) ? 1 : fail(player, "court_impossible")))));
        var court = Commands.literal("court").executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            DynastyService.Result result = CourtService.show(player);
            if (!result.success()) {
                player.sendSystemMessage(result.message());
            }
            return result.success() ? 1 : 0;
        }).then(start);

        dispatcher.register(Commands.literal("dynasty")
                .executes(c -> showOverview(c.getSource().getPlayerOrException()))
                .then(Commands.literal("offers").executes(c -> {
                    List<Component> lines = Suitors.list(c.getSource().getPlayerOrException());
                    if (lines.isEmpty()) {
                        return say(c.getSource(), Component.translatable("message.colonydynasty.no_offers"));
                    }
                    lines.forEach(line -> c.getSource().sendSuccess(() -> line, false));
                    return lines.size();
                }))
                .then(Commands.literal("offer").then(Commands.argument("from", StringArgumentType.word())
                        .then(Commands.argument("to", StringArgumentType.word())
                                .then(Commands.argument("answer", StringArgumentType.word()).executes(c -> {
                                    ServerPlayer player = c.getSource().getPlayerOrException();
                                    UUID from;
                                    UUID to;
                                    try {
                                        from = UUID.fromString(StringArgumentType.getString(c, "from"));
                                        to = UUID.fromString(StringArgumentType.getString(c, "to"));
                                    } catch (IllegalArgumentException e) {
                                        return 0;
                                    }
                                    DynastyService.Result result = Suitors.answer(player, from, to, StringArgumentType.getString(c, "answer").equals("yes"));
                                    player.sendSystemMessage(result.message());
                                    return result.success() ? 1 : 0;
                                })))))
                .then(Commands.literal("members").executes(c -> run(c.getSource(), false, (player, colony, data, house) -> {
                    Texts.members(colony, data.state, house).forEach(player::sendSystemMessage);
                    return 1;
                })))
                .then(Commands.literal("inspect").then(Commands.argument("citizen", IntegerArgumentType.integer(1))
                        .executes(c -> inspect(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "citizen")))))
                .then(Commands.literal("heir")
                        .then(Commands.literal("clear").executes(c -> run(c.getSource(), true, (player, colony, data, house) -> {
                            house.chosenHeir = null;
                            data.setDirty();
                            return ok(player, "heir_cleared");
                        })))
                        .then(Commands.argument("citizen", IntegerArgumentType.integer(1))
                                .executes(c -> run(c.getSource(), true, (player, colony, data, house) ->
                                        chooseHeir(player, colony, data, house, IntegerArgumentType.getInteger(c, "citizen"))))))
                .then(law)
                .then(court)
                .then(Commands.literal("where").then(Commands.argument("person", UuidArgument.uuid()).executes(c -> {
                    Whereabouts.tell(c.getSource().getPlayerOrException(), UuidArgument.getUuid(c, "person"));
                    return 1;
                })))
                .then(Commands.literal("promises").executes(c -> {
                    Board.openPromises(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("excuse").executes(c -> Portraits.excuse(c.getSource().getPlayerOrException(), new java.util.Random()) ? 1 : 0))
                .then(Commands.literal("horse").executes(c -> Horses.buy(c.getSource().getPlayerOrException()) ? 1 : 0))
                .then(realm())
                .then(goods())
                .then(tab(Board.Tab.COURT, "offices")).then(tab(Board.Tab.YOUTH, "youth")).then(tab(Board.Tab.WORLD, "world")).then(tab(Board.Tab.NATION, "nation"))
                .then(tab(Board.Tab.VOYAGE, "voyage")).then(tab(Board.Tab.LIFE, "life")).then(tab(Board.Tab.STORY, "story"))
                .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(c -> run(c.getSource(), true, (player, colony, data, house) -> {
                            String name = StringArgumentType.getString(c, "name").trim();
                            if (name.isEmpty() || name.length() > MAX_NAME) {
                                return fail(player, "bad_name", MAX_NAME);
                            }
                            house.name = name;
                            data.setDirty();
                            return ok(player, "renamed", name);
                        }))))
                // 테스트용. 진행자만 쓴다: /dynasty battle start <종류>, win, lose, skip. 싸움을 열고, 이기고, 지고, 준비 시간을 건너뛴다
                // home은 누구나 쓴다. 플레이어끼리의 싸움에서 옮겨졌던 자리로 돌아간다
                .then(Commands.literal("battle")
                        .then(Commands.literal("home").executes(c -> say(c.getSource(), Rivals.home(c.getSource().getPlayerOrException()).message())))
                        .then(Commands.literal("start").requires(source -> source.hasPermission(2)).then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, builder) -> SharedSuggestionProvider.suggest(List.of("field", "siege", "plunder", "defend"), builder))
                                .executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "start", Battle.Kind.byKey(StringArgumentType.getString(c, "kind")))))))
                        .then(Commands.literal("win").requires(source -> source.hasPermission(2)).executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "win", Battle.Kind.FIELD))))
                        .then(Commands.literal("lose").requires(source -> source.hasPermission(2)).executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "lose", Battle.Kind.FIELD))))
                        .then(Commands.literal("skip").requires(source -> source.hasPermission(2)).executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "skip", Battle.Kind.FIELD))))
                        .then(Commands.literal("down").requires(source -> source.hasPermission(2)).executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "down", Battle.Kind.FIELD))))
                        .then(Commands.literal("capture").requires(source -> source.hasPermission(2)).executes(c -> say(c.getSource(), Battles.debug(c.getSource().getPlayerOrException(), "capture", Battle.Kind.FIELD)))))
                // 포로: 붙잡힌 사람이 몸값을 내거나 탈출을 시도한다. 진행자는 돈 없이 풀어 준다
                .then(Commands.literal("captive")
                        .then(Commands.literal("ransom").executes(c -> say(c.getSource(), Downing.ransom(c.getSource().getPlayerOrException()).message())))
                        .then(Commands.literal("escape").executes(c -> say(c.getSource(), Downing.escape(c.getSource().getPlayerOrException()).message())))
                        .then(Commands.literal("free").requires(source -> source.hasPermission(2))
                                .executes(c -> say(c.getSource(), Downing.free(c.getSource().getPlayerOrException()).message()))))
                // 테스트용. 진행자만 쓴다: /dynasty skip <days>. 게임 시간을 며칠 건너뛴다
                .then(Commands.literal("skip").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 3650))
                                .executes(c -> skip(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "days")))))
                // 테스트용. 진행자만 쓴다: /dynasty possess. 바라보는 시민에게 바로 빙의한다. 아이도, 나이와 상관없이
                .then(Commands.literal("possess").requires(source -> source.hasPermission(2))
                        .executes(c -> possess(c.getSource().getPlayerOrException())))
                // 테스트용. 진행자만 쓴다: /dynasty opinion <amount>. 바라보는 NPC에게 적용한다
                .then(Commands.literal("opinion").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(-100, 100))
                                .executes(c -> opinion(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount")))))
                .then(Commands.literal("prestige").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000))
                                .executes(c -> run(c.getSource(), false, (player, colony, data, house) -> {
                                    DynastyService.addPrestige(colony, data, house, IntegerArgumentType.getInteger(c, "amount"));
                                    return ok(player, "prestige_set", house.prestige);
                                })))));
    }

    /** 특산품을 더하고 뺀다. 진행자만 쓴다. */
    private static LiteralArgumentBuilder<CommandSourceStack> goods() {
        SuggestionProvider<CommandSourceStack> names = (c, builder) -> SharedSuggestionProvider.suggest(Goods.all(c.getSource().getServer()).values().stream().filter(g -> !g.hidden()).map(Goods.Specialty::id), builder);
        SuggestionProvider<CommandSourceStack> removed = (c, builder) -> SharedSuggestionProvider.suggest(WorldData.get(c.getSource().getServer()).goodsOff, builder);
        return Commands.literal("goods").requires(source -> source.hasPermission(2))
                .then(Commands.literal("list").executes(c -> {
                    Goods.list(c.getSource().getServer()).forEach(line -> c.getSource().sendSuccess(() -> line, false));
                    return 1;
                }))
                .then(Commands.literal("add").executes(c -> say(c.getSource(), Goods.register(c.getSource().getPlayerOrException(), null, 2)))
                        .then(Commands.argument("value", IntegerArgumentType.integer(1, 500)).executes(c -> say(c.getSource(), Goods.register(c.getSource().getPlayerOrException(), null, IntegerArgumentType.getInteger(c, "value"))))
                                .then(Commands.argument("climate", StringArgumentType.greedyString()).suggests((c, builder) -> SharedSuggestionProvider.suggest(List.of("any", "cold", "mild", "hot"), builder))
                                        .executes(c -> say(c.getSource(), Goods.register(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "climate").trim(), IntegerArgumentType.getInteger(c, "value")))))))
                .then(Commands.literal("remove").then(Commands.argument("good", StringArgumentType.greedyString()).suggests(names)
                        .executes(c -> say(c.getSource(), Goods.remove(c.getSource().getServer(), StringArgumentType.getString(c, "good").trim())))))
                .then(Commands.literal("restore").then(Commands.argument("good", StringArgumentType.greedyString()).suggests(removed)
                        .executes(c -> say(c.getSource(), Goods.restore(c.getSource().getServer(), StringArgumentType.getString(c, "good").trim())))));
    }

    private static int say(CommandSourceStack source, Component line) {
        source.sendSuccess(() -> line, true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tab(Board.Tab tab, String name) {
        return Commands.literal(name).executes(c -> board(c.getSource().getPlayerOrException(), tab));
    }

    private static int board(ServerPlayer player, Board.Tab tab) {
        Board.open(player, tab);
        return 1;
    }

    /** /dynasty realm은 화면을 열고, 뒤에 할 일을 붙이면 화면 없이 바로 한다. */
    private static LiteralArgumentBuilder<CommandSourceStack> realm() {
        var realm = Commands.literal("realm").executes(c -> board(c.getSource().getPlayerOrException(), Board.Tab.REALM));
        for (RealmDeed deed : RealmDeed.values()) {
            var node = Commands.literal(deed.key());
            realm.then(deed.personal() ? node.executes(c -> realm(c.getSource().getPlayerOrException(), deed, null))
                    : node.then(Commands.argument("player", StringArgumentType.word()).suggests((c, builder) -> {
                        ServerPlayer player = c.getSource().getPlayerOrException();
                        IColony colony = Citizens.colonyFor(player);
                        return SharedSuggestionProvider.suggest(colony == null ? Stream.empty() : Realm.subjects(DynastyData.get(player.server), colony).stream()
                                .map(id -> Realm.account(player.server, colony, id)), builder);
                    }).executes(c -> realm(c.getSource().getPlayerOrException(), deed, StringArgumentType.getString(c, "player")))));
        }
        return realm;
    }

    private static int realm(ServerPlayer player, RealmDeed deed, String name) {
        IColony colony = Citizens.colonyFor(player);
        if (colony == null) {
            return fail(player, "no_colony");
        }
        UUID target = name == null ? player.getUUID() : Realm.subjects(DynastyData.get(player.server), colony).stream()
                .filter(id -> name.equalsIgnoreCase(Realm.account(player.server, colony, id))).findFirst().orElse(null);
        if (target == null) {
            return fail(player, "no_subject", name);
        }
        DynastyService.Result result = Realm.act(player, colony, target, deed);
        player.sendSystemMessage(result.message());
        return result.success() ? 1 : 0;
    }

    private static int run(CommandSourceStack source, boolean lead, Body body) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        IColony colony = Citizens.colonyFor(player);
        if (colony == null) {
            return fail(player, "no_colony");
        }
        DynastyData data = DynastyData.get(player.server);
        House house = data.state.houseOf(Citizens.key(colony));
        if (lead) {
            // 왕은 왕조의, 귀족은 자기 가문의 일을 정한다
            House led = Realm.led(data, player, colony);
            if (led == null && house != null) {
                return fail(player, "no_crown");
            }
            house = led;
        }
        return house == null ? fail(player, "no_dynasty") : body.run(player, colony, data, house);
    }

    public static int showOverview(ServerPlayer player) {
        IColony colony = Citizens.colonyFor(player);
        if (colony == null) {
            return fail(player, "no_colony");
        }
        DynastyData data = DynastyData.get(player.server);
        House house = data.state.houseOf(Citizens.key(colony));
        if (house == null) {
            return fail(player, "no_dynasty");
        }
        Texts.overview(colony, data.state, house).forEach(player::sendSystemMessage);
        return 1;
    }

    private static int inspect(ServerPlayer player, int id) {
        IColony colony = Citizens.colonyFor(player);
        ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(id);
        if (citizen == null) {
            return fail(player, colony == null ? "no_colony" : "not_citizen");
        }
        DynastyData data = DynastyData.get(player.server);
        Texts.profile(data.state, Citizens.person(data, citizen)).forEach(player::sendSystemMessage);
        return 1;
    }

    /** 테스트용: 게임 시간을 며칠 건너뛴다. 임신과 쿨다운이 그만큼 지나고, 성인의 나이도 함께 늘어난다. 교육을 받는 아이는 건너뛴 만큼 배우고 자란다. */
    private static int skip(ServerPlayer player, int days) {
        ServerLevel level = player.server.overworld();
        long ticks = days * Life.DAY;
        ((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + ticks);
        DynastyData data = DynastyData.get(player.server);
        // 교육을 받는 시민 아이는 건너뛴 만큼 배우고 자란다. 아기는 MineColonies가 따로 세므로 모두 자란 것으로 한다
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
                if (!citizen.isChild()) {
                    continue;
                }
                Person person = Citizens.person(data, citizen);
                // 배우는 시기를 거치지 않은 아이는 먼저 배우는 시기를 주고, 아기 하루를 뺀 나머지만 건너뛴다
                if (person.youth == null && Schooling.wean(citizen)) {
                    Schooling.hurry(data, person, citizen, Math.max(0, ticks - Life.DAY));
                } else if (person.youth != null) {
                    Schooling.hurry(data, person, citizen, ticks);
                } else {
                    citizen.getEntity().ifPresent(e -> e.setIsChild(false));
                    citizen.setIsChild(false);
                }
            }
        }
        // 접속한 플레이어가 아이라면 건너뛴 만큼 배우고 자란다. 다 자라면 어른이 된다
        PlayerService.slept(player.server, ticks);
        for (Person person : data.state.people()) {
            if (person.alive && person.adult) {
                person.age += ticks;
            }
        }
        data.setDirty();
        return ok(player, "skipped", days);
    }

    /** 테스트용: 바라보는 시민의 몸으로 바로 빙의한다. 혈연, 나이, 아이 여부, 왕위 조건을 보지 않는다. */
    private static int possess(ServerPlayer player) {
        Entity target = gaze(player);
        if (!(target instanceof AbstractEntityCitizen citizen) || citizen.getCitizenData() == null) {
            return fail(player, "no_npc");
        }
        // 역할 기록이 없는 플레이어도 빙의할 수 있도록 먼저 만든다
        SocialService.personOf(DynastyData.get(player.server), player);
        PlayerService.handOver(player, citizen.getCitizenData());
        return 1;
    }

    /** 테스트용: 바라보는 NPC의 호감도를 칭찬처럼 바로 올리거나 내린다. 나에 대한 그 사람의 호감도가 바뀐다. */
    private static int opinion(ServerPlayer player, int amount) {
        Entity target = gaze(player);
        DynastyData data = DynastyData.get(player.server);
        Person other = null;
        String name = null;
        if (target instanceof AbstractEntityCitizen entity && entity.getCitizenData() != null) {
            other = Citizens.person(data, entity.getCitizenData());
            name = entity.getName().getString();
        } else if (target instanceof Townsman townsman && townsman.land != null) {
            Land land = WorldData.get(player.server).lands.get(townsman.land);
            if (land != null) {
                other = Lands.meet(player.server, land, townsman);
                name = other.name;
            }
        }
        if (other == null) {
            return fail(player, "no_npc");
        }
        Bond bond = SocialService.bond(data, SocialService.personOf(data, player), other);
        bond.change(amount, "reason.colonydynasty.command");
        data.setDirty();
        return ok(player, "opinion_set", name, bond.opinion);
    }

    /** 플레이어가 바라보는 시민이나 이웃 주민, 없으면 마지막으로 우클릭한 NPC. 둘 다 없으면 null. */
    private static Entity gaze(ServerPlayer player) {
        return Gaze.of(player);
    }

    private static int chooseHeir(ServerPlayer player, IColony colony, DynastyData data, House house, int id) {
        ICitizenData citizen = colony.getCitizenManager().getCivilian(id);
        if (citizen == null) {
            return fail(player, "not_citizen");
        }
        Person person = Citizens.person(data, citizen);
        if (!house.id.equals(person.house) || person.id.equals(house.ruler)) {
            return fail(player, "bad_heir", person.name);
        }
        house.chosenHeir = person.id;
        Adoptions.grumble(colony, data, house, person);
        data.setDirty();
        return ok(player, "heir_set", person.name);
    }

    private static int ok(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty." + key, args).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int fail(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty." + key, args).withStyle(ChatFormatting.RED));
        return 0;
    }
}
