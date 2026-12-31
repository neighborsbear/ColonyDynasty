package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Trait;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import java.util.HashMap;
import java.util.Map;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Court;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Gift;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

/** 화면에 보여 줄 내용을 만들어 보내고, 화면에서 온 요청을 처리한다. */
public final class Views {
    /** 가계도 한 장에 보내는 최대 인원. 더 이어지면 가까운 사람부터 보낸다. */
    private static final int KIN = 1000;
    /** 한 번에 보내는 얼굴의 수. */
    private static final int FACES = 40;
    private static final double LOOK_RANGE = 256;

    private Views() {
    }

    // ---- 요청 ----

    public static void receive(ServerPlayer player, CompoundTag tag) {
        if (player == null || tag == null) {
            return;
        }
        switch (tag.getString("type")) {
            case "look" -> sendLook(player, tag.getInt("entity"), tag.getInt("revision"));
            case "roster_pick" -> Rosters.receive(player, tag);
            case "roster_open" -> Rosters.open(player, tag.getString("purpose"), 0, 0, tag.getString("kind"), tag.hasUUID("land") ? tag.getUUID("land") : null);
            case "roster_party" -> Rosters.partyAct(player, tag.getLong("party"), tag.getString("act"));
            case "citizen_seal" -> {
                ICitizenData citizen = citizen(player, tag);
                if (citizen != null) {
                    CompoundTag out = message("citizen_seals");
                    out.putInt("colony", tag.getInt("colony"));
                    out.putInt("citizen", citizen.getId());
                    out.put("seals", Signets.seals(player.server, Citizens.person(DynastyData.get(player.server), citizen)));
                    Net.toPlayer(player, out);
                }
            }
            case "citizen" -> {
                ICitizenData citizen = citizen(player, tag);
                if (citizen != null) {
                    sendCitizen(player, citizen, null);
                }
            }
            case "deed" -> {
                ICitizenData citizen = citizen(player, tag);
                Deed deed = Deed.byKey(tag.getString("deed"));
                if (citizen != null && deed == Deed.TREE) {
                    openTree(player, Citizens.person(DynastyData.get(player.server), citizen));
                } else if (citizen != null && deed == Deed.RAISE) {
                    Board.send(player, Board.Tab.YOUTH, Citizens.person(DynastyData.get(player.server), citizen).id.toString(), null, null);
                } else if (citizen != null && deed == Deed.BECOME) {
                    // 성공하면 그 시민이 없어지므로 대화 화면을 다시 보내지 않는다
                    Component refused = SocialService.act(player, citizen, deed);
                    if (!refused.getString().isEmpty()) {
                        player.sendSystemMessage(refused);
                    }
                } else if (citizen != null && deed != null) {
                    sendCitizen(player, citizen, SocialService.act(player, citizen, deed));
                }
            }
            case "tree" -> {
                Person person = tag.hasUUID("person") ? DynastyData.get(player.server).state.person(tag.getUUID("person")) : null;
                if (person != null) {
                    openTree(player, person);
                }
            }
            case "faces" -> sendFaces(player, tag.getList("people", Tag.TAG_INT_ARRAY));
            case "found" -> {
                Result result = PlayerService.found(player, tag.getString("name"), tag.getBoolean("female"), tag.getBoolean("mortal"));
                player.sendSystemMessage(result.message());
                // 창건에 헌장을 썼다면 하나를 쓴다
                ItemStack held = player.getMainHandItem();
                if (result.success() && held.is(ModItems.CHARTER.get()) && !player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            case "court" -> {
                if (tag.hasUUID("id")) {
                    CourtService.choose(player, tag.getUUID("id"), tag.getInt("choice"));
                }
            }
            case "board" -> Board.receive(player, tag);
            case "peace_offer" -> Negotiations.offer(player, tag);
            case "shop" -> Market.receive(player, tag);
            case "exchange" -> Exchange.receive(player, tag);
            case "mortal" -> player.sendSystemMessage(PlayerService.setMortal(player, tag.getBoolean("mortal")).message());
            case "settings" -> Settings.send(player);
            case "settings_save" -> Settings.save(player, tag);
            case "command_open" -> Commands.open(player);
            case "command_close" -> Commands.close(player);
            case "command_order" -> Commands.order(player, tag);
            case "engine_place", "engine_cancel", "engine_aim", "engine_move" -> Commands.engine(player, tag);
            case "seal_save" -> Signets.save(player, tag);
            default -> {
            }
        }
    }

    private static ICitizenData citizen(ServerPlayer player, CompoundTag tag) {
        IColony colony = IColonyManager.getInstance().getColonyByWorld(tag.getInt("colony"), player.level());
        return colony == null ? null : colony.getCitizenManager().getCivilian(tag.getInt("citizen"));
    }

    private static CompoundTag message(String type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", type);
        return tag;
    }

    // ---- 외형 ----

    /** 클라이언트가 가진 외형(revision)과 다르면 새 외형을 보낸다. */
    private static void sendLook(ServerPlayer player, int id, int revision) {
        Entity entity = player.level().getEntity(id);
        if (entity != null && entity.distanceToSqr(player) <= LOOK_RANGE * LOOK_RANGE) {
            sendLook(player, entity, revision);
        }
    }

    /** 시민이나 이웃 사람이 플레이어에게 보이기 시작할 때 외형을 보낸다. */
    public static void showLook(ServerPlayer player, Entity entity) {
        sendLook(player, entity, 0);
    }

    private static void sendLook(ServerPlayer player, Entity entity, int revision) {
        CompoundTag look = entity instanceof Townsman townsman && (townsman.land != null || townsman.guise != null) ? Villages.look(player.serverLevel(), townsman)
                : entity instanceof AbstractEntityCitizen citizen && citizen.getCitizenData() != null ? Looks.of(DynastyData.get(player.server), player.serverLevel(), citizen.getCitizenData()) : null;
        if (look == null) {
            return;
        }
        if (look.hashCode() != revision) {
            CompoundTag tag = message("look");
            tag.putInt("entity", entity.getId());
            tag.putInt("revision", look.hashCode());
            tag.put("look", look);
            Net.toPlayer(player, tag);
        }
    }

    // ---- 시민과의 대화 화면 ----

    public static void sendCitizen(ServerPlayer player, ICitizenData citizen, Component said) {
        DynastyData data = DynastyData.get(player.server);
        Person person = Citizens.person(data, citizen);
        Bond bond = SocialService.bond(data, SocialService.personOf(data, player), person);
        CompoundTag tag = message("citizen");
        tag.putInt("colony", citizen.getColony().getID());
        tag.putInt("citizen", citizen.getId());
        tag.putString("name", person.name);
        tag.put("seals", Signets.seals(player.server, person));
        tag.putBoolean("child", citizen.isChild());
        tag.putInt("opinion", bond.opinion);
        tag.put("log", write(Texts.opinionLog(bond)));
        tag.put("look", Looks.of(data, player.serverLevel(), citizen));

        if (said != null) {
            tag.putString("said", Net.write(said));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("text.colonydynasty.personality",
                Component.translatable("personality.colonydynasty." + person.personality().key())));
        Component nature = Texts.nature(Looks.traits(data, person));
        if (nature != null) {
            lines.add(nature);
        }
        Component wish = Portraits.wish(player, bond, person);
        if (wish != null) {
            lines.add(0, wish);
        }
        Component mourning = Graves.line(citizen);
        if (mourning != null) {
            lines.add(mourning);
        }
        double mood = SocialService.mood(citizen);
        lines.add(Component.translatable("text.colonydynasty.mood", Component.translatable("mood.colonydynasty." + (mood >= 7 ? "good" : mood >= 4 ? "fine" : "bad"))));
        // 정직한 사람은 속마음을 숨기지 못한다
        if (bond.opinion >= Bond.CONFIDE || person.has(Trait.HONEST)) {
            lines.add(Component.translatable("text.colonydynasty.gifts",
                    Component.translatable("gift.colonydynasty." + Gift.favorite(person.id).key()).withStyle(ChatFormatting.DARK_GREEN),
                    Component.translatable("gift.colonydynasty." + Gift.disliked(person.id).key()).withStyle(ChatFormatting.DARK_RED)));
        }
        lines.addAll(Whims.circle(data, citizen.getColony(), person));
        ICitizenData partner = citizen.getPartner();
        String partnerName = partner == null ? null : partner.getName();
        List<Component> profile = Texts.profile(data.state, person, partnerName);
        int marriage = Texts.marriage(data.state, person, partnerName).size();
        // 성별과 나이, 혼인 상태는 맨 위에 둔다
        lines.add(0, profile.get(1));
        lines.addAll(1, profile.subList(2, 2 + marriage));
        lines.addAll(profile.subList(2 + marriage, profile.size()));
        tag.put("lines", write(lines));

        ListTag deeds = new ListTag();
        for (Deed deed : Deed.values()) {
            Component obstacle = SocialService.obstacle(data, player, citizen, deed);
            if (obstacle != null && obstacle.getString().isEmpty()) {
                continue;
            }
            CompoundTag entry = new CompoundTag();
            entry.putString("deed", deed.key());
            if (obstacle != null) {
                entry.putString("why", Net.write(obstacle));
            }
            deeds.add(entry);
        }
        tag.put("deeds", deeds);
        Net.toPlayer(player, tag);
    }

    static ListTag write(List<Component> lines) {
        ListTag list = new ListTag();
        lines.forEach(line -> list.add(StringTag.valueOf(Net.write(line))));
        return list;
    }

    // ---- 궁정 사건 화면 ----

    /** 답을 고르기 전이면 choice는 -1이고, 고른 뒤에는 그 번호와 결과를 보낸다. */
    static void sendCourt(ServerPlayer player, IColony colony, House house, int choice, boolean good) {
        Net.toPlayer(player, courtView(player, colony, house, choice, good));
    }

    /** 사건 화면의 글을 만든다. 보내는 것은 호출한 쪽이 한다. shield와 shrink는 위신이 깎일 때 카리스마와 가족 몫이 막아 주는 몫이다. */
    static CompoundTag courtView(ServerPlayer player, IColony colony, House house, int choice, boolean good) {
        DynastyData data = DynastyData.get(player.server);
        Court court = house.court;
        CompoundTag tag = message("court");
        tag.putUUID("id", court.id());
        tag.putString("event", court.event().key());
        tag.putInt("story", court.story());
        tag.putString("house", house.name);
        tag.putString("left", String.format(Locale.ROOT, "%.1f", house.courtTicks / (double) Life.DAY));
        tag.putInt("gold", CourtService.gold(player));
        tag.put("seals", Signets.viewList(player.server, Signets.COLONY + house.colony));
        if (choice >= 0) {
            tag.putInt("choice", choice);
            tag.putBoolean("good", good);
        }
        ListTag people = new ListTag();
        for (Person person : CourtService.people(data, court)) {
            ICitizenData citizen = Citizens.find(colony, person.id);
            CompoundTag entry = new CompoundTag();
            entry.putString("name", person.name);
            entry.putBoolean("child", citizen == null ? !person.adult : citizen.isChild());
            entry.putInt("opinion", SocialService.bond(data, SocialService.personOf(data, player), person).opinion);
            entry.put("look", citizen == null ? Looks.of(data, player.serverLevel(), person) : Looks.of(data, player.serverLevel(), citizen));
            people.add(entry);
        }
        tag.put("people", people);
        double[] shrink = CourtService.courtShrink(data, house);
        tag.putDouble("shield", shrink[0]);
        tag.putDouble("shrink", shrink[1]);
        return tag;
    }

    // ---- 가계도 화면 ----

    /** 자기 가계도. 역할이 없으면 정착지의 통치자나 시조를 보여 준다. */
    public static void openOwnTree(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        Person person = data.played(player.getUUID());
        IColony colony = Citizens.colonyFor(player);
        House house = colony == null ? null : data.state.houseOf(Citizens.key(colony));
        if ((person == null || person.house == null) && house != null) {
            person = data.state.person(house.ruler != null ? house.ruler : house.founder);
        }
        if (person == null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty." + (colony == null ? "no_colony" : "no_dynasty")).withStyle(ChatFormatting.RED));
        } else {
            openTree(player, person);
        }
    }

    public static void openTree(ServerPlayer player, Person center) {
        DynastyData data = DynastyData.get(player.server);
        DynastyState state = data.state;
        CompoundTag tag = message("tree");
        tag.putUUID("center", center.id);
        tag.put("seals", Signets.seals(player.server, center));
        House house = state.house(center.house);
        if (house != null) {
            IColony colony = Citizens.byKey(house.colony);
            List<Component> lines = colony == null ? List.of() : Texts.overview(colony, state, house);
            tag.put("header", write(lines.subList(0, Math.min(5, lines.size()))));
        }
        List<Person> family = new ArrayList<>(state.kinfolk(center, KIN));
        // 헤어진 배우자는 가족 목록에 더하되, 더한 사람의 가족은 더 따라가지 않는다
        for (Person person : List.copyOf(family)) {
            for (UUID ex : exes(state, person)) {
                Person other = state.person(ex);
                if (family.size() < KIN && other != null && !family.contains(other)) {
                    family.add(other);
                }
            }
        }
        // 보는 사람이 맡은 사람이면 그 사람의 애인도 보여 준다. 둘 다 어른이고 직계가 아닐 때만
        List<UUID> lovers = new ArrayList<>();
        Person played = DynastyData.get(player.server).played(player.getUUID());
        if (played != null && played.id.equals(center.id) && center.adult) {
            for (UUID id : center.dating) {
                Person lover = state.person(id);
                if (lover != null && lover.adult && !state.spouses(center).contains(lover) && !state.direct(center, lover) && family.size() < KIN) {
                    lovers.add(id);
                    if (!family.contains(lover)) {
                        family.add(lover);
                    }
                }
            }
        }
        family = family.stream().sorted(Comparator.comparingLong(p -> p.order)).toList();
        Map<UUID, Integer> index = new HashMap<>();
        family.forEach(person -> index.put(person.id, index.size()));
        ListTag people = new ListTag();
        for (Person person : family) {
            House own = state.house(person.house);
            CompoundTag node = new CompoundTag();
            node.putUUID("id", person.id);
            node.putString("name", person.name);
            node.putBoolean("female", person.female);
            node.putBoolean("alive", person.alive);
            node.putBoolean("player", person.player);
            node.putBoolean("ruler", own != null && person.id.equals(own.ruler));
            node.putInt("generation", person.houseGeneration);
            node.putIntArray("parents", known(index, person.parents()));
            node.putIntArray("guardians", known(index, person.guardians().filter(id -> person.parents().noneMatch(id::equals))));
            node.putIntArray("partners", known(index, state.spouses(person).stream().map(p -> p.id)));
            node.putIntArray("exes", known(index, exes(state, person).stream()));
            node.putIntArray("lovers", known(index, person == center ? lovers.stream() : Stream.empty()));
            people.add(node);
        }
        tag.put("people", people);
        tag.putInt("more", family.size() < KIN ? 0 : KIN);
        Net.toPlayer(player, tag);
    }

    /** 지금 배우자가 아니면서 기록이 남은 전 배우자. 사별한 사람은 빼고 헤어진 사람만 본다. */
    private static List<UUID> exes(DynastyState state, Person person) {
        return person.past.stream().filter(p -> !p.widowed() && state.person(p.id()) != null && !state.spouses(person).contains(state.person(p.id()))).map(Person.Past::id).toList();
    }

    private static int[] known(Map<UUID, Integer> index, Stream<UUID> people) {
        return people.filter(index::containsKey).mapToInt(index::get).toArray();
    }

    /** 가계도에서 지금 보이는 사람들의 얼굴과 설명. */
    private static void sendFaces(ServerPlayer player, ListTag asked) {
        DynastyData data = DynastyData.get(player.server);
        ListTag faces = new ListTag();
        for (int i = 0; i < Math.min(FACES, asked.size()); i++) {
            Person person = data.state.person(NbtUtils.loadUUID(asked.get(i)));
            if (person != null) {
                CompoundTag face = new CompoundTag();
                face.putUUID("id", person.id);
                face.putBoolean("child", !person.adult);
                face.put("look", Looks.of(data, player.serverLevel(), person));
                face.put("lines", write(Texts.profile(data.state, person)));
                faces.add(face);
            }
        }
        CompoundTag tag = message("faces");
        tag.put("faces", faces);
        Net.toPlayer(player, tag);
    }

    // ---- 왕조 창건 화면 ----

    /** 새 정착지의 주인에게 왕조를 열지 묻는다. */
    public static void askToFound(IColony colony) {
        if (DynastyService.level(colony) == null) {
            return;
        }
        ServerPlayer owner = DynastyService.level(colony).getServer().getPlayerList().getPlayer(colony.getPermissions().getOwner());
        if (owner != null) {
            Person person = DynastyData.get(owner.server).played(owner.getUUID());
            if (person == null || person.house == null) {
                openFounding(owner);
            }
        }
    }

    public static void openFounding(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        Person person = data.played(player.getUUID());
        Role role = data.roles.get(player.getUUID());
        IColony colony = Citizens.colonyFor(player);
        boolean noble = colony != null && !Realm.isKing(player, colony);
        if (noble && (person == null || person.colony == null)) {
            // 아직 이 정착지의 사람이 아니면 먼저 시민이 되어야 한다
            Board.send(player, Board.Tab.REALM, "", Component.translatable("message.colonydynasty.join_first"), null);
            return;
        }
        CompoundTag tag = message("founding");
        tag.putBoolean("noble", noble);
        tag.putBoolean("female", person == null ? McaBridge.isFemale(player) : person.female);
        tag.putBoolean("mortal", role != null && person != null && person.house != null ? role.mortal : ModConfig.defaultMortal());
        Net.toPlayer(player, tag);
    }

    /** 설정 화면이 지금의 방식을 보여 줄 수 있게 접속할 때와 바뀔 때 알려 준다. */
    /** named의 지금 이름을 viewer에게 알린다. 자기 이름 그대로면 빈 글을 보낸다. */
    static void sendName(ServerPlayer viewer, ServerPlayer named) {
        String name = PlayerService.displayName(named);
        CompoundTag tag = message("name");
        tag.putUUID("player", named.getUUID());
        tag.putString("name", name == null ? "" : name);
        Net.toPlayer(viewer, tag);
    }

    public static void sendRole(ServerPlayer player) {
        Role role = DynastyData.get(player.server).roles.get(player.getUUID());
        CompoundTag tag = message("role");
        tag.putBoolean("known", role != null);
        tag.putBoolean("mortal", role != null && role.mortal);
        Net.toPlayer(player, tag);
    }
}
