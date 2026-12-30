package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.ColonyPlayer;
import com.minecolonies.api.colony.permissions.IPermissions;
import com.minecolonies.api.colony.permissions.Rank;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Petition;
import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.core.Rebellion;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 왕과 시민 플레이어. 왕은 MineColonies 정착지의 주인이고, 대신은 정착지의 Officer다. 그래서 왕은 언제나 한 명이다. */
public final class Realm {
    /** 암살자를 사는 금괴. */
    static final int MURDER_GOLD = 16;

    private Realm() {
    }

    // ---- 누가 누구인지 ----

    public static UUID king(IColony colony) {
        return colony.getPermissions().getOwner();
    }

    public static boolean isKing(ServerPlayer player, IColony colony) {
        return player.getUUID().equals(king(colony));
    }

    /** 이 계정의 플레이어가 맡은 사람이 정착지의 사람인지. */
    public static boolean member(DynastyData data, UUID player, IColony colony) {
        Person person = data.played(player);
        return person != null && Citizens.key(colony).equals(person.colony);
    }

    /** 플레이어가 이 가문의 일을 정하는지. 왕조는 왕이, 귀족 가문은 그 가문에 속한 lord가 이끈다. */
    public static boolean leads(DynastyData data, UUID player, House house) {
        if (house == null) {
            return false;
        }
        if (house.noble) {
            Person person = data.played(player);
            return player.equals(house.lord) && person != null && house.id.equals(person.house);
        }
        IColony colony = Citizens.byKey(house.colony);
        return colony != null && player.equals(king(colony));
    }

    /** 이 정착지에서 플레이어가 이끄는 가문. 왕이면 왕조, 귀족이면 자기 가문, 아니면 null. */
    public static House led(DynastyData data, ServerPlayer player, IColony colony) {
        String key = Citizens.key(colony);
        House throne = data.state.houseOf(key);
        if (leads(data, player.getUUID(), throne)) {
            return throne;
        }
        Person person = data.played(player.getUUID());
        House own = person == null ? null : data.state.house(person.house);
        return own != null && own.colony.equals(key) && leads(data, player.getUUID(), own) ? own : null;
    }

    /** 궁정 사건에 답할 수 있는지. 왕이 접속해 있지 않으면 대신이 답한다. */
    public static boolean judges(ServerPlayer player, IColony colony) {
        return isKing(player, colony) || Citizens.canManage(player, colony) && online(player.server, king(colony)) == null;
    }

    static ServerPlayer online(MinecraftServer server, UUID player) {
        return player == null ? null : server.getPlayerList().getPlayer(player);
    }

    private static boolean minister(IColony colony, UUID player) {
        return !player.equals(king(colony)) && colony.getPermissions().getRank(player).isColonyManager();
    }

    /** 왕위를 이을 자격: 이 정착지에 자기 가문이 있거나, 가문이 없으면 왕가 사람의 배우자다. */
    private static boolean eligible(DynastyData data, UUID player, House throne) {
        Person person = data.played(player);
        if (person == null || throne == null) {
            return false;
        }
        House own = data.state.house(person.house);
        return own == null ? data.state.royal(throne, person) : own.colony.equals(throne.colony);
    }

    private static boolean ownsColony(ServerPlayer player, IColony colony) {
        IColony owned = IColonyManager.getInstance().getIColonyByOwner(DynastyService.level(colony), player);
        return owned != null && owned != colony;
    }

    /** 화면에 보일 플레이어들: 왕, 대신, 시민, 청원한 사람. */
    public static Set<UUID> subjects(DynastyData data, IColony colony) {
        Set<UUID> players = new LinkedHashSet<>();
        players.add(king(colony));
        for (ColonyPlayer player : colony.getPermissions().getPlayers().values()) {
            if (player.getRank().isColonyManager()) {
                players.add(player.getID());
            }
        }
        data.roles.keySet().stream().filter(id -> member(data, id, colony)).forEach(players::add);
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne != null) {
            throne.petitions.forEach(petition -> players.add(petition.player()));
        }
        return players;
    }

    /** 마인크래프트 계정의 이름. */
    public static String account(MinecraftServer server, IColony colony, UUID player) {
        ServerPlayer known = online(server, player);
        if (known != null) {
            return known.getGameProfile().getName();
        }
        ColonyPlayer saved = colony.getPermissions().getPlayers().get(player);
        if (saved != null) {
            return saved.getName();
        }
        // 권한 목록에 없고 접속해 있지도 않은 사람. 시험 서버에는 계정 목록이 없다
        Person person = DynastyData.get(server).played(player);
        String name = person == null ? "?" : person.name;
        return server.getProfileCache() == null ? name : server.getProfileCache().get(player).map(profile -> profile.getName()).orElse(name);
    }

    /** 사람의 이름. 이어받은 이름이면 계정 이름을 괄호로 붙인다. */
    static String nameOf(DynastyData data, MinecraftServer server, IColony colony, UUID player) {
        String account = account(server, colony, player);
        Person person = data.played(player);
        return person == null || person.name.equals(account) ? account : person.name + " (" + account + ")";
    }

    /** 왕, 대신, 시민, 손님 가운데 하나. */
    /** 어느 정착지와도 상관없이 플레이어를 부를 이름. */
    static String nameOfPlayer(MinecraftServer server, UUID player) {
        DynastyData data = DynastyData.get(server);
        Person person = data.played(player);
        List<IColony> own = Nations.colonies(server, player);
        return person != null ? person.name : own.isEmpty() ? "?" : account(server, own.get(0), player);
    }

    static String station(DynastyData data, IColony colony, UUID player) {
        return player.equals(king(colony)) ? "king" : minister(colony, player) ? "minister" : member(data, player, colony) ? "citizen" : "guest";
    }

    // ---- 할 수 있는 일 ----

    private static Component why(String key, Object... args) {
        return Component.translatable("why.colonydynasty." + key, args);
    }

    /** 지금 이 일을 할 수 없는 이유. 할 수 있으면 null, 아예 보여 주지 않을 일이면 빈 글. */
    public static Component obstacle(DynastyData data, IColony colony, ServerPlayer actor, UUID target, RealmDeed deed) {
        Component hidden = Component.empty();
        boolean self = actor.getUUID().equals(target);
        if (deed == RealmDeed.ASSASSINATE) {
            return murderObstacle(data, colony, actor, target);
        }
        if (deed.personal() ? !self || isKing(actor, colony) : self || !isKing(actor, colony)) {
            return hidden;
        }
        MinecraftServer server = actor.server;
        House throne = data.state.houseOf(Citizens.key(colony));
        Person person = data.played(target);
        Petition petition = throne == null ? null : throne.petition(target);
        boolean member = member(data, target, colony);
        boolean rebel = throne != null && throne.rebellion != null && throne.rebellion.player.equals(target);
        return switch (deed) {
            case SETTLE -> member || petition != null ? hidden : person != null && person.colony != null ? why("other_home")
                    : trusted(colony, target) ? null : colony.getPermissions().getRank(target).isHostile() ? why("hostile") : throne == null ? why("no_throne") : null;
            case GOLD -> !member || petition != null || throne == null ? hidden : null;
            case OFFICE -> !member || petition != null || throne == null || minister(colony, target) ? hidden : null;
            case WITHDRAW -> petition == null ? hidden : null;
            case FOUND -> !member || person.house != null ? hidden : null;
            case REBEL -> !member || throne == null || !ModConfig.rebellion() || rebel ? hidden : throne.rebellion != null ? why("rebellion")
                    : !eligible(data, target, throne) ? why("not_eligible") : ownsColony(actor, colony) ? why("owns_colony")
                    : online(server, king(colony)) == null ? why("king_away")
                    : data.roles.get(target).truce > now(server) ? why("truce", days(data.roles.get(target).truce - now(server))) : null;
            case YIELD -> rebel ? null : hidden;
            case LEAVE -> !member ? hidden : rebel ? why("rebellion") : null;
            case ACCEPT -> petition == null ? hidden : petition.kind() != Petition.Kind.GOLD ? null
                    : online(server, target) == null ? why("away") : CourtService.gold(actor) < ModConfig.grantGold() ? why("gold", Money.gold(ModConfig.grantGold())) : null;
            case REFUSE -> petition == null ? hidden : null;
            case APPOINT -> !member || minister(colony, target) ? hidden : rebel ? why("rebellion") : null;
            case DISMISS -> minister(colony, target) ? null : hidden;
            case SUCCESSOR -> !ModConfig.playerKings() || !member || throne == null || target.equals(throne.successor) ? hidden : !eligible(data, target, throne) ? why("not_eligible")
                    : rebel ? why("rebellion") : !mortal(data, actor) ? why("undying") : null;
            case UNNAME -> throne != null && target.equals(throne.successor) ? null : hidden;
            case ABDICATE -> !ModConfig.playerKings() || !member || throne == null ? hidden : throne.rebellion != null ? why("rebellion") : !eligible(data, target, throne) ? why("not_eligible")
                    : online(server, target) == null ? why("away") : ownsColony(online(server, target), colony) ? why("owns_colony") : null;
            case BANISH -> !member ? hidden : rebel ? why("rebellion") : null;
            case ASSASSINATE -> hidden;
        };
    }

    private static boolean trusted(IColony colony, UUID player) {
        Rank rank = colony.getPermissions().getRank(player);
        return rank.isColonyManager() || rank.equals(colony.getPermissions().getRankFriend());
    }

    private static boolean mortal(DynastyData data, ServerPlayer player) {
        Role role = data.roles.get(player.getUUID());
        return role != null && role.mortal;
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    private static String days(long ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", ticks / (double) Life.DAY);
    }

    // ---- 행동 ----

    /** actor가 target에게 deed를 한다. 자기 일이면 target은 자기 자신이다. */
    public static Result act(ServerPlayer actor, IColony colony, UUID target, RealmDeed deed) {
        DynastyData data = DynastyData.get(actor.server);
        Component obstacle = obstacle(data, colony, actor, target, deed);
        if (obstacle != null) {
            Component reason = obstacle.getString().isEmpty() ? why("not_now") : obstacle;
            return new Result(false, reason.copy().withStyle(ChatFormatting.RED));
        }
        MinecraftServer server = actor.server;
        House throne = data.state.houseOf(Citizens.key(colony));
        String name = nameOf(data, server, colony, target);
        data.setDirty();
        switch (deed) {
            case SETTLE -> {
                SocialService.personOf(data, actor);
                if (trusted(colony, target)) {
                    settle(data, colony, target, server);
                    return Result.ok("joined_self", colony.getName());
                }
                return petition(data, colony, actor, Petition.Kind.SETTLE, null);
            }
            case GOLD -> {
                return petition(data, colony, actor, Petition.Kind.GOLD, null);
            }
            case OFFICE -> {
                return petition(data, colony, actor, Petition.Kind.OFFICE, null);
            }
            case WITHDRAW -> {
                throne.petitions.removeIf(p -> p.player().equals(target));
                return Result.ok("petition_withdrawn");
            }
            case FOUND -> {
                Views.openFounding(actor);
                return Result.ok("done");
            }
            case REBEL -> rise(data, colony, throne, actor);
            case YIELD -> defeat(data, colony, throne, server);
            case LEAVE -> {
                depart(data, colony, target);
                say(colony, "left", name);
            }
            case ACCEPT, REFUSE -> {
                Petition petition = throne.petition(target);
                throne.petitions.remove(petition);
                if (deed == RealmDeed.ACCEPT) {
                    grant(data, colony, actor, petition);
                }
                ServerPlayer asker = online(server, target);
                if (asker != null) {
                    asker.sendSystemMessage(Component.translatable("message.colonydynasty.petition." + petition.kind().key() + (deed == RealmDeed.ACCEPT ? ".yes" : ".no"), subject(data, petition))
                            .withStyle(deed == RealmDeed.ACCEPT ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                }
            }
            case APPOINT -> {
                rank(colony, target, account(server, colony, target), colony.getPermissions().getRankOfficer());
                say(colony, "appointed", name);
            }
            case DISMISS -> {
                rank(colony, target, account(server, colony, target), colony.getPermissions().getRankFriend());
                say(colony, "dismissed", name);
            }
            case SUCCESSOR -> {
                throne.successor = target;
                say(colony, "successor", name);
            }
            case UNNAME -> throne.successor = null;
            case ABDICATE -> {
                String old = nameOf(data, server, colony, actor.getUUID());
                House now = enthrone(data, colony, throne, online(server, target), false);
                say(colony, "abdicated", old, name, now.name);
            }
            case BANISH -> {
                depart(data, colony, target);
                say(colony, "banished", name);
            }
            case ASSASSINATE -> {
                CourtService.pay(actor, MURDER_GOLD);
                return murder(data, colony, actor, online(server, target), Math.random() < odds(data, colony, actor.getUUID(), target));
            }
        }
        return Result.ok("done");
    }

    private static void say(IColony colony, String key, Object... args) {
        DynastyService.announce(colony, Component.translatable("message.colonydynasty." + key, args).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void rank(IColony colony, UUID player, String name, Rank rank) {
        colony.getPermissions().addPlayer(player, name, rank);
    }

    private static void settle(DynastyData data, IColony colony, UUID player, MinecraftServer server) {
        data.played(player).colony = Citizens.key(colony);
        if (!trusted(colony, player)) {
            rank(colony, player, account(server, colony, player), colony.getPermissions().getRankFriend());
        }
        say(colony, "joined", nameOf(data, server, colony, player), colony.getName());
    }

    private static void depart(DynastyData data, IColony colony, UUID player) {
        data.played(player).colony = null;
        colony.getPermissions().removePlayer(player);
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne != null) {
            throne.petitions.removeIf(p -> p.player().equals(player));
            if (player.equals(throne.successor)) {
                throne.successor = null;
            }
        }
    }

    // ---- 암살 ----

    private static boolean belongs(DynastyData data, IColony colony, UUID player) {
        return data.played(player) != null && (player.equals(king(colony)) || member(data, player, colony));
    }

    private static Component murderObstacle(DynastyData data, IColony colony, ServerPlayer actor, UUID target) {
        if (!ModConfig.assassination() || actor.getUUID().equals(target) || !belongs(data, colony, actor.getUUID()) || !belongs(data, colony, target)) {
            return Component.empty();
        }
        long wait = data.roles.get(actor.getUUID()).truce - now(actor.server);
        return !data.roles.get(target).mortal ? why("immortal") : online(actor.server, target) == null ? why("away")
                : wait > 0 ? why("lying_low", days(wait)) : CourtService.gold(actor) < MURDER_GOLD ? why("gold", Money.gold(MURDER_GOLD)) : null;
    }

    static double odds(DynastyData data, IColony colony, UUID actor, UUID target) {
        if (!belongs(data, colony, actor) || !belongs(data, colony, target)) {
            return 0;
        }
        return Residence.murder(data.played(actor).effective(Aptitude.WIT), data.played(target).effective(Aptitude.WIT),
                target.equals(king(colony)) ? Offices.skill(data, colony, Office.SPYMASTER) : 0);
    }

    /** 성공하면 victim의 지금 삶이 끝나고 다음 대로 이어진다. 누가 시켰는지는 들켰을 때만 알려진다. */
    public static Result murder(DynastyData data, IColony colony, ServerPlayer actor, ServerPlayer victim, boolean success) {
        String name = nameOf(data, actor.server, colony, actor.getUUID());
        String target = nameOf(data, actor.server, colony, victim.getUUID());
        data.roles.get(actor.getUUID()).truce = now(actor.server) + ModConfig.truceDays() * Life.DAY;
        data.setDirty();
        if (success) {
            Stories.tell(actor.server, "assassinated", colony.getName(), target);
            say(colony, "assassinated", target);
            PlayerService.succeed(victim);
            return Result.ok("murder_done");
        }
        Stories.tell(actor.server, "murder_failed", colony.getName(), target, name);
        say(colony, "murder_failed", name, target);
        if (isKing(actor, colony)) {
            // 왕은 쫓겨나지 않지만 모두가 등을 돌린다
            House throne = data.state.houseOf(Citizens.key(colony));
            if (throne != null) {
                DynastyService.lose(colony, data, throne, (int) Math.round(throne.prestige * ModConfig.rules().crisisLoss() / 2), true);
            }
            colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild())
                    .forEach(c -> SocialService.bond(data, data.played(actor.getUUID()), Citizens.person(data, c)).change(-15, "reason.colonydynasty.crisis"));
        } else {
            depart(data, colony, actor.getUUID());
        }
        return Result.fail("murder_caught");
    }

    // ---- 청원 ----

    /** 왕에게 청원을 올린다. 한 번에 하나만 올릴 수 있다. */
    static Result petition(DynastyData data, IColony colony, ServerPlayer player, Petition.Kind kind, UUID subject) {
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne == null || throne.petition(player.getUUID()) != null) {
            return Result.fail("petition_waiting");
        }
        SocialService.personOf(data, player);
        Petition petition = new Petition(player.getUUID(), kind, subject);
        throne.petitions.add(petition);
        data.setDirty();
        ServerPlayer king = online(player.server, king(colony));
        if (king != null) {
            notify(king, data, colony, petition);
        }
        return Result.ok("petition_sent");
    }

    private static void grant(DynastyData data, IColony colony, ServerPlayer king, Petition petition) {
        UUID asker = petition.player();
        switch (petition.kind()) {
            case SETTLE -> {
                // 기다리는 사이에 다른 정착지의 사람이 되었을 수 있다
                if (data.played(asker).colony == null) {
                    settle(data, colony, asker, king.server);
                }
            }
            case GOLD -> {
                CourtService.pay(king, ModConfig.grantGold());
                Wars.gold(online(king.server, asker), ModConfig.grantGold());
            }
            case OFFICE -> {
                rank(colony, asker, account(king.server, colony, asker), colony.getPermissions().getRankOfficer());
                say(colony, "appointed", nameOf(data, king.server, colony, asker));
            }
            case MARRIAGE -> {
                Person subject = data.state.person(petition.subject());
                if (subject != null) {
                    SocialService.bond(data, data.played(asker), subject).blessed = true;
                }
            }
        }
    }

    static String subject(DynastyData data, Petition petition) {
        Person subject = data.state.person(petition.subject());
        return subject == null ? "" : subject.name;
    }

    private static void notify(ServerPlayer king, DynastyData data, IColony colony, Petition petition) {
        king.sendSystemMessage(link(Component.translatable("message.colonydynasty.petition", nameOf(data, king.server, colony, petition.player()),
                Component.translatable("petition.colonydynasty." + petition.kind().key(), subject(data, petition)))));
    }

    private static Component link(net.minecraft.network.chat.MutableComponent text) {
        return text.withStyle(style -> style.withColor(ChatFormatting.LIGHT_PURPLE)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty realm"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.colonydynasty.realm.tip"))));
    }

    /** 접속한 왕에게 밀린 청원을 알린다. */
    static void remind(ServerPlayer player, DynastyData data, IColony colony) {
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne != null && isKing(player, colony)) {
            throne.petitions.forEach(petition -> notify(player, data, colony, petition));
        }
    }

    // ---- 왕위 ----

    /** 플레이어가 정착지를 세워도 되는지. 설정으로 막혀 있으면 이유를 알린다. */
    public static boolean mayFound(ServerPlayer player) {
        if (!ModConfig.playerFounding()) {
            player.sendSystemMessage(why("no_colonies").copy().withStyle(ChatFormatting.RED));
        }
        return ModConfig.playerFounding();
    }

    /** 플레이어 rising을 왕으로 세운다. 물러난 왕은 평화롭게 물러났으면 대신이, 쫓겨났으면 시민이 된다. */
    public static House enthrone(DynastyData data, IColony colony, House throne, ServerPlayer rising, boolean violent) {
        IPermissions permissions = colony.getPermissions();
        UUID old = king(colony);
        String oldName = account(rising.server, colony, old);
        Person oldPerson = data.played(old);
        if (oldPerson != null && oldPerson.colony == null) {
            oldPerson.colony = Citizens.key(colony);
        }
        Person person = data.played(rising.getUUID());
        House now = data.state.enthrone(throne, person, data.roles.get(rising.getUUID()).mortal, oldPerson, old);
        permissions.setOwner(rising);
        rank(colony, old, oldName, violent ? permissions.getRankFriend() : permissions.getRankOfficer());
        data.setDirty();
        Nations.inherit(rising.server, old, rising.getUUID());
        Stories.tell(rising.server, violent ? "coup" : "new_king", colony.getName(), nameOf(data, rising.server, colony, rising.getUUID()), oldName);
        Body.title(rising, Component.translatable("message.colonydynasty.new_king"), Component.literal(colony.getName()));
        DynastyService.fillThrone(colony, data, now);
        return now;
    }

    /** 수명이 다한 왕에게 정해 둔 후계 플레이어가 있으면 왕위를 넘긴다. 그 사람이 접속해 있지 않으면 왕이 다음 삶에서도 왕이다. */
    static void inherit(DynastyData data, ServerPlayer king) {
        if (!ModConfig.playerKings()) {
            return;
        }
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            if (DynastyService.level(colony) == null || !isKing(king, colony)) {
                continue;
            }
            House throne = data.state.houseOf(Citizens.key(colony));
            ServerPlayer next = throne == null ? null : online(king.server, throne.successor);
            if (next != null && member(data, next.getUUID(), colony) && eligible(data, next.getUUID(), throne) && !ownsColony(next, colony)) {
                String old = nameOf(data, king.server, colony, king.getUUID());
                House now = enthrone(data, colony, throne, next, false);
                say(colony, "inherited", old, nameOf(data, king.server, colony, next.getUUID()), now.name);
            }
        }
    }

    // ---- 반란 ----

    public static void rise(DynastyData data, IColony colony, House throne, ServerPlayer rebel) {
        throne.rebellion = new Rebellion(rebel.getUUID(), Math.max(1, ModConfig.rebellionDays()) * Life.DAY);
        data.setDirty();
        DynastyService.announce(colony, link(Component.translatable("message.colonydynasty.rebellion", nameOf(data, rebel.server, colony, rebel.getUUID()), ModConfig.rebellionDays())));
    }

    /** 성인 시민이 지금 누구 편인지. */
    public static Rebellion.Sides sides(DynastyData data, IColony colony, House throne) {
        Person rebel = data.played(throne.rebellion.player);
        Person king = data.played(king(colony));
        List<int[]> opinions = new ArrayList<>();
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (!citizen.isChild()) {
                Person person = Citizens.person(data, citizen);
                opinions.add(new int[]{SocialService.opinion(data, rebel, person), king == null ? 0 : SocialService.opinion(data, king, person)});
            }
        }
        return Rebellion.Sides.count(opinions);
    }

    static boolean claims(DynastyData data, House throne) {
        return data.state.royal(throne, data.played(throne.rebellion.player));
    }

    /** PlayerService.INTERVAL마다 부른다. 왕과 반란자가 모두 접속해 있을 때만 시간이 흐른다. */
    static void tick(DynastyData data, IColony colony) {
        House throne = data.state.houseOf(Citizens.key(colony));
        if (throne == null || throne.rebellion == null) {
            return;
        }
        UUID player = throne.rebellion.player;
        if (!ModConfig.rebellion() || player.equals(king(colony)) || !member(data, player, colony) || !eligible(data, player, throne)) {
            throne.rebellion = null;
            data.setDirty();
            say(colony, "rebellion_over");
            return;
        }
        MinecraftServer server = DynastyService.level(colony).getServer();
        ServerPlayer rebel = online(server, player);
        if (rebel == null || online(server, king(colony)) == null) {
            return;
        }
        throne.rebellion.ticks -= PlayerService.INTERVAL;
        data.setDirty();
        if (throne.rebellion.ticks <= 0) {
            resolve(data, colony, throne, rebel);
        }
    }

    /** 반란의 결판. 이겼으면 true. */
    public static boolean resolve(DynastyData data, IColony colony, House throne, ServerPlayer rebel) {
        if (ownsColony(rebel, colony) || !sides(data, colony, throne).overthrows(claims(data, throne))) {
            defeat(data, colony, throne, rebel.server);
            return false;
        }
        String old = nameOf(data, rebel.server, colony, king(colony));
        String name = nameOf(data, rebel.server, colony, rebel.getUUID());
        House now = enthrone(data, colony, throne, rebel, true);
        DynastyService.lose(colony, data, now, (int) Math.round(now.prestige * ModConfig.rules().crisisLoss()), false);
        SocialService.personOf(data, rebel).impress(10);
        say(colony, "rebellion_won", name, old, now.name);
        return true;
    }

    /** 진 반란자는 대신 자리와 가문의 위신 일부를 잃고, 한동안 다시 일어나지 못한다. */
    private static void defeat(DynastyData data, IColony colony, House throne, MinecraftServer server) {
        UUID rebel = throne.rebellion.player;
        throne.rebellion = null;
        data.roles.get(rebel).truce = now(server) + ModConfig.truceDays() * Life.DAY;
        House own = data.state.house(data.played(rebel).house);
        if (own != null && own.noble) {
            DynastyService.lose(colony, data, own, (int) Math.round(own.prestige * ModConfig.rules().crisisLoss()), false);
        }
        if (minister(colony, rebel)) {
            rank(colony, rebel, account(server, colony, rebel), colony.getPermissions().getRankFriend());
        }
        data.setDirty();
        say(colony, "rebellion_lost", nameOf(data, server, colony, rebel));
    }

    /** 반란의 형편을 보여 주는 한 줄. */
    static Component news(DynastyData data, IColony colony, House throne) {
        Rebellion.Sides sides = sides(data, colony, throne);
        return Component.translatable("gui.colonydynasty.realm.rebellion", days(throne.rebellion.ticks), sides.rebel(), sides.king(), sides.undecided());
    }
}
