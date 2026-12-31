package com.neighborsbear.colonydynasty.world;

import net.minecraft.network.chat.MutableComponent;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Spot;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Court;
import com.neighborsbear.colonydynasty.core.Conscription;
import com.neighborsbear.colonydynasty.core.Law;
import com.neighborsbear.colonydynasty.core.Levy;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.core.Youth;
import net.minecraft.core.BlockPos;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Nation;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Party;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Petition;
import com.neighborsbear.colonydynasty.core.Reform;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.RealmDeed;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Rivalry;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Servant;
import com.neighborsbear.colonydynasty.core.Story;
import com.neighborsbear.colonydynasty.core.Tale;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.Want;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import com.minecolonies.api.sounds.EventType;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 왕국 화면의 내용. 탭마다 왼쪽 목록과, 고른 줄의 글과 버튼을 만들어 보낸다. */
public final class Board {
    public enum Tab {
        FOLK, GUILD, REALM, COURT, YOUTH, WORLD, NATION, LAW, VOYAGE, LIFE, STORY, COMMAND;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Tab byKey(String key) {
            for (Tab tab : values()) {
                if (tab.key().equals(key)) {
                    return tab;
                }
            }
            return REALM;
        }
    }

    private static final int GREEN = 0xFF5FA046;
    private static final int GRAY = 0xFF9A958A;
    private static final int RED = 0xFFB8443A;
    private static final int GOLD = 0xFFD9A520;
    /** 한 번에 보내는 줄 수. */
    private static final int ROWS = 60;
    private static final int CANDIDATES = 6;
    private static final int FEAST = 12;
    /** 게시판에 붙은 부탁의 줄. 뒤에 마을의 번호가 붙는다. */
    private static final String WISH = "wish:";
    /** 팀 기억 줄의 번호표 머리. 뒤에 팀 번호가 붙는다. */
    private static final String PARTY_ROW = "party:";
    /** 국가 화면에서 화폐의 줄. */
    private static final String COIN = "coin:";

    /** 한 화면의 내용. */
    private static final class Page {
        final List<Component> header = new ArrayList<>();
        final CompoundTag tag = new CompoundTag();
        final ListTag rows = new ListTag();
        final List<Component> lines = new ArrayList<>();
        final ListTag acts = new ListTag();
        String selected = "";

        /** 목록에 한 줄을 더한다. 고른 것이 없으면 첫 줄이 고른 줄이 된다. 이 줄이 고른 줄이면 true. */
        /** 이름이 아이템처럼 보는 사람의 언어로 나와야 하는 줄. */
        boolean row(String id, Component name, Component sub, int dot, boolean mark) {
            boolean chosen = row(id, name.getString(), sub, dot, mark);
            rows.getCompound(rows.size() - 1).putString("label", Net.write(name));
            return chosen;
        }

        boolean row(String id, String name, Component sub, int dot, boolean mark) {
            CompoundTag row = new CompoundTag();
            row.putString("id", id);
            row.putString("name", name);
            row.putString("sub", Net.write(sub));
            row.putInt("dot", dot);
            row.putBoolean("mark", mark);
            rows.add(row);
            if (selected.isEmpty()) {
                selected = id;
            }
            return selected.equals(id);
        }

        void act(Act act) {
            String name = "act.colonydynasty." + act.key().split("/")[0];
            button(act.key(), Component.translatable(name, act.args()), act.why() != null ? act.why() : Component.translatable(name + ".tip", act.args()), act.why() == null, act.grave());
        }

        void button(String key, Component name, Component tip, boolean active, boolean grave) {
            CompoundTag button = new CompoundTag();
            button.putString("act", key);
            button.putString("name", Net.write(name));
            button.putString("tip", Net.write(tip));
            button.putBoolean("active", active);
            button.putBoolean("grave", grave);
            acts.add(button);
        }

        void line(String key, Object... args) {
            lines.add(text(key, args));
        }
    }

    private Board() {
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("text.colonydynasty." + key, args);
    }

    // ---- 열기와 요청 ----

    public static void open(ServerPlayer player, Tab tab) {
        send(player, tab, "", null, null);
    }

    /** 삶 탭을 약속 줄을 고른 채로 연다. */
    public static void openPromises(ServerPlayer player) {
        send(player, Tab.LIFE, "promises", null, null);
    }

    /** 이웃 사람과 이야기한다. */
    public static void openFolk(ServerPlayer player, Townsman townsman) {
        Land land = WorldData.get(player.server).lands.get(townsman.land);
        if (land == null) {
            // 땅이 사라진 정착지 없는 사람도 인사할 수 있다
            if (!townsman.lodger) {
                return;
            }
            townsman.speak(EventType.GREETING);
            send(player, Tab.FOLK, "person", SocialService.say("folk.hello", new Random(), 0), townsman);
            return;
        }
        Lands.meetLand(player, land);
        Residents.onTalk(player, land, townsman);
        Relation relation = land.relation(player.getUUID());
        townsman.speak(relation.war != null || relation.hostile() ? EventType.UNHAPPY : new Random().nextBoolean() ? EventType.GREETING : EventType.INTERACTION);
        Component said = relation.war != null ? SocialService.say("folk.war", new Random(), 0)
                : relation.hostile() ? SocialService.say("folk.hate", new Random(), 0) : townsman.job == Folk.ADVENTURER ? SocialService.say("folk.adventurer", new Random(), 0)
                : townsman.job == Folk.WRANGLER ? SocialService.say("folk.wrangler", new Random(), 0)
                : townsman.job == Folk.BANKER ? SocialService.say("folk.banker", new Random(), 0)
                : townsman.job == Folk.SHIPWRIGHT ? SocialService.say("folk.shipwright", new Random(), 0)
                : Secrets.hushed(player.server, land) ? SocialService.say("folk.hush", new Random(), 0) : SocialService.say(Guilds.famous(player) && new Random().nextInt(3) == 0 ? "folk.renown" : "folk.hello", new Random(), 0);
        if (townsman.job == Folk.CLERK && Guilds.at(player) != null) {
            send(player, Tab.GUILD, "guild", said, townsman);
            return;
        }
        send(player, Tab.FOLK, "person", said, townsman);
    }

    static void receive(ServerPlayer player, CompoundTag tag) {
        Tab tab = Tab.byKey(tag.getString("tab"));
        if (tab == Tab.COMMAND) {
            // 지휘 탭은 게시판 대신 지휘 화면을 연다
            Commands.open(player);
            return;
        }
        String id = tag.getString("id");
        Townsman townsman = tag.contains("entity") && player.level().getEntity(tag.getInt("entity")) instanceof Townsman found
                && found.isAlive() && found.distanceToSqr(player) < 100 && found.land != null ? found : null;
        if (tab == Tab.FOLK && townsman == null) {
            tab = Tab.WORLD;
            id = "";
        }
        if (tab == Tab.GUILD && Guilds.at(player) == null) {
            tab = Tab.LIFE;
            id = "";
        }
        if (townsman != null) {
            townsman.hold(player);
        }
        Component said = null;
        String act = tag.getString("act");
        if (!act.isEmpty()) {
            // 화면에 보이던 버튼이라도 그사이 할 수 없게 되었을 수 있어 다시 확인한다
            CompoundTag offered = build(player, tab, id, townsman).acts.stream().map(t -> (CompoundTag) t)
                    .filter(t -> t.getString("act").equals(act)).findFirst().orElse(null);
            if (offered == null) {
                said = Component.translatable("message.colonydynasty.not_now").withStyle(ChatFormatting.DARK_RED);
            } else if (!offered.getBoolean("active")) {
                said = Net.read(offered.getString("tip")).copy().withStyle(ChatFormatting.DARK_RED);
            } else {
                String text = tag.getString("text");
                said = act(player, tab, id, act, text, townsman);
                if (said == null) {
                    return; // 다른 화면을 열었다
                }
            }
        }
        send(player, tab, id, said, townsman);
    }

    static void send(ServerPlayer player, Tab tab, String selected, Component said, Townsman townsman) {
        Page page = build(player, tab, selected, townsman);
        CompoundTag tag = page.tag;
        tag.putString("type", "board");
        tag.put("seals", pageSeals(player, tab, page.selected, townsman));
        tag.putString("tab", tab.key());
        tag.putString("selected", page.selected);
        tag.put("header", Views.write(page.header));
        tag.put("rows", page.rows);
        tag.put("lines", Views.write(page.lines));
        tag.put("acts", page.acts);
        ListTag tabs = new ListTag();
        for (Tab each : Tab.values()) {
            // 제도 탭은 정착지나 이웃을 다스리는 사람에게만 보인다
            if (each == Tab.COMMAND ? Commands.current(player) != null : each == Tab.FOLK ? townsman != null : each == Tab.LAW ? Nations.king(player.server, player.getUUID())
                    : each != Tab.GUILD || tab == Tab.GUILD || Guilds.at(player) != null) {
                tabs.add(StringTag.valueOf(each.key()));
            }
        }
        tag.put("tabs", tabs);
        // 답을 기다리는 사건이 있으면 어느 탭에서도 보이게 한다
        IColony colony = Citizens.colonyFor(player);
        House throne = colony == null ? null : DynastyData.get(player.server).state.houseOf(Citizens.key(colony));
        if (throne != null && throne.court != null && Realm.judges(player, colony)) {
            tag.putString("alert", Tab.COURT.key());
        }
        if (townsman != null) {
            tag.putInt("entity", townsman.getId());
        }
        if (said != null) {
            tag.putString("said", Net.write(said));
        }
        Net.toPlayer(player, tag);
    }

    /** 화면 위의 인장. 고른 줄에 맞춘다. 정착지나 이웃, 사람, 나, 길드만 보이고 나머지 탭은 비운다. */
    private static ListTag pageSeals(ServerPlayer player, Tab tab, String selected, Townsman townsman) {
        MinecraftServer server = player.server;
        DynastyData data = DynastyData.get(server);
        ListTag list = new ListTag();
        switch (tab) {
            case GUILD -> list.add(Signets.view(server, Signets.GUILD));
            case LIFE -> {
                return Signets.seals(server, SocialService.personOf(data, player));
            }
            case FOLK -> {
                Land land = townsman == null || townsman.land == null ? null : WorldData.get(server).lands.get(townsman.land);
                return viewOf(server, land == null ? null : Signets.groupOf(land));
            }
            case REALM -> {
                Person chosen = personOf(data, selected);
                // 플레이어의 줄은 계정의 id다
                return Signets.seals(server, chosen == null && uuidOf(selected) != null ? data.played(uuidOf(selected)) : chosen);
            }
            case WORLD -> {
                if (selected.startsWith(Rivals.ROW)) {
                    return viewOf(server, Signets.keyOf(server, uuidOf(selected.substring(Rivals.ROW.length()))));
                }
                Land land = WorldData.get(server).lands.get(uuidOf(selected));
                return viewOf(server, land == null ? null : Signets.groupOf(land));
            }
            default -> {
            }
        }
        return list;
    }

    /** 줄에 붙이는 이웃이나 다른 왕, 청혼한 사람의 인장. 줄의 "seals"로 간다. */
    private static void markRows(ServerPlayer player, Tab tab, Page page) {
        for (int i = 0; i < page.rows.size(); i++) {
            CompoundTag row = page.rows.getCompound(i);
            String id = row.getString("id");
            String key = null;
            if (id.startsWith(Rivals.ROW)) {
                key = Signets.keyOf(player.server, uuidOf(id.substring(Rivals.ROW.length())));
            } else if (tab == Tab.WORLD && WorldData.get(player.server).lands.containsKey(uuidOf(id))) {
                key = Signets.groupOf(WorldData.get(player.server).lands.get(uuidOf(id)));
            }
            if (key != null) {
                row.put("seals", viewOf(player.server, key));
            }
        }
    }

    /** 집단 하나의 인장 목록. 열쇠가 없으면 빈 목록이다. */
    private static ListTag viewOf(MinecraftServer server, String key) {
        ListTag list = new ListTag();
        if (key != null) {
            list.add(Signets.view(server, key));
        }
        return list;
    }

    private static UUID uuidOf(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException | NullPointerException wrong) {
            return null;
        }
    }

    private static Person personOf(DynastyData data, String id) {
        UUID uuid = uuidOf(id);
        return uuid == null ? null : data.state.person(uuid);
    }

    private static Page build(ServerPlayer player, Tab tab, String selected, Townsman townsman) {
        Page page = new Page();
        page.selected = selected;
        fill(player, tab, page, townsman);
        markRows(player, tab, page);
        boolean there = page.rows.stream().anyMatch(row -> ((CompoundTag) row).getString("id").equals(page.selected));
        if (!there && page.rows.size() > 0) {
            // 고른 줄이 없어졌으면 첫 줄을 고른다
            return build(player, tab, "", townsman);
        }
        return page;
    }

    private static void fill(ServerPlayer player, Tab tab, Page page, Townsman townsman) {
        switch (tab) {
            case FOLK -> folk(player, page, townsman);
            case GUILD -> guild(player, page);
            case REALM -> realm(player, page);
            case COURT -> court(player, page);
            case YOUTH -> youth(player, page);
            case WORLD -> world(player, page);
            case NATION -> nation(player, page);
            case LAW -> law(player, page);
            case VOYAGE -> voyage(player, page);
            case LIFE -> life(player, page);
            case STORY -> story(player, page);
            case COMMAND -> {
            }
        }
    }

    /** 글로 돌려줄 답. 다른 화면을 열었으면 null. */
    private static Component act(ServerPlayer player, Tab tab, String id, String act, String text, Townsman townsman) {
        WorldData data = WorldData.get(player.server);
        if (tab == Tab.LIFE && act.equals("my_tree")) {
            // 가계도는 따로 연다. 닫으면 이 화면으로 돌아온다
            Views.openTree(player, SocialService.personOf(DynastyData.get(player.server), player));
            return null;
        }
        IColony colony = Citizens.colonyFor(player);
        if (act.equals("roster_squad")) {
            Rosters.open(player, Rosters.SQUAD, 0, 0, null, null);
            return null;
        }
        if (act.startsWith("battle_") && (tab == Tab.WORLD || tab == Tab.LIFE)) {
            // 싸움 전에 데려갈 사람과 남길 사람을 고른다. 화면의 시작 버튼이 싸움을 연다
            UUID target = tab == Tab.LIFE ? Residents.home(player).land : UUID.fromString(id);
            Rosters.open(player, Rosters.BATTLE, 0, 0, act.substring("battle_".length()), target);
            return null;
        }
        if (act.equals("peace") && (tab == Tab.WORLD || tab == Tab.LIFE)) {
            // 화평 화면은 따로 연다. 열지 못했으면 까닭을 글로 돌려준다
            Land target = data.lands.get(tab == Tab.LIFE ? Residents.home(player).land : UUID.fromString(id));
            if (target == null) {
                return answer(Result.fail("not_now"));
            }
            Result opened = Negotiations.open(player, target);
            return opened.success() ? null : answer(opened);
        }
        if (act.equals("seal")) {
            return seal(player, tab, id, colony, data);
        }
        if (act.equals("seal_again")) {
            String key = sealKey(tab, id, colony, data);
            return key == null ? answer(Result.fail("not_now")) : Signets.reengrave(player, key);
        }
        if (id.startsWith(WISH)) {
            // 줄은 마을의 번호와 그 마을이 바라는 것의 차례로 되어 있다
            String[] key = id.split(":");
            return answer(Wants.act(player, data.lands.get(UUID.fromString(key[1])), Integer.parseInt(key[2]), act));
        }
        return switch (tab) {
            case FOLK -> {
                Land land = data.lands.get(townsman.land);
                if (id.equals("person") && act.startsWith("wish")) {
                    int line = Wants.of(player, land).stream().filter(p -> p.want().asker() == townsman.slot).findFirst().orElseThrow().line();
                    yield answer(Wants.act(player, land, line, act));
                }
                if (!id.equals("person")) {
                    yield land(player, land, act);
                }
                if (act.equals("exchange")) {
                    Exchange.open(player, townsman);
                    yield null;
                }
                if (act.equals("trade")) {
                    Market.open(player, land, townsman);
                    yield null;
                }
                Component said = Residents.folkAct(player, land, townsman, act);
                if (townsman.isRemoved()) {
                    player.sendSystemMessage(said);
                    player.closeContainer();
                    Net.toPlayer(player, closed());
                    yield null;
                }
                yield said;
            }
            case GUILD -> {
                Result result = Guilds.act(player, act);
                yield result == null ? null : answer(result);
            }
            case REALM -> {
                RealmDeed deed = RealmDeed.byKey(act);
                Result result = Realm.act(player, colony, UUID.fromString(id), deed);
                yield deed == RealmDeed.FOUND && result.success() ? null : answer(result);
            }
            case COURT -> {
                yield answer(courtAct(player, colony, id, act));
            }
            case YOUTH -> {
                DynastyData dynasty = DynastyData.get(player.server);
                Person child = dynasty.state.person(UUID.fromString(id));
                // 빙의해서 아이가 된 플레이어 자신은 보육원에 맡기지 않고 바로 배운다
                Person self = dynasty.played(player.getUUID());
                if (self != null && self.id.equals(child.id)) {
                    yield answer(Schooling.act(dynasty, child, act));
                }
                Result done = Nursery.act(dynasty, player, colony, child, act);
                yield answer(done != null ? done : Schooling.act(dynasty, child, act));
            }
            case WORLD -> id.startsWith(Rivals.ROW) ? answer(Rivals.act(player, UUID.fromString(id.substring(Rivals.ROW.length())), act))
                    : land(player, data.lands.get(UUID.fromString(id)), act);
            case NATION -> answer(nationAct(player, id, act, text));
            case LAW -> answer(Policies.act(player, act));
            case VOYAGE -> {
                if (act.equals("route_drop")) {
                    data.routes.removeIf(route -> route.id.toString().equals(id) && route.player.equals(player.getUUID()));
                    data.setDirty();
                    yield answer(Result.ok("done"));
                }
                if (act.equals("roster_voyage")) {
                    Rosters.open(player, Rosters.VOYAGE, 0, 0, null, null);
                    yield null;
                }
                if (id.startsWith(PARTY_ROW)) {
                    long party = Long.parseLong(id.substring(PARTY_ROW.length()));
                    if (act.equals("party_send")) {
                        Rosters.open(player, Rosters.VOYAGE, 0, party, null, null);
                        yield null;
                    }
                    yield answer(Rosters.partyAct(player, party, act));
                }
                IColony own = Nations.colonies(player.server, player.getUUID()).get(0);
                if (id.equals(Trade.TEAM)) {
                    yield answer(Trade.send(player, own, null, act));
                }
                ICitizenData citizen = Citizens.find(own, UUID.fromString(id));
                if (citizen == null) {
                    yield answer(Result.fail("not_citizen"));
                }
                yield answer(Trade.send(player, own, citizen, act));
            }
            case LIFE -> act.equals("home_here") ? Households.hearth(player) : land(player, data.lands.get(Residents.home(player).land), act);
            case STORY, COMMAND -> null;
        };
    }

    /** 인장 꾸미기. 화면을 열었으면 null. 수장이 아니면 이유를 돌려준다. */
    private static Component seal(ServerPlayer player, Tab tab, String id, IColony colony, WorldData data) {
        String key = sealKey(tab, id, colony, data);
        return key == null ? answer(Result.fail("not_now")) : Signets.open(player, key);
    }

    /** 화면이 가리키는 집단의 인장 열쇠. 없으면 null. */
    private static String sealKey(Tab tab, String id, IColony colony, WorldData data) {
        Land land = tab == Tab.WORLD ? data.lands.get(UUID.fromString(id)) : null;
        return tab == Tab.REALM && colony != null ? Signets.groupOf(colony) : land != null ? Signets.groupOf(land) : null;
    }

    private static CompoundTag closed() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "close");
        return tag;
    }

    private static Component land(ServerPlayer player, Land land, String act) {
        if (act.equals("colonize")) {
            Result result = Colonize.colonize(player, land);
            if (!result.success()) {
                return answer(result);
            }
            // 이웃이 사라졌으니 화면을 닫는다. 왕조를 여는 화면이 뒤따를 수 있다
            Net.toPlayer(player, closed());
            player.sendSystemMessage(answer(result));
            Colonize.greet(player);
            return null;
        }
        boolean home = Residents.homeActs(player, land).stream().anyMatch(a -> a.key().equals(act));
        return answer(home ? Residents.homeAct(player, land, act) : Diplomacy.act(player, land, act));
    }

    /** 양피지 위에서 읽히는 색으로 바꾼다. */
    private static Component answer(Result result) {
        return result.message().copy().withStyle(result.success() ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED);
    }

    // ---- 이웃 사람 ----

    /** 땅이 사라진 정착지 없는 사람의 대화 화면. 땅과 관계된 줄은 빼고, 대화와 행동만 보인다. */
    /** 정착지 밖에서 함께 사는 사람이 나에게 누구인지. */
    private static Component kin(DynastyData data, Person me, Person other) {
        return text(other.id.equals(me.partner) || me.spouses.contains(other.id) ? "lodger_spouse"
                : data.state.raisedBy(me.id).contains(other) ? "lodger_child"
                : data.state.raisedBy(other.id).contains(me) ? "lodger_parent" : "lodger_with");
    }

    private static void lodgerFolk(ServerPlayer player, Page page, Townsman townsman) {
        DynastyData data = DynastyData.get(player.server);
        Person other = data.state.person(townsman.guise);
        if (other == null) {
            return;
        }
        Component job = kin(data, SocialService.personOf(data, player), other);
        page.header.add(Component.literal(other.name));
        page.header.add(job);
        if (page.row("person", other.name, job, GREEN, false)) {
            Bond bond = SocialService.bond(data, SocialService.personOf(data, player), other);
            page.tag.putInt("opinion", bond.opinion);
            page.tag.put("log", Views.write(Texts.opinionLog(bond)));
            page.tag.put("look", Villages.look(player.serverLevel(), townsman));
            page.tag.putBoolean("child", townsman.isBaby());
            page.lines.add(Component.literal(other.name));
            page.line("personality", Component.translatable("personality.colonydynasty." + other.personality().key()));
            Lodger lodger = Households.lodgerOf(player.server, townsman.guise);
            if (lodger != null) {
                page.lines.add(text(lodger.mode == Lodger.FOLLOW ? "lodger_follow" : lodger.mode == Lodger.WAIT ? "lodger_wait" : "lodger_home"));
            }
            List<Component> profile = Texts.profile(data.state, other);
            page.lines.addAll(profile.subList(1, profile.size()));
            Residents.folkActs(player, null, townsman).forEach(page::act);
        }
    }

    private static void folk(ServerPlayer player, Page page, Townsman townsman) {
        DynastyData data = DynastyData.get(player.server);
        Land land = WorldData.get(player.server).lands.get(townsman.land);
        if (land == null) {
            lodgerFolk(player, page, townsman);
            return;
        }
        Person other = Lands.meet(player.server, land, townsman);
        Component job = townsman.lodger ? kin(data, SocialService.personOf(data, player), other) : Component.translatable("folk.colonydynasty." + townsman.job.key());
        page.header.add(Component.literal(other.name));
        page.header.add(townsman.lodger ? job : text(townsman.job == Folk.ADVENTURER ? "folk_at" : "folk_of", land.name, job));
        Relation relation = land.relation(player.getUUID());
        if (page.row("person", other.name, job, GREEN, false)) {
            Bond bond = SocialService.bond(data, SocialService.personOf(data, player), other);
            page.tag.putInt("opinion", bond.opinion);
            page.tag.put("log", Views.write(Texts.opinionLog(bond)));
            page.tag.put("look", Villages.look(player.serverLevel(), townsman));

            page.tag.putBoolean("child", townsman.isBaby());
            page.lines.add(Component.literal(other.name));
            // 성별과 나이, 혼인 상태를 성격보다 먼저 보인다. 시민 창과 같은 순서다
            List<Component> profile = Texts.profile(data.state, other);
            int marriage = Texts.marriage(data.state, other, null).size();
            page.lines.addAll(profile.subList(1, 2 + marriage));
            page.line("personality", Component.translatable("personality.colonydynasty." + other.personality().key()));
            Lodger lodger = townsman.lodger ? Households.lodgerOf(player.server, townsman.guise) : null;
            if (lodger != null) {
                page.lines.add(text(lodger.mode == Lodger.FOLLOW ? "lodger_follow" : lodger.mode == Lodger.WAIT ? "lodger_wait" : "lodger_home"));
            }
            page.lines.addAll(profile.subList(2 + marriage, profile.size()));
            Component wish = Portraits.wish(player, bond, other);
            if (wish != null) {
                page.lines.add(1, wish);
            }
            for (Wants.Post post : Wants.of(player, land)) {
                if (townsman.guise == null && post.want().asker() == townsman.slot) {
                    page.lines.add(1, Wants.text(player, land, post).copy().withStyle(ChatFormatting.DARK_GREEN));
                    Wants.acts(player, land, post, false).forEach(page::act);
                }
            }
            Component secret = Secrets.line(player, townsman);
            if (secret != null) {
                page.lines.add(1, secret);
            }
            Residents.folkActs(player, land, townsman).forEach(page::act);
        }
        if (page.row("land", land.name, Component.translatable("scale.colonydynasty." + land.scale.key()), color(relation), alert(player, land))) {
            describe(player, page, land);
        }
        wishes(player, page, land, land, false);
    }

    // ---- 모험가 길드 ----

    private static void guild(ServerPlayer player, Page page) {
        Guilds.Place place = Guilds.at(player);
        if (place == null) {
            page.header.add(text("guild_gone"));
            return;
        }
        page.header.add(text("guild", place.name()));
        page.header.add(text(Guilds.member(player) ? "guild_member" : "guild_guest", Component.translatable("renown.colonydynasty." + Guilds.renown(player).key())));
        if (page.row("guild", place.name(), text("guild_desk"), GOLD, false)) {
            page.lines.addAll(Guilds.lines(player));
            Guilds.acts(player).forEach(page::act);
        }
        for (Land land : Guilds.board(player, place)) {
            wishes(player, page, land, place.land(), true);
        }
    }

    /**
     * 이 마을이 바라는 것마다 한 줄.
     *
     * @param here  지금 있는 마을. 없으면 null
     * @param board 길드의 게시판인지. 다른 화면에서는 마을의 줄 아래에 들여 적는다
     */
    private static void wishes(ServerPlayer player, Page page, Land land, Land here, boolean board) {
        for (Wants.Post post : Wants.of(player, land)) {
            Want want = post.want();
            boolean taken = post.favor().taken();
            if (board && !taken && land != here && !Guilds.reaches(player, land)) {
                continue;
            }
            String asker = Villages.nameOf(player.server, land, want.asker());
            Component sub = taken ? text("guild_taken") : !board ? text("wish_row") : land == here ? text("here") : where(player, land);
            if (page.row(WISH + land.id + ":" + post.line(), board ? asker : "  " + asker, !board ? sub : land == here && !taken ? Component.literal(land.name) : Component.literal(land.name + ", ").append(sub), taken ? GREEN : GRAY, false)) {
                page.tag.put("look", Villages.look(player.serverLevel(), land.slot(want.asker()), land.female(want.asker()), Folk.of(want.asker())));
                page.lines.add(text("land_title", land.name, Component.translatable("scale.colonydynasty." + land.scale.key())));
                page.lines.add(where(player, land));
                page.lines.add(Wants.text(player, land, post).copy().withStyle(ChatFormatting.DARK_GREEN));
                if (land != here) {
                    page.line("guild_far", land.name);
                }
                Wants.acts(player, land, post, board).forEach(page::act);
            }
        }
    }

    // ---- 왕과 시민 ----

    private static void realm(ServerPlayer player, Page page) {
        IColony colony = Citizens.colonyFor(player);
        if (colony == null) {
            page.header.add(text("no_colony"));
            return;
        }
        DynastyData data = DynastyData.get(player.server);
        House throne = data.state.houseOf(Citizens.key(colony));
        page.header.add(throne == null ? Component.literal(colony.getName()) : text("overview", throne.name, Texts.rank(throne.rank()), colony.getName()));
        page.header.add(throne == null ? Component.translatable("why.colonydynasty.no_throne") : throne.rebellion != null ? Realm.news(data, colony, throne)
                : text("king", Realm.nameOf(data, player.server, colony, Realm.king(colony))));
        Set<UUID> subjects = Realm.subjects(data, colony);
        subjects.add(player.getUUID());
        if (page.selected.isEmpty()) {
            // 왕은 먼저 청원한 사람을, 다른 사람은 자기 자신을 본다
            page.selected = (throne != null && Realm.isKing(player, colony) && !throne.petitions.isEmpty() ? throne.petitions.get(0).player() : player.getUUID()).toString();
        }
        for (UUID id : subjects) {
            Person person = data.played(id);
            House house = person == null ? null : data.state.house(person.house);
            Petition petition = throne == null ? null : throne.petition(id);
            Component station = Component.translatable("station.colonydynasty." + Realm.station(data, colony, id));
            String name = Realm.nameOf(data, player.server, colony, id);
            if (page.row(id.toString(), name, house == null ? station : Component.translatable("station.colonydynasty.house", station, house.name),
                    Realm.online(player.server, id) != null ? GREEN : GRAY, petition != null)) {
                page.lines.add(Component.literal(name));
                page.lines.add(station);
                subject(player, page, data, colony, throne, id, person, house, petition);
            }
        }
        // 정착지의 인장은 수장이 꾸민다. 고른 사람과 상관없이 맨 아래에 둔다
        String seal = Signets.groupOf(colony);
        if (Signets.isHead(player.server, player, seal)) {
            page.act(Act.of("seal", null));
            page.act(Act.of("seal_again", null));
        }
    }

    private static void subject(ServerPlayer viewer, Page page, DynastyData data, IColony colony, House throne, UUID id, Person person, House house, Petition petition) {
        if (house != null) {
            page.line("profile_house", house.name, person.houseGeneration);
            page.line("prestige_max", house.prestige);
        }
        if (person != null) {
            page.lines.addAll(Texts.marriage(data.state, person, null));
            DynastyService.meetAll(data, colony);
            if (!data.state.residents(person).isEmpty()) {
                page.line("family_share", Texts.percent(data.state.familyShare(person)));
                page.line("family_share_tip");
            }
        }
        if (throne != null && id.equals(throne.successor)) {
            page.lines.add(text("successor").copy().withStyle(ChatFormatting.DARK_GREEN));
        }
        if (throne != null && throne.rebellion != null && id.equals(throne.rebellion.player)) {
            page.lines.add(text("rebel").copy().withStyle(ChatFormatting.DARK_RED));
        }
        if (petition != null) {
            page.lines.add(text("petition", Component.translatable("petition.colonydynasty." + petition.kind().key(), Realm.subject(data, petition))).copy().withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (person != null) {
            page.tag.put("look", Looks.of(data, viewer.serverLevel(), person));
        }
        for (RealmDeed deed : RealmDeed.values()) {
            Component obstacle = Realm.obstacle(data, colony, viewer, id, deed);
            if (obstacle == null || !obstacle.getString().isEmpty()) {
                String name = "realm.colonydynasty." + deed.key();
                page.button(deed.key(), Component.translatable(name), obstacle != null ? obstacle
                        : Component.translatable(name + ".tip", deed == RealmDeed.ASSASSINATE ? new Object[]{Texts.percent(Realm.odds(data, colony, viewer.getUUID(), id)), Money.gold(Realm.MURDER_GOLD)} : new Object[0]), obstacle == null, deed.grave());
            }
        }
    }

    // ---- 조정 ----

    private static void court(ServerPlayer player, Page page) {
        IColony colony = Citizens.colonyFor(player);
        DynastyData data = DynastyData.get(player.server);
        House throne = colony == null ? null : data.state.houseOf(Citizens.key(colony));
        if (throne == null) {
            page.header.add(text(colony == null ? "no_colony" : "no_throne_yet"));
            if (colony != null) {
                servants(player, page, data, colony);
            }
            return;
        }
        boolean king = Realm.isKing(player, colony);
        page.header.add(text("overview", throne.name, Texts.rank(throne.rank()), colony.getName()));
        page.header.add(text(throne.anointed != null && data.played(Realm.king(colony)) != null && data.played(Realm.king(colony)).id.equals(throne.anointed) ? "anointed" : "not_anointed"));
        if (throne.court != null && Realm.judges(player, colony) && CourtService.stands(data, colony, throne)
                && page.row("event", CourtService.title(throne.court.event()), text("court_left", String.format(Locale.ROOT, "%.1f", throne.courtTicks / (double) Life.DAY)), RED, true)) {
            event(player, page, data, throne);
        }
        Faction faction = Offices.faction(data, colony);
        if (page.row("people", text("people"), faction == null ? text("calm") : text("faction_share", Texts.percent(faction.share())),
                faction == null ? GREEN : faction.share() >= Faction.DEMAND ? RED : GOLD, false)) {
            if (faction == null) {
                page.line("calm");
                page.line("calm_long");
            } else {
                page.tag.put("look", Looks.of(data, player.serverLevel(), faction.leader()));
                page.lines.add(text("faction", faction.leader().name));
                page.line("faction_long", faction.followers().size(), faction.adults(), Texts.percent(faction.share()), Texts.percent(Faction.DEMAND));
                page.line("faction_near", String.join(", ", faction.closest(4).stream().map(p -> p.name).toList()));
            }
            if (king) {
                page.act(Act.of("feast", CourtService.gold(player) < FEAST ? Act.why("gold", Money.gold(FEAST)) : null, Money.gold(FEAST)));
            }
        }
        for (Office office : Office.values()) {
            Person holder = Offices.holder(data, colony, office);
            Component title = Component.translatable("office.colonydynasty." + office.key());
            if (!page.row(office.key(), title, holder == null ? text("vacant") : Component.literal(holder.name), holder == null ? GRAY : GREEN, false)) {
                continue;
            }
            Component aptitude = Component.translatable("aptitude.colonydynasty." + office.aptitude.key());
            page.lines.add(title);
            page.lines.add(Component.translatable("office.colonydynasty." + office.key() + ".tip"));
            if (holder != null) {
                page.tag.put("look", Looks.of(data, player.serverLevel(), holder));
                page.line("office_holder", holder.name, aptitude, holder.effective(office.aptitude), Texts.percent(Office.skill(holder, office)));
                if (king) {
                    page.act(Act.of("unseat", null));
                }
            }
            if (king) {
                colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(data, c)).filter(p -> p != holder)
                        .sorted(Comparator.comparingInt((Person p) -> -p.effective(office.aptitude))).limit(CANDIDATES)
                        .forEach(p -> page.act(Act.of("seat/" + p.id, null, p.name, p.effective(office.aptitude), aptitude)));
            }
        }
        servants(player, page, data, colony);
    }

    /** 답을 기다리는 궁정 사건. 고를 수 있는 답이 그대로 버튼이 된다. */
    private static void event(ServerPlayer player, Page page, DynastyData data, House throne) {
        Court court = throne.court;
        List<Person> people = CourtService.people(data, court);
        List<String> names = people.stream().map(p -> p.name).toList();
        String key = "court.colonydynasty." + court.event().key();
        page.tag.put("look", Looks.of(data, player.serverLevel(), people.get(0)));
        page.tag.putBoolean("child", !people.get(0).adult);
        page.lines.add(CourtService.title(court.event()));
        page.lines.add(Component.translatable(key + ".story." + court.story(), CourtService.names(people, throne)));
        for (Person person : people) {
            page.line("court_person", person.name, String.format("%+d", SocialService.bond(data, SocialService.personOf(data, player), person).opinion));
        }
        int gold = CourtService.gold(player);
        double[] shrink = CourtService.courtShrink(data, throne);
        for (int i = 0; i < court.event().choices.size(); i++) {
            CourtEvent.Choice choice = court.event().choices.get(i);
            Component price = CourtTexts.price(choice);
            Component tip = Component.empty().append(price).append(price.getString().isEmpty() ? "" : "\n").append(CourtTexts.details(choice, names, shrink));
            boolean poor = gold < choice.gold();
            page.button("answer/" + i, Component.translatable(key + "." + choice.key(), CourtService.names(people, throne)), poor ? Act.why("gold", Money.gold(choice.gold())) : tip, !poor, false);
        }
    }

    /** 급여를 주고 두는 사람들. */
    private static void servants(ServerPlayer player, Page page, DynastyData data, IColony colony) {
        for (Servant role : Servant.values()) {
            List<Person> hired = Servants.hired(data, player, colony, role);
            Component title = Component.translatable("servant.colonydynasty." + role.key());
            if (page.row(role.key(), title, hired.isEmpty() ? text("vacant") : Component.literal(String.join(", ", hired.stream().map(p -> p.name).toList())), hired.isEmpty() ? GRAY : GREEN, false)) {
                page.lines.add(title);
                page.lines.add(Component.translatable("servant.colonydynasty." + role.key() + ".tip"));
                page.lines.addAll(Servants.lines(data, player, colony, role));
                if (!hired.isEmpty()) {
                    page.tag.put("look", Looks.of(data, player.serverLevel(), Citizens.find(colony, hired.get(0).id)));
                }
                Servants.acts(data, player, colony, role).forEach(page::act);
            }
        }
    }

    private static Result courtAct(ServerPlayer player, IColony colony, String id, String act) {
        DynastyData data = DynastyData.get(player.server);
        if (Servant.byKey(id) != null) {
            return Servants.act(data, player, colony, Servant.byKey(id), act);
        }
        House throne = data.state.houseOf(Citizens.key(colony));
        if (act.startsWith("answer/")) {
            return CourtService.answer(data, colony, throne, player, Integer.parseInt(act.substring(7)), Math.random(), false);
        }
        if (act.equals("feast")) {
            CourtService.pay(player, FEAST);
            Person king = SocialService.personOf(data, player);
            colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).forEach(c -> SocialService.bond(data, king, Citizens.person(data, c)).change(5, "reason.colonydynasty.feast"));
            data.setDirty();
            return Result.ok("feast");
        }
        Office office = Office.valueOf(id.toUpperCase(Locale.ROOT));
        if (act.equals("unseat")) {
            Person holder = Offices.holder(data, colony, office);
            SocialService.bond(data, SocialService.personOf(data, player), holder).change(-15, "reason.colonydynasty.unseat");
            throne.offices.remove(office);
            data.setDirty();
            return Result.ok("unseated", holder.name);
        }
        Person person = data.state.person(UUID.fromString(act.substring(act.indexOf('/') + 1)));
        Offices.seat(data, throne, office, person);
        SocialService.bond(data, SocialService.personOf(data, player), person).change(8, "reason.colonydynasty.seat");
        return Result.ok("seated", person.name, Component.translatable("office.colonydynasty." + office.key()));
    }

    // ---- 교육 ----

    private static void youth(ServerPlayer player, Page page) {
        IColony colony = Citizens.colonyFor(player);
        DynastyData data = DynastyData.get(player.server);
        List<ICitizenData> children = new ArrayList<>(colony == null ? List.of() : Schooling.children(data, player, colony));
        boolean nursery = colony != null && Nursery.at(colony) != null;
        if (colony != null) {
            // 보육원에 다니는 아이와 돌볼 사람이 없는 아이, 가문이 없는 내 아이도 보인다
            Person me = SocialService.personOf(data, player);
            colony.getCitizenManager().getCitizens().stream().filter(c -> c.isChild() && !children.contains(c) && (nursery ? Nursery.attends(data, c) : Adoptions.orphan(data, c)
                    || Citizens.person(data, c).family().anyMatch(me.id::equals))).limit(ROWS).forEach(children::add);
        }
        // 빙의해서 아이가 된 플레이어 자신도 배울 수 있다. 정착지가 없어도 보인다
        Person self = data.played(player.getUUID());
        boolean selfLearns = self != null && !self.adult;
        page.header.add(colony == null ? text("no_colony") : text("youth", colony.getName()));
        boolean any = !children.isEmpty() || selfLearns;
        page.header.add(text(any ? nursery ? "nursery_how" : "youth_how" : nursery ? "nursery_none" : "youth_none"));
        if (selfLearns) {
            // 스승은 지금 서 있는 곳이 아니라 사는 정착지에서 고른다
            pupil(player, page, data, Citizens.home(player), nursery, self, null);
        }
        for (ICitizenData citizen : children) {
            pupil(player, page, data, colony, nursery, Citizens.person(data, citizen), citizen);
        }
    }

    /** 교육 탭의 아이 한 줄. citizen이 null이면 빙의해서 아이가 된 플레이어 자신이다. */
    private static void pupil(ServerPlayer player, Page page, DynastyData data, IColony colony, boolean nursery, Person person, ICitizenData citizen) {
        boolean self = citizen == null;
        Youth youth = person.youth;
        boolean orphan = !self && Adoptions.orphan(data, citizen);
        boolean mine = self || Schooling.raises(data, player, colony, person);
        // 배울 재능을 정했고, 스승이 있거나 혼자 배우는 아이는 준비가 됐다
        boolean ready = youth != null && youth.lesson != null && (self || youth.tutor != null);
        Component stage = orphan ? text("orphan") : youth == null ? text("baby") : text("youth_day", youth.time / Life.DAY + 1, Math.max(1, ModConfig.youthDays()));
        if (!page.row(person.id.toString(), person.name, stage, orphan ? RED : youth == null ? GRAY : ready ? GREEN : GOLD, mine && youth != null && !ready)) {
            return;
        }
        CompoundTag portrait = self ? Looks.of(data, player.serverLevel(), person) : Looks.of(data, player.serverLevel(), citizen);
        if (self && !person.adult) {
            // 자기 초상화도 아이의 단계를 따른다
            portrait = portrait.copy();
            portrait.putInt(Looks.STAGE, Looks.stage(person));
        }
        page.tag.put("look", portrait);
        page.tag.putBoolean("child", true);
        page.lines.add(Component.literal(person.name));
        if (self) {
            // 자란 정도와 어른이 되기까지 남은 날
            person.days(data.state.now);
            long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
            long left = youth == null ? Math.max(0, Life.DAY - (data.state.now - person.born)) + total : total - youth.time;
            page.line("grown", Math.round(PlayerService.grown(person, data.state.now) * 100), String.format(Locale.ROOT, "%.1f", left / (double) Life.DAY));
        }
        if (orphan) {
            page.line("orphan_long");
        }
        if (!self && nursery && Nursery.attends(data, citizen)) {
            page.line(orphan ? "nursery_orphan" : person.nursed ? "nursery_nursed" : "nursery_busy");
        }
        if (youth == null) {
            page.line(!self && person.house == null ? "child_long" : "baby_long");
        } else {
            Person tutor = data.state.person(youth.tutor);
            // 스승이 자기 자신이거나 없으면 혼자 배운다
            boolean alone = self && (tutor == null || tutor.id.equals(person.id));
            page.line("lesson", youth.lesson == null ? text("not_chosen") : Schooling.name(youth.lesson));
            if (alone) {
                page.line("self_taught");
            } else {
                page.line("tutor", tutor == null ? text("not_chosen") : tutor.name);
            }
            if (tutor != null && tutor.player && !tutor.id.equals(person.id)) {
                page.line("tutor_player");
            }
            if (youth.aim != null) {
                page.line(person.has(youth.aim) ? "aim_mend" : "aim_pass", Lifestyle.name(youth.aim), (int) Math.round(Schooling.chance(data, person) * 100));
            }
        }
        page.line("personality", Component.translatable("personality.colonydynasty." + person.personality().key()));
        Component nature = Texts.nature(Looks.traits(data, person));
        if (nature != null) {
            page.lines.add(nature);
        }
        for (Aptitude aptitude : Aptitude.values()) {
            int learned = (int) person.learned[aptitude.ordinal()];
            page.line(learned > 0 ? "learned" : "innate", Schooling.name(aptitude), person.effective(aptitude), learned);
        }
        if (!self) {
            Nursery.acts(data, player, colony, citizen).forEach(page::act);
        }
        if (mine) {
            Schooling.acts(data, player, colony, person).forEach(page::act);
        }
    }

    // ---- 세계 ----

    private static int color(Relation relation) {
        return relation.war != null ? RED : relation.allied ? GOLD : relation.opinion >= Relation.TRADE ? GREEN : relation.hostile() ? RED : GRAY;
    }

    /** 플레이어의 답이나 손길을 기다리는 곳인지. */
    private static boolean alert(ServerPlayer player, Land land) {
        Relation relation = land.relation(player.getUUID());
        return relation.war != null && relation.war.fallen || player.getUUID().equals(land.owner) && Diplomacy.due(player, land, Stories.day(player.server)) >= 10;
    }

    private static void world(ServerPlayer player, Page page) {
        WorldData data = WorldData.get(player.server);
        List<Land> lands = data.lands.values().stream().filter(land -> land.known)
                .sorted(Comparator.comparing((Land land) -> !alert(player, land)).thenComparing(land -> land.relation(player.getUUID()).war == null)
                        .thenComparingDouble(land -> Lands.distance(player, land))).limit(ROWS).toList();
        page.header.add(text("world", lands.size()));
        page.header.add(text(lands.isEmpty() ? "world_empty" : "world_power", Math.round(Wars.strength(player))));
        // 답을 기다리거나 싸우고 있는 왕은 맨 위에, 다른 왕은 맨 아래에 둔다
        List<UUID> kings = Rivals.kings(player);
        kings.stream().filter(k -> Rivals.busy(data, player.getUUID(), k)).forEach(k -> rival(player, page, k));
        for (Land land : lands) {
            Relation relation = land.relation(player.getUUID());
            Component scale = Component.translatable("scale.colonydynasty." + land.scale.key());
            Component sub = land.ruined ? text("ruined") : player.getUUID().equals(land.owner) ? text(land.tributary ? "tributary" : "yours", scale)
                    : relation.war != null ? text("at_war", String.format("%+d", relation.war.score)) : text("land_sub", scale, String.format("%+d", relation.opinion));
            if (page.row(land.id.toString(), land.name, sub, player.getUUID().equals(land.owner) ? GOLD : color(relation), alert(player, land))) {
                describe(player, page, land);
            }
            // 고른 마을만 바라는 것을 펼쳐 보인다
            if (page.selected.equals(land.id.toString()) || page.selected.startsWith(WISH + land.id)) {
                wishes(player, page, land, Residents.near(player, land) ? land : null, false);
            }
        }
        kings.stream().filter(k -> !Rivals.busy(data, player.getUUID(), k)).forEach(k -> rival(player, page, k));
        // 왕이 아니어도 혼인할 수 있다. 왕이 아닌 다른 플레이어도 보여 준다
        DynastyData dynasty = DynastyData.get(player.server);
        List.copyOf(dynasty.roles.keySet()).stream().filter(id -> !id.equals(player.getUUID()) && !kings.contains(id)).forEach(id -> suitor(player, page, dynasty, id));
    }

    /** 혼인할 수 있는 다른 플레이어와, 그 사람과 할 수 있는 일. */
    private static void suitor(ServerPlayer player, Page page, DynastyData dynasty, UUID other) {
        Person person = dynasty.played(other);
        if (person == null || !person.alive) {
            return;
        }
        Person me = dynasty.played(player.getUUID());
        String name = Realm.nameOfPlayer(player.server, other);
        if (!page.row(Rivals.ROW + other, name, text(Unions.waiting(player, other) ? "suitor_asked" : me != null && me.spouses.contains(person.id) ? "suitor_spouse" : "suitor"), Realm.online(player.server, other) != null ? GREEN : GRAY, Unions.waiting(player, other))) {
            return;
        }
        page.lines.add(Component.literal(name));
        Unions.acts(player, other).forEach(page::act);
    }

    /** 다른 플레이어의 나라와, 그 왕과 할 수 있는 일. */
    private static void rival(ServerPlayer player, Page page, UUID king) {
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        UUID me = player.getUUID();
        Rivalry rivalry = Rivals.between(data, me, king);
        String name = Realm.nameOfPlayer(player.server, king);
        boolean war = rivalry != null && rivalry.state == Rivalry.State.WAR;
        if (!page.row(Rivals.ROW + king, name, war ? text("at_war", String.format("%+d", rivalry.score(me))) : text("rival_king"),
                war ? RED : Realm.online(player.server, king) != null ? GREEN : GRAY, Rivals.waiting(rivalry, me) || Unions.waiting(player, king))) {
            return;
        }
        Person person = dynasty.played(king);
        if (person != null) {
            page.tag.put("look", Looks.of(dynasty, player.serverLevel(), person));
        }
        page.lines.add(Component.literal(name));
        page.line("rival", String.join(", ", java.util.stream.Stream.concat(Nations.colonies(player.server, king).stream().map(IColony::getName), Nations.lands(data, king).stream().map(l -> l.name)).limit(6).toList()));
        Nation nation = data.nations.get(king);
        if (nation != null) {
            page.lines.add(Nations.name(player.server, nation));
        }
        page.line("rival_power", Math.round(Wars.strength(player)), Math.round(Wars.strength(player.server, king)));
        if (rivalry != null) {
            page.lines.add(Rivals.news(player, rivalry).copy().withStyle(war ? ChatFormatting.DARK_RED : ChatFormatting.DARK_PURPLE));
        }
        Rivals.acts(player, king).forEach(page::act);
        Unions.acts(player, king).forEach(page::act);
    }

    /** 이웃의 모습과 할 수 있는 일. */
    private static void describe(ServerPlayer player, Page page, Land land) {
        WorldData data = WorldData.get(player.server);
        long today = Stories.day(player.server);
        UUID id = player.getUUID();
        Relation relation = land.relation(id);
        Component scale = Component.translatable("scale.colonydynasty." + land.scale.key());
        page.lines.add(text("land_title", land.name, scale));
        page.lines.add(where(player, land));
        if (land.ruined) {
            page.line("ruined_long");
            return;
        }
        if (!land.start && land.scale != Scale.EMPIRE) {
            Scale next = land.scale.next();
            page.line("land_next", Component.translatable("scale.colonydynasty." + next.key()), Math.round(land.people), Math.round(0.9 * land.scale.people), Math.min(60, Math.round(land.growth)));
        }
        // 자리가 모자라면 아래쪽 글이 잘리므로 오늘의 일을 먼저 보여 준다
        Residence home = Residents.home(player);
        if (home != null && home.land.equals(land.id)) {
            page.lines.addAll(Residents.lines(player, land, home));
        }
        Person ruler = DynastyData.get(player.server).state.person(land.slot(0));
        String name = Villages.nameOf(player.server, land, 0);
        page.tag.put("look", Villages.look(player.serverLevel(), ruler == null ? land.slot(0) : ruler.id, ruler == null ? land.female(0) : ruler.female, Folk.RULER));
        page.line("land_ruler", name, Math.round(land.people), Math.round(land.army));
        page.lines.add(Goods.line(player, land));
        page.line("land_money", Money.at(player.server, land).names());
        if (id.equals(land.owner)) {
            page.lines.add(text(land.tributary ? "land_tribute" : "land_yours", Money.gold(land.tax())).copy().withStyle(ChatFormatting.DARK_GREEN));
        } else if (land.owner != null) {
            page.line("land_owned", Realm.nameOfPlayer(player.server, land.owner));
        } else {
            page.line("land_opinion", String.format("%+d", relation.opinion), text(relation.allied ? "rel_ally" : relation.kin ? "rel_kin" : relation.hostile() ? "rel_hostile" : relation.opinion >= Relation.TRADE ? "rel_friend" : "rel_plain"));
        }
        if (land.liege != null && data.lands.containsKey(land.liege)) {
            page.line("land_liege", data.lands.get(land.liege).name);
        }
        if (id.equals(land.owner)) {
            page.line("land_loyalty", land.loyalty);
        }
        if (relation.homage) {
            page.line("land_homage", land.name);
        }
        if (relation.war != null) {
            War war = relation.war;
            page.lines.add(text(war.fallen ? "war_fallen" : "war", String.format("%+d", war.score), Math.round(Wars.strength(player)), Math.round(Wars.strength(data, land))).copy().withStyle(ChatFormatting.DARK_RED));
        }
        if (!relation.memories.isEmpty()) {
            page.lines.add(text("remembers", Component.translatable("memory.colonydynasty." + relation.memories.get(relation.memories.size() - 1).key())));
        }
        for (Tale tale : land.tales(today - 200, today, 2)) {
            page.line("tale", today - tale.day(), Component.translatable("tale.colonydynasty." + tale.kind().key(), land.name));
        }
        Residents.homeActs(player, land).forEach(page::act);
        Diplomacy.acts(player, land).forEach(page::act);
        if (id.equals(land.owner) && Signets.isHead(player.server, player, Signets.groupOf(land))) {
            page.act(Act.of("seal", null));
            page.act(Act.of("seal_again", null));
        }
    }

    /** 어느 쪽으로 얼마나 먼지. */
    static Component where(ServerPlayer player, Land land) {
        if (!player.level().dimension().location().toString().equals(land.dimension)) {
            return text("other_world");
        }
        return where(player, land.x, land.z);
    }

    /** 플레이어가 있는 곳에서 본 방향과 대략의 거리. */
    static Component where(ServerPlayer player, double x, double z) {
        double dx = x - player.getX();
        double dz = z - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < Lands.RADIUS) {
            return text("here");
        }
        int way = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
        return text("where", Component.translatable("way.colonydynasty." + way), Math.round(distance / 50) * 50);
    }

    // ---- 국가 ----

    /** 제도 탭. 병역, 세금, 계승법의 지금 것과 바꿀 수 있는 단추를 보인다. 다스리는 사람만 바꾼다. */
    private static void law(ServerPlayer player, Page page) {
        MinecraftServer server = player.server;
        UUID me = player.getUUID();
        if (!Nations.king(server, me)) {
            page.header.add(text("law_king"));
            return;
        }
        Policy policy = WorldData.get(server).policy(me);
        String service = Policies.NAME + policy.conscription().key();
        String tax = "levy.colonydynasty." + policy.tax().key();
        House house = Policies.house(player);
        page.header.add(text("law_how", Policy.WAIT));
        if (page.row("service", text("law_service"), Component.translatable(service), GOLD, false)) {
            page.lines.add(Component.translatable(service).withStyle(ChatFormatting.BOLD));
            page.lines.add(Component.translatable(service + ".tip"));
            int[] men = Battles.muster(server, me);
            page.line("law_muster", men[0], men[1], men[2], men[3]);
            for (Conscription next : Conscription.values()) {
                page.act(Act.of("conscript_" + next.key(), Policies.conscriptWhy(player, next)));
            }
        }
        if (page.row("tax", text("law_taxes"), Component.translatable(tax), GOLD, false)) {
            page.lines.add(Component.translatable(tax).withStyle(ChatFormatting.BOLD));
            page.lines.add(Component.translatable(tax + ".tip"));
            for (Levy next : Levy.values()) {
                page.act(Act.of("tax_" + next.key(), Policies.taxWhy(player, next)));
            }
        }
        if (house != null && page.row("inherit", text("law_heirs"), Component.translatable("law.colonydynasty." + house.law.key()), GOLD, false)) {
            page.lines.add(Component.translatable("law.colonydynasty." + house.law.key()).withStyle(ChatFormatting.BOLD));
            page.line("law_inherit", house.name);
            for (Law next : Law.values()) {
                page.act(Act.of("inherit_" + next.key(), Policies.lawWhy(player, house, next)));
            }
        }
    }

    private static void nation(ServerPlayer player, Page page) {
        WorldData data = WorldData.get(player.server);
        UUID me = player.getUUID();
        Nation own = data.nations.get(me);
        int holdings = Nations.holdings(player.server, me);
        page.header.add(own == null ? text("no_nation") : Nations.name(player.server, own));
        page.header.add(text("holdings", holdings));
        if (page.row("nation", own == null ? text("no_nation") : Component.literal(own.name), text("holdings", holdings), own == null ? GRAY : GOLD, own == null && holdings >= ModConfig.nationHoldings())) {
            page.tag.putString("input", own == null ? "" : own.name);
            if (own == null) {
                page.line("nation_how", ModConfig.nationHoldings(), holdings);
                page.act(Act.of("found_nation", Act.need(holdings >= ModConfig.nationHoldings(), "nation_small", ModConfig.nationHoldings())));
            } else {
                Nation.Title title = Nation.Title.of(holdings);
                page.lines.add(Nations.name(player.server, own));
                page.line("nation_since", Stories.day(player.server) - own.founded);
                page.line("nation_learning", Texts.percent(title.learning));
                if (title.next() != null) {
                    page.line("nation_next", title.next().holdings, Component.translatable("nation.colonydynasty." + title.next().key(), own.name));
                }
                page.act(Act.of("rename_nation", null));
            }
        }
        for (IColony colony : Nations.colonies(player.server, me)) {
            if (page.row(Citizens.key(colony), colony.getName(), text("holding_colony"), GREEN, false)) {
                page.lines.add(Component.literal(colony.getName()));
                page.line("holding_colony_long", colony.getCitizenManager().getCurrentCitizenCount());
            }
        }
        if (ModConfig.reforms() && Nations.king(player.server, me)) {
            Money.Currency now = Reforms.coin(player.server, me);
            for (Money.Currency money : Money.coins()) {
                boolean mine = money.equals(now);
                if (page.row(COIN + money.name(), money.label(), text(mine ? "coin_mine" : "coin_other"), mine ? GOLD : GRAY, false)) {
                    page.lines.add(money.label());
                    money.kinds().forEach(kind -> page.line("coin_worth", Money.name(kind), Money.gold(kind.value() / (double) Money.GOLD)));
                    page.line("reform_how", Reform.WAIT);
                    page.act(Act.grave(mine ? "reform_end" : "reform", Reforms.why(player), Money.gold(Reforms.cost(player))));
                }
            }
        }
        for (Land land : data.lands.values()) {
            if (me.equals(land.owner) && !land.ruined
                    && page.row(land.id.toString(), land.name, text(land.tributary ? "tributary" : "yours", Component.translatable("scale.colonydynasty." + land.scale.key())), GOLD, alert(player, land))) {
                describe(player, page, land);
            }
        }
        if (own != null) {
            for (String key : own.vassals) {
                IColony colony = Citizens.byKey(key);
                if (colony != null && page.row(key, colony.getName(), text("vassal"), GREEN, false)) {
                    page.lines.add(Component.literal(colony.getName()));
                    page.line("vassal_long", Realm.nameOfPlayer(player.server, Realm.king(colony)));
                    page.act(Act.grave("release_vassal", null));
                }
            }
        }
        for (Nation other : data.nations.values()) {
            if (!other.owner.equals(me) && page.row("nation:" + other.owner, other.name, Component.literal(Realm.nameOfPlayer(player.server, other.owner)), GRAY, false)) {
                boolean inside = Nations.colonies(player.server, me).stream().anyMatch(c -> other.vassals.contains(Citizens.key(c)));
                page.lines.add(Nations.name(player.server, other));
                page.line("nation_other", Realm.nameOfPlayer(player.server, other.owner), Nations.holdings(player.server, other.owner));
                if (inside) {
                    page.act(Act.grave("leave_nation", null));
                } else if (own == null && !Nations.colonies(player.server, me).isEmpty()) {
                    page.act(Act.grave("swear", null, other.name));
                }
            }
        }
    }

    private static Result nationAct(ServerPlayer player, String id, String act, String text) {
        WorldData data = WorldData.get(player.server);
        return switch (act) {
            case "found_nation", "rename_nation" -> Nations.found(player, text);
            case "reform", "reform_end" -> {
                Money.Currency money = Money.coins().stream().filter(c -> id.equals(COIN + c.name())).findFirst().orElse(null);
                yield money == null ? Result.fail("not_now") : Reforms.reform(player, act.equals("reform") ? money : null);
            }
            case "release_vassal" -> Nations.release(player.server, data.nations.get(player.getUUID()), id);
            case "swear" -> Nations.swear(player, UUID.fromString(id.substring(7)));
            case "leave_nation" -> {
                Nation nation = data.nations.get(UUID.fromString(id.substring(7)));
                Nations.colonies(player.server, player.getUUID()).forEach(c -> Nations.release(player.server, nation, Citizens.key(c)));
                yield Result.ok("done");
            }
            default -> {
                // 다스리는 이웃의 줄에서는 외교에서 하는 일을 그대로 할 수 있다
                Land land = data.lands.values().stream().filter(l -> l.id.toString().equals(id)).findFirst().orElse(null);
                yield land == null ? Result.fail("not_now") : Diplomacy.act(player, land, act);
            }
        };
    }

    // ---- 원정과 교역로 ----

    private static void voyage(ServerPlayer player, Page page) {
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        List<IColony> own = Nations.colonies(player.server, player.getUUID());
        if (own.isEmpty()) {
            page.header.add(text("voyage_king"));
            return;
        }
        IColony colony = own.get(0);
        long now = player.server.overworld().getGameTime();
        long today = Stories.day(player.server);
        page.header.add(text("voyage", colony.getName()));
        page.header.add(text("voyage_out", data.voyages.stream().filter(v -> v.player().equals(player.getUUID())).count(), ModConfig.voyages() <= 0 ? "∞" : ModConfig.voyages(), player.getAbilities().instabuild ? "∞" : Money.gold(Money.held(player) / (double) Money.GOLD)));
        for (Voyage voyage : data.voyages) {
            List<Person> people = voyage.people().stream().map(dynasty.state::person).filter(Objects::nonNull).toList();
            if (!people.isEmpty() && voyage.player().equals(player.getUUID())) {
                String left = String.format("%.1f", Math.max(0, voyage.end() - now) / (double) Life.DAY);
                List<String> names = people.stream().map(p -> p.name).toList();
                if (page.row("v" + voyage.id(), Trade.party(names), text("away", left), GOLD, false)) {
                    page.lines.add(Component.literal(String.join(", ", names)));
                    page.lines.add(text("away_" + voyage.kind().key(), left));
                    page.tag.put("look", Looks.of(dynasty, player.serverLevel(), people.get(0)));
                }
            }
        }
        for (Route route : data.routes) {
            if (!route.player.equals(player.getUUID())) {
                continue;
            }
            List<String> stops = route.stops.stream().map(data.lands::get).filter(l -> l != null).map(l -> l.name).toList();
            if (page.row(route.id.toString(), text(route.famous() ? "silk_road" : "route").getString(), Component.literal(String.join(" - ", stops)), GREEN, false)) {
                page.lines.add(text(route.famous() ? "silk_road" : "route"));
                page.lines.add(Component.literal(colony.getName() + " - " + String.join(" - ", stops)));
                page.line("route_due", Math.max(0, route.due - today), Money.gold(Trade.profit(player.server, route)), route.trips);
                page.line("route_tip", Route.FAMOUS);
                page.act(Act.grave("route_drop", null));
            }
        }
        // 꾸리는 팀: 시민 목록 앞에 있고, 여럿을 한꺼번에 보내는 줄이다
        if (page.row(Trade.TEAM, text("team"), text("team_count", Trade.team(player, colony).size()), GREEN, false)) {
            page.lines.addAll(Trade.teamLines(player, colony));
            Trade.teamActs(player, colony).forEach(page::act);
        }
        // 팀 기억: 보냈던 팀과 즐겨찾기. 다시 보내기는 원정대 화면에서 한다
        for (Party party : Rosters.parties(data, player)) {
            if (page.row(PARTY_ROW + party.id, party.name, text("party_count", party.people.size()), party.favorite ? GREEN : GRAY, false)) {
                page.lines.add(text("party_last", party.to.isEmpty() ? Component.literal("-") : Component.translatable("act.colonydynasty." + party.to), party.day < 0 ? "-" : party.day));
                page.act(Act.of("party_send", null));
                page.act(Act.of("party_fav", null));
                page.act(Act.of("party_del", null));
            }
        }
        List<ICitizenData> citizens = colony.getCitizenManager().getCitizens().stream()
                .filter(c -> !colony.getTravellingManager().isTravelling(c.getId())).sorted(Comparator.comparing(ICitizenData::isChild)
                        .thenComparingInt(c -> -fitness(Citizens.person(dynasty, c)))).limit(ROWS).toList();
        for (ICitizenData citizen : citizens) {
            Person person = Citizens.person(dynasty, citizen);
            if (page.row(person.id.toString(), person.name, citizen.isChild() ? text("child") : text("fitness", fitness(person)), Trade.inTeam(player, person) ? GREEN : GRAY, false)) {
                page.tag.put("look", Looks.of(dynasty, player.serverLevel(), citizen));
                page.tag.putBoolean("child", citizen.isChild());
                page.lines.addAll(Texts.profile(dynasty.state, person));
                Trade.acts(player, colony, citizen).forEach(page::act);
            }
        }
    }

    /** 멀리 나가기에 얼마나 알맞은지. */
    private static int fitness(Person person) {
        return (2 * person.effective(Aptitude.WIT) + person.effective(Aptitude.MIGHT)
                + person.effective(Aptitude.FINESSE)) / 4;
    }

    // ---- 나의 삶 ----

    private static void life(ServerPlayer player, Page page) {
        DynastyData data = DynastyData.get(player.server);
        Person me = SocialService.personOf(data, player);
        Residence home = Residents.home(player);
        Land land = home == null ? null : WorldData.get(player.server).lands.get(home.land);
        page.header.add(Component.literal(PlayerService.nameOf(player)));
        page.header.add(land == null ? text("life") : text("home", land.name, Component.translatable("place.colonydynasty." + home.place().key())));
        if (page.row("me", PlayerService.nameOf(player), text("me"), GREEN, false)) {
            page.tag.put("look", Looks.of(data, player.serverLevel(), me));
            page.lines.addAll(Texts.profile(data.state, me));
            if (land == null) {
                page.line("life_how");
            }
            page.act(Act.of("my_tree", null));
        }
        page.act(Households.hearthAct(player));
        Spot hearth = WorldData.get(player.server).hearths.get(player.getUUID());
        if (hearth != null) {
            page.lines.add(text("hearth_line", hearth.pos().getX(), hearth.pos().getY(), hearth.pos().getZ()));
        }
        if (page.row("ability", text("ability"), text("ability_sub", me.charisma(), (int) me.influence), GREEN, false)) {
            ability(player, page, data, me);
            page.act(Act.of("my_tree", null));
        }

        if (page.row("habits", text("habits"), text("habits_sub", Looks.traits(data, me).size()), GREEN, false)) {
            habits(page, data, me);
        }
        if (!Promises.mine(data, player).isEmpty() && page.row("promises", text("promises"), text("promises_sub", Promises.mine(data, player).size()), GOLD, false)) {
            promises(player, page, data);
        }
        if (land != null && page.row("home", land.name, Component.translatable("place.colonydynasty." + home.place().key()), GOLD, home.worked < Stories.day(player.server))) {
            page.tag.put("look", Villages.look(player.serverLevel(), land.slot(0), land.female(0), Folk.RULER));
            page.lines.add(text("land_title", land.name, Component.translatable("scale.colonydynasty." + land.scale.key())));
            page.lines.add(where(player, land));
            page.lines.addAll(Residents.lines(player, land, home));
            Residents.homeActs(player, land).forEach(page::act);
        }
    }

    /** 하소연에 "그럴게요!"라고 한 약속. 조건이 풀리면 사라진다. */
    private static void promises(ServerPlayer player, Page page, DynastyData data) {
        page.line("promises_how");
        boolean home = false;
        for (DynastyData.Promise promise : Promises.mine(data, player)) {
            IColony colony = Citizens.byKey(promise.colony());
            ICitizenData citizen = colony == null ? null : colony.getCitizenManager().getCivilian(promise.citizen());
            if (citizen == null) {
                continue;
            }
            BlockPos at = Promises.where(citizen);
            page.lines.add(text("promise_line", citizen.getName(), at.getX(), at.getY(), at.getZ(), Net.read(promise.inquiry())));
            home |= promise.validator().contains("homelessness");
        }
        if (home) {
            page.line("promises_home");
        }
    }

    /** 재능, 카리스마와 영향력, 마인콜로니 능력과 그것이 주는 도움. */
    private static void ability(ServerPlayer player, Page page, DynastyData data, Person me) {
        page.line("charisma_line", me.charisma(), Texts.percent(me.shield(true)));
        page.line("influence_line", (int) me.influence, Texts.percent(me.shield(false)));
        House house = data.state.house(me.house);
        page.line("renown_line", Component.translatable("renown.colonydynasty." + Guilds.renown(player).key()), house == null ? 0 : house.prestige);
        IColony colony = Citizens.home(player) != null ? Citizens.home(player) : Citizens.colonyFor(player);
        for (Aptitude aptitude : Aptitude.values()) {
            MutableComponent levels = Component.empty();
            for (Skill skill : Skills.of(aptitude)) {
                levels.append(levels.getSiblings().isEmpty() ? "" : ", ").append(Skills.name(skill)).append(" " + Skills.of(me).get(skill.name()).intValue());
            }
            page.line("skill_line", Schooling.name(aptitude), me.effective(aptitude), levels);
            int own = (int) Math.round(Skills.merit(me, aptitude) * 100);
            page.line("help_" + aptitude.key(), own, (int) Math.round(Skills.help(colony, aptitude) * 100));
        }
    }

    /** 지금의 특성과, 버릇마다 든 정도와 얻는 법. */
    private static void habits(Page page, DynastyData data, Person me) {
        Component nature = Texts.nature(Looks.traits(data, me));
        page.lines.add(nature == null ? text("no_traits") : nature);
        for (Trait trait : Trait.HABITS) {
            page.line("habit_line", Lifestyle.name(trait), (int) Math.round(me.habit(trait) * 100), Component.translatable("habit.colonydynasty." + trait.key()));
        }
    }

    // ---- 연대기 ----

    private static void story(ServerPlayer player, Page page) {
        List<Story> stories = WorldData.get(player.server).stories;
        page.header.add(text("story"));
        page.header.add(text(stories.isEmpty() ? "story_empty" : "story_count", stories.size()));
        page.tag.putBoolean("feed", true);
        // 아이콘은 줄과 같은 차례로 보내고, 없는 줄은 빈 글로 둔다
        ListTag icons = new ListTag();
        for (int i = stories.size() - 1; i >= Math.max(0, stories.size() - 200); i--) {
            Item icon = Stories.icon(stories.get(i));
            page.lines.add(text("story_line", stories.get(i).day(), Stories.text(stories.get(i))));
            icons.add(StringTag.valueOf(icon == null ? "" : BuiltInRegistries.ITEM.getKey(icon).toString()));
        }
        page.tag.put("icons", icons);
    }
}
