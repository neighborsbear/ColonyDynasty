package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Law;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.world.CourtService;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.Texts;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;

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
                .executes(c -> run(c.getSource(), true, (player, colony, data, house) ->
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
                .then(Commands.literal("prestige").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000))
                                .executes(c -> run(c.getSource(), false, (player, colony, data, house) -> {
                                    DynastyService.addPrestige(colony, data, house, IntegerArgumentType.getInteger(c, "amount"));
                                    return ok(player, "prestige_set", house.prestige);
                                })))));
    }

    private static int run(CommandSourceStack source, boolean manage, Body body) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        IColony colony = Citizens.colonyFor(player);
        if (colony == null) {
            return fail(player, "no_colony");
        }
        if (manage && !Citizens.canManage(player, colony)) {
            return fail(player, "no_permission");
        }
        DynastyData data = DynastyData.get(player.server);
        House house = data.state.houseOf(Citizens.key(colony));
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
