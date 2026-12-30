package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Courtship;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Gift;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Lines;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.core.Petition;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.DynastyData.Pregnancy;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TieredItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 플레이어와 시민의 관계: 대화, 선물, 구애, 결혼, 아이. */
public final class SocialService {
    /** 이보다 멀면 이야기할 수 없다. */
    private static final double REACH = 16;
    private static final int LINES = 3;
    private static final Map<Item, Integer> TREASURES = Map.of(
            Items.DIAMOND, 14, Items.EMERALD, 10, Items.GOLD_INGOT, 8, Items.AMETHYST_SHARD, 6, Items.POPPY, 4,
            Items.CAKE, 9, Items.COOKIE, 4, Items.GOLDEN_APPLE, 15, Items.BOOK, 5, Items.NETHERITE_INGOT, 25);

    private static final Map<Item, Gift> KINDS = new HashMap<>();

    static {
        List.of(Items.CAKE, Items.COOKIE, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE, Items.SWEET_BERRIES, Items.GOLDEN_APPLE).forEach(i -> KINDS.put(i, Gift.SWEETS));
        List.of(Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.AMETHYST_SHARD, Items.LAPIS_LAZULI, Items.QUARTZ).forEach(i -> KINDS.put(i, Gift.JEWELS));
        List.of(Items.BOOK, Items.WRITABLE_BOOK, Items.WRITTEN_BOOK, Items.ENCHANTED_BOOK, Items.MAP, Items.FILLED_MAP).forEach(i -> KINDS.put(i, Gift.BOOKS));
    }

    private SocialService() {
    }

    /** 역할이 없는 플레이어도 이야기는 할 수 있다. 처음 말을 걸 때 사람 기록을 만든다. */
    public static Person personOf(DynastyData data, ServerPlayer player) {
        Person known = data.played(player.getUUID());
        if (known != null) {
            return known;
        }
        UUID id = UUID.randomUUID();
        Role role = new Role();
        role.person = id;
        data.roles.put(player.getUUID(), role);
        Person person = data.state.addWild(id, McaBridge.playerName(player), McaBridge.isFemale(player), true, Heredity.wild(new Random(), ModConfig.playerMean()));
        Looks.adopt(data, player, person);
        data.setDirty();
        return person;
    }

    public static Bond bond(DynastyData data, Person player, Person citizen) {
        return data.bonds.computeIfAbsent(player.id, k -> new HashMap<>()).computeIfAbsent(citizen.id, k -> {
            return new Bond(Math.min(Bond.LIMIT, first(data.state, player, citizen) + (player.has(Trait.BEAUTY) ? 15 : 0)));
        });
    }

    /** 처음 만난 시민이 품는 호감도. */
    private static int first(DynastyState state, Person player, Person citizen) {
        boolean family = citizen.id.equals(player.partner) || player.family().anyMatch(citizen.id::equals)
                || citizen.family().anyMatch(player.id::equals);
        House house = state.house(player.house);
        return family ? 40 : player.house != null && player.house.equals(citizen.house) ? 15
                : house == null ? 0 : house.rank().ordinal() * 3;
    }

    /** 지금의 호감도. 만난 적이 없어도 기록을 만들지 않는다. */
    static int opinion(DynastyData data, Person player, Person citizen) {
        Bond bond = data.bonds.getOrDefault(player.id, Map.of()).get(citizen.id);
        return bond != null ? bond.opinion : Math.min(Bond.LIMIT, first(data.state, player, citizen) + (player.has(Trait.BEAUTY) ? 15 : 0));
    }

    /** 왕가 사람과 결혼하려는 시민 플레이어는 먼저 왕의 허락을 받는다. */
    private static boolean needsBlessing(DynastyData data, ServerPlayer player, IColony colony, Person citizen) {
        House throne = data.state.houseOf(Citizens.key(colony));
        return throne != null && throne.id.equals(citizen.house) && !Realm.isKing(player, colony)
                && !bond(data, personOf(data, player), citizen).blessed;
    }

    private static boolean married(Person player, Person citizen) {
        return citizen.id.equals(player.partner) || player.spouses.contains(citizen.id);
    }

    /** 애인이고 함께 낳은 아이가 있으면, 상대에게 다른 배우자가 있어도 청혼할 수 있다. */
    static boolean wedsLover(DynastyData data, Person me, Person other) {
        return Courtship.dating(me, other) && data.state.childrenOf(me.id).stream().anyMatch(c -> c.parents().anyMatch(other.id::equals));
    }

    /** 아이가 어른이 되었다. 약혼은 둘 다 어른이 되었을 때 혼인으로 바뀐다. 한쪽이 아직 아이면 약혼은 그대로다. */
    public static void grownUp(DynastyData data, Person child) {
        child.adult = true;
        Person other = data.state.person(child.betrothed);
        if (other != null && other.alive && other.adult && child.id.equals(other.betrothed)) {
            wed(data, child, other);
        }
        data.setDirty();
    }

    /** 플레이어는 여럿과 혼인할 수 있다. 첫 배우자가 partner가 되고, 모두 spouses에 쌓인다. */
    static void wed(DynastyData data, Person me, Person other) {
        if (me.partner == null) {
            data.state.marry(me, other);
        } else {
            for (Person one : List.of(me, other)) {
                Person old = data.state.person(one.betrothed);
                if (old != null && one.id.equals(old.betrothed)) {
                    old.betrothed = null;
                }
                one.betrothed = null;
            }
            other.partner = me.id;
        }
        me.spouses.add(other.id);
        data.state.noteAgain(me, other);
        data.state.noteAgain(other, me);
    }

    /** 지금 이 일을 할 수 없는 이유. 할 수 있으면 null, 아예 보여 주지 않을 일이면 빈 글. */
    public static Component obstacle(DynastyData data, ServerPlayer player, ICitizenData citizen, Deed deed) {
        Person me = personOf(data, player);
        Person other = Citizens.person(data, citizen);
        Bond bond = bond(data, me, other);
        bond.today(player.server.overworld().getGameTime() / Life.DAY);
        Component hidden = Component.empty();
        boolean child = citizen.isChild();
        // 혼인, 입맞춤, 아이는 어른끼리의 일이다. 어느 한쪽이라도 아이면 보이지 않는다. 사귀기와 약혼은 나이와 상관없다
        boolean minor = child || !other.adult || !me.adult;
        boolean creative = player.getAbilities().instabuild;
        double kinship = data.state.closeness(me, other);
        boolean direct = data.state.direct(me, other);
        boolean tired = bond.tired(other.personality());
        boolean engaged = other.id.equals(me.betrothed);
        int aversion = Kin.aversion(kinship, ModConfig.kinAversion());
        int wanted = (engaged ? Bond.ENGAGE : Bond.PROPOSE) + aversion;
        House house = data.state.houseOf(Citizens.key(citizen.getColony()));
        House led = Realm.led(data, player, citizen.getColony());
        return switch (deed) {
            case CHAT, JOKE, STORY, PRAISE -> tired ? why("tired") : null;
            case GIFT -> bond.gifted ? why("gifted") : player.getMainHandItem().isEmpty() ? why("empty_hand") : null;
            case HUG -> tired ? why("tired") : bond.opinion < hug(me, other) ? why("opinion", hug(me, other)) : null;
            // 혼인하거나 사귀는 사이, 호감도가 높은 약혼한 사이는 제한 없이 입맞출 수 있다. 약혼은 아이와 하므로 나이는 보지 않는다
            case KISS -> (direct && !married(me, other) && !Courtship.dating(me, other) && !engaged) || !(married(me, other) || Courtship.dating(me, other) || engaged) ? hidden
                    : married(me, other) || Courtship.dating(me, other) ? null
                    : bond.opinion < Bond.FLIRT ? why("opinion", Bond.FLIRT) : null;
            case FOLLOW, STAY -> (deed == Deed.FOLLOW ? Followers.follows(other.id) : Followers.stays(other.id)) ? hidden
                    : citizen.getColony().getRaiderManager().isRaided() ? why("raid")
                    : bond.opinion < Bond.FOLLOW && !Citizens.canManage(player, citizen.getColony()) ? why("opinion", Bond.FOLLOW) : null;
            case RELEASE -> Followers.follows(other.id) || Followers.stays(other.id) ? null : hidden;
            // 애정표현은 누구에게나 할 수 있다. 사귀자고 하는 것은 구애다
            case FLIRT -> direct ? hidden : tired ? why("tired") : bond.opinion < Bond.FLIRT ? why("opinion", Bond.FLIRT) : null;
            // 애인 관계면 구애는 나오지 않는다. 직계는 이유와 함께 보여 준다. 약혼이나 혼인한 사이는 이유를 적는다
            // 애인이나 배우자가 있으면 구애는 나오지 않는다. 약혼한 사이는 이유를 적는다
            case DATE -> Courtship.dating(me, other) || married(me, other) ? hidden
                    : engaged ? why("already_engaged")
                    : tired ? why("tired") : bond.opinion < Bond.FLIRT ? why("opinion", Bond.FLIRT) : null;
            // 창조 모드는 왕의 허락 없이, 호감도만 있으면 청혼한다
            // 애인과 자식이 있으면 상대에게 다른 배우자가 있어도 청혼한다. 그 배우자와는 이혼한다
            case PROPOSE -> minor || married(me, other) ? hidden
                    : DynastyService.taken(data, citizen, other) && !wedsLover(data, me, other) ? why(Courtship.dating(me, other) ? "dating_spouse" : "they_married")
                    : bond.opinion < wanted ? why(aversion > 0 ? "opinion_kin" : "opinion", wanted)
                    : contract(player).isEmpty() ? why("contract")
                    : !creative && needsBlessing(data, player, citizen.getColony(), other) && house.petition(player.getUUID()) != null ? why("petition") : null;
            // 약혼은 둘 중 한쪽이라도 아이일 때만 한다. 창조 모드는 반지 없이 호감도만 있으면 된다
            case ENGAGE -> direct || !Courtship.minors(me, other) || engaged || married(me, other) || me.partner != null || DynastyService.taken(data, citizen, other) ? hidden
                    : me.betrothed != null ? why("you_engaged") : other.betrothed != null ? why("they_engaged")
                    : bond.opinion < Bond.ENGAGE + aversion ? why(aversion > 0 ? "opinion_kin" : "opinion", Bond.ENGAGE + aversion)
                    : !creative && ring(player, ENGAGEMENT).isEmpty() ? why("ring") : null;
            case CARRY -> !Cradles.infant(citizen, other) || citizen.getEntity().map(Cradles::cradled).orElse(true) ? hidden
                    : player.isVehicle() ? why("arms_full") : bond.opinion < 0 ? why("opinion", 0) : null;
            case HOLD -> !Cradles.small(me) || !data.state.raised(me, other) || player.isPassenger() ? hidden
                    : citizen.getEntity().map(Entity::isVehicle).orElse(true) ? why("arms_full_other") : null;
            case ADOPT -> Adoptions.obstacle(data, me, citizen, other, bond);
            case BREAK_OFF -> engaged || Courtship.dating(me, other) ? null : hidden;
            // 배우자가 있어도 애인과는 몰래 아이를 가질 수 있다
            case CHILD -> minor || !(married(me, other) || Courtship.dating(me, other)) || me.female == other.female ? hidden : childBlock(data, player, me, other);
            case DIVORCE -> married(me, other) ? null : hidden;
            case HEIR -> led == null || !led.id.equals(other.house) || other.id.equals(led.ruler)
                    ? hidden : other.id.equals(led.chosenHeir) ? why("is_heir") : null;
            case BECOME -> !data.state.raised(other, me) ? hidden : reigns(data, player, other) ? why("reigning") : null;
            case PHOTO -> !Portraits.active() || bond.photoLeave == Stories.day(player.server) ? hidden : null;
            case RAISE -> !child || !Schooling.raises(data, player, citizen.getColony(), other) ? hidden : other.youth == null ? why("baby") : null;
            case TREE -> null;
        };
    }

    /** 남이 이끄는 가문을 다스리는 사람인지. 그 삶을 이어받으면 왕위를 빼앗게 된다. */
    private static boolean reigns(DynastyData data, ServerPlayer player, Person person) {
        House house = data.state.house(person.house);
        return house != null && person.id.equals(house.ruler) && !Realm.leads(data, player.getUUID(), house);
    }

    /** 포옹을 받아 줄 호감도. 부모와 자식 사이는 웬만하면 받아 준다. */
    private static int hug(Person me, Person other) {
        return me.parentOrChild(other) ? Bond.KIN_HUG : Bond.HUG;
    }

    /** 말을 걸거나 안는다. 부모와 자식 사이면 더 잘 받아 준다. */
    private static int talk(Bond bond, Deed deed, Person me, Person other, ICitizenData citizen) {
        return me.parentOrChild(other) ? bond.talkKin(deed, other.personality(), mood(citizen), citizen.getRandom())
                : bond.talk(deed, other.personality(), mood(citizen), citizen.getRandom());
    }

    private static Component why(String key, Object... args) {
        return Component.translatable("why.colonydynasty." + key, args);
    }

    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }


    private static final TagKey<Item> ENGAGEMENT = TagKey.create(Registries.ITEM, Ids.of(ColonyDynasty.MOD_ID, "engagement_rings"));
    private static final TagKey<Item> WEDDING = TagKey.create(Registries.ITEM, Ids.of(ColonyDynasty.MOD_ID, "wedding_rings"));

    private static ItemStack ring(ServerPlayer player, TagKey<Item> kind) {
        return player.getInventory().items.stream().filter(stack -> stack.is(kind)).findFirst().orElse(ItemStack.EMPTY);
    }

    /** 혼인 계약서나 결혼반지. 둘 다 있으면 반지를 쓴다. */
    static ItemStack contract(ServerPlayer player) {
        ItemStack ring = ring(player, WEDDING);
        if (!ring.isEmpty()) {
            return ring;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CONTRACT.get())) {
                return stack;
            }
        }
        return player.getAbilities().instabuild ? new ItemStack(ModItems.CONTRACT.get()) : ItemStack.EMPTY;
    }

    /** 시민에게 무언가를 한다. 시민의 대답을 돌려준다. */
    public static Component act(ServerPlayer player, ICitizenData citizen, Deed deed) {
        DynastyData data = DynastyData.get(player.server);
        AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
        if (entity == null || entity.level() != player.level() || entity.distanceToSqr(player) > REACH * REACH) {
            return why("far").copy().withStyle(ChatFormatting.RED);
        }
        Component obstacle = obstacle(data, player, citizen, deed);
        if (obstacle != null) {
            return obstacle.copy().withStyle(ChatFormatting.RED);
        }
        Person me = personOf(data, player);
        Person other = Citizens.person(data, citizen);
        Bond bond = bond(data, me, other);
        Personality personality = other.personality();
        data.setDirty();
        return switch (deed) {
            case CHAT, JOKE, STORY, PRAISE, HUG, FLIRT, KISS -> {
                int change = talk(bond, deed, me, other, citizen);
                if (change > 0 && me.has(Trait.HONEST)) {
                    // 숨기는 것이 없는 사람에게는 마음을 더 연다
                    bond.change(1, "reason.colonydynasty.honest");
                    change++;
                }
                Lifestyle.onDeed(data, player, me, citizen, other, deed, change);
                Skills.practice(player, Skill.Intelligence, 3);
                yield say(deed.key() + (change > 0 ? ".good" : ".bad"), speaker(me, other, citizen.isChild()), citizen.getRandom(), change);
            }
            case DATE -> {
                // 구애는 사귀자는 것이다. 기록은 남지 않는다
                int change = talk(bond, Deed.FLIRT, me, other, citizen);
                data.state.date(me, other);
                Lifestyle.onDeed(data, player, me, citizen, other, deed, change);
                yield say("flirt" + (change > 0 ? ".good" : ".bad"), speaker(me, other, citizen.isChild()), citizen.getRandom(), change);
            }
            case GIFT -> {
                Gifted gift = gift(player, data, other, bond, personality);
                if (gift.avoids() != null) {
                    yield say("diet_" + gift.avoids().key(), citizen, gift.change());
                }
                Lifestyle.onDeed(data, player, me, citizen, other, deed, gift.change());
                yield say(gift.change() > 4 ? "gift.good" : "gift.bad", speaker(me, other, citizen.isChild()), citizen.getRandom(), gift.change());
            }
            case FOLLOW, STAY -> {
                Followers.order(other.id, player, deed == Deed.STAY);
                yield say(deed.key(), citizen, 0);
            }
            case RELEASE -> {
                Followers.release(other.id);
                yield say(deed.key(), citizen, 0);
            }
            case PROPOSE -> {
                if (!player.getAbilities().instabuild && needsBlessing(data, player, citizen.getColony(), other)) {
                    yield Realm.petition(data, citizen.getColony(), player, Petition.Kind.MARRIAGE, other.id).message().copy().withStyle(ChatFormatting.DARK_GREEN);
                }
                bond.blessed = false;
                ItemStack token = contract(player);
                // 반지를 끼워 주면 더 기뻐한다
                int joy = token.is(WEDDING) ? 30 : 20;
                token.shrink(1);
                if (wedsLover(data, me, other)) {
                    // 상대의 기존 배우자와는 이혼한다
                    for (Person old : data.state.spouses(other)) {
                        if (!old.id.equals(me.id)) {
                            data.state.part(other, old);
                        }
                    }
                }
                jilt(data, me, other);
                wed(data, me, other);
                CourtService.happened(data, CourtService.home(other), CourtEvent.WEDDING, me, other);
                bond.change(joy, "deed.colonydynasty.propose");
                DynastyService.announce(citizen.getColony(), Component.translatable("message.colonydynasty.married", me.name, other.name).withStyle(ChatFormatting.LIGHT_PURPLE));
                DynastyService.scandal(citizen.getColony(), data, me, other, data.state.closeness(me, other), player);
                yield say("propose", citizen, joy);
            }
            case CHILD -> {
                data.pregnancies.add(new Pregnancy(me.id, other.id, now(player.server) + ModConfig.pregnancyDays() * Life.DAY));
                yield say("child", citizen, 0);
            }
            case ENGAGE -> {
                if (!player.getAbilities().instabuild) {
                    ring(player, ENGAGEMENT).shrink(1);
                }
                data.state.engage(me, other);
                bond.change(12, "deed.colonydynasty.engage");
                DynastyService.announce(citizen.getColony(), Component.translatable("message.colonydynasty.engaged", me.name, other.name).withStyle(ChatFormatting.LIGHT_PURPLE));
                yield say("engage", citizen, 12);
            }
            case BREAK_OFF -> {
                // 약혼을 깨면 파혼이고, 사귀기만 할 때는 헤어진다. 둘 다 기록은 남지 않는다
                if (other.id.equals(me.betrothed)) {
                    data.state.breakOff(me, other);
                    bond.change(-35, "deed.colonydynasty.break_off");
                    yield say("break_off", citizen, -35);
                }
                data.state.endDating(me, other);
                bond.change(-10, "deed.colonydynasty.break_off");
                yield say("break_off_date", citizen, -10);
            }
            case CARRY -> {
                int joy = bond.tired(personality) ? 0 : Math.max(0, talk(bond, Deed.HUG, me, other, citizen));
                Followers.release(other.id);
                Cradles.carry(player, entity);
                yield say("carry", citizen, joy);
            }
            case HOLD -> {
                Cradles.lift(entity, player);
                yield say("hold", citizen, 0);
            }
            case ADOPT -> {
                Adoptions.adopt(data, citizen, other, me, data.state.person(me.partner));
                bond.change(20, "deed.colonydynasty.adopt");
                yield say("adopt", citizen, 20);
            }
            case DIVORCE -> {
                // 여럿과 혼인했다면 이 사람과만 헤어지고, partner는 남은 배우자 가운데 하나가 된다
                divorce(data, me, other, bond);
                yield say("divorce", citizen, -60);
            }
            case HEIR -> {
                House led = Realm.led(data, player, citizen.getColony());
                led.chosenHeir = other.id;
                Adoptions.grumble(citizen.getColony(), data, led, other);
                bond.change(10, "deed.colonydynasty.heir");
                yield say("heir", citizen, 10);
            }
            case BECOME -> {
                PlayerService.handOver(player, citizen);
                yield Component.empty();
            }
            case PHOTO -> Portraits.ask(player, bond, citizen.getRandom());
            case RAISE, TREE -> Component.empty();
        };
    }

    /** 아이를 가지려 할 때 막는 이유. 막는 것이 없으면 null. 시민과 정착지 없이 사는 배우자가 같이 쓴다. */
    static Component childBlock(DynastyData data, ServerPlayer player, Person me, Person other) {
        return data.pregnancies.stream().anyMatch(p -> p.player().equals(me.id) && p.spouse().equals(other.id)) ? why("expecting")
                : bond(data, me, other).opinion < Bond.CHILD ? why("opinion", Bond.CHILD)
                : now(player.server) < data.roles.get(player.getUUID()).nextChild ? why("too_soon")
                : infertile(data, me) ? why("infertile_you") : infertile(data, other) ? why("infertile", other.name) : null;
    }

    /** 혼인을 끊는다. 여럿과 혼인했다면 이 사람과만 헤어지고, partner는 남은 배우자 가운데 하나가 된다. */
    static void divorce(DynastyData data, Person me, Person other, Bond bond) {
        data.state.part(me, other);
        bond.change(-60, "deed.colonydynasty.divorce");
        CourtService.happened(data, CourtService.home(other), CourtEvent.PARTING, me, other);
    }

    /** 선물을 준다. 못 먹는 것이면 그 특성을 돌려주고, 시민과 정착지 없는 사람이 같이 쓴다. */
    record Gifted(int change, Trait avoids) {
    }

    static Gifted gift(ServerPlayer player, DynastyData data, Person other, Bond bond, Personality personality) {
        ItemStack stack = player.getMainHandItem();
        Trait avoids = avoids(Looks.traits(data, other), stack);
        if (avoids != null) {
            // 못 먹는 것을 받으면 귀한 것이라도 반갑지 않다
            int hurt = bond.gift(0, -4, personality);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            return new Gifted(hurt, avoids);
        }
        int change = weigh(player.server, bond, other, stack, personality);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return new Gifted(change, null);
    }

    /** 선물 하나의 호감도를 재서 올린다. 특산품이면 값을 더 치고, 좋아하는 종류면 취향을 더 얹으며, 까닭을 따로 적는다. */
    public static int weigh(MinecraftServer server, Bond bond, Person other, ItemStack stack, Personality personality) {
        Goods.Specialty good = Goods.of(server, stack);
        if (good == null) {
            return bond.gift(value(stack), Gift.taste(other.id, kind(stack)), personality);
        }
        Gift kind = kind(stack) != null ? kind(stack) : Gift.of(good.kind());
        int taste = Gift.taste(other.id, kind) + (kind != null && kind == Gift.favorite(other.id) ? 6 : 0);
        int worth = Math.min(12, Math.max(value(stack), 4 + good.value() / good.lot().getCount()));
        return bond.gift(worth, taste, personality, "reason.colonydynasty.fine_gift");
    }

    /** 다른 사람과 약혼한 채 혼인하면 버림받은 사람이 원망한다. */
    static void jilt(DynastyData data, Person a, Person b) {
        for (Person one : List.of(a, b)) {
            Person left = data.state.person(one.betrothed);
            if (left == null || left == a || left == b) {
                continue;
            }
            left.feel(one, -50);
            for (Person player : List.of(one, left)) {
                if (player.player) {
                    bond(data, player, player == one ? left : one).change(-60, "reason.colonydynasty.jilt");
                }
            }
        }
    }

    /** 시민의 기분. MineColonies의 행복도(0~10)를 그대로 쓴다. */
    static double mood(ICitizenData citizen) {
        return citizen.getCitizenHappinessHandler().getHappiness(citizen.getColony(), citizen);
    }

    /** 선물의 종류. 어디에도 속하지 않으면 null. */
    static Gift kind(ItemStack stack) {
        if (stack.is(ItemTags.FLOWERS)) {
            return Gift.FLOWERS;
        }
        if (stack.has(DataComponents.JUKEBOX_PLAYABLE) || stack.is(Items.NOTE_BLOCK) || stack.is(Items.JUKEBOX) || stack.is(Items.GOAT_HORN)) {
            return Gift.MUSIC;
        }
        if (stack.getItem() instanceof TieredItem || stack.getItem() instanceof ArmorItem || stack.getItem() instanceof ProjectileWeaponItem || stack.is(Items.SHIELD)) {
            return Gift.ARMS;
        }
        return KINDS.get(stack.getItem());
    }

    static int value(ItemStack stack) {
        int base = TREASURES.getOrDefault(stack.getItem(), 2);
        return stack.getRarity() == Rarity.COMMON ? base : Math.max(base, 6 + 4 * stack.getRarity().ordinal());
    }

    /** 아이를 가질 수 없는 특성을 타고났는지. */
    public static boolean infertile(DynastyData data, Person person) {
        return Looks.traits(data, person).contains(Trait.INFERTILE);
    }

    /** 불임 치료제를 쓴다. 불임이었다면 치료하고 true를 돌려준다. */
    public static boolean treat(DynastyData data, Person person) {
        if (!infertile(data, person)) {
            return false;
        }
        person.cured = true;
        data.setDirty();
        return true;
    }

    /** 이 물건을 먹지 못하게 하는 특성. 없으면 null. */
    static Trait avoids(Set<Trait> traits, ItemStack stack) {
        return traits.stream().filter(trait -> trait.diet && stack.is(TagKey.create(Registries.ITEM, Ids.of(ColonyDynasty.MOD_ID, "avoids/" + trait.key())))).findFirst().orElse(null);
    }

    private static Lines.Speaker speaker(Person me, Person other, boolean child) {
        boolean own = other.family().anyMatch(me.id::equals);
        return me.family().anyMatch(other.id::equals) ? Lines.Speaker.PARENT
                : child ? own ? Lines.Speaker.OWN_CHILD : Lines.Speaker.CHILD : own ? Lines.Speaker.GROWN_CHILD
                : married(me, other) ? Lines.Speaker.SPOUSE : Lines.Speaker.CITIZEN;
    }

    /** MCA의 대사도 섞어서 말한다. */
    static Component say(String key, Lines.Speaker speaker, Random random, int change) {
        String borrowed = Lines.pick(speaker, key, random);
        return borrowed == null ? say(speaker.prefix(key), random, change) : withChange(Component.translatable(borrowed), change);
    }

    /** 시민의 말. 같은 상황에도 여러 대답이 있다. */
    private static Component say(String key, ICitizenData citizen, int change) {
        return say(key, citizen.getRandom(), change);
    }

    static Component say(String key, Random random, int change) {
        boolean single = !key.contains(".");
        MutableComponent line = Component.translatable("say.colonydynasty." + key + (single ? "" : "." + (1 + random.nextInt(LINES))));
        return withChange(line, change);
    }

    private static Component withChange(MutableComponent line, int change) {
        return change == 0 ? line : line.append(Component.literal(String.format(" (%+d)", change)).withStyle(change > 0 ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED));
    }

    /** 플레이어끼리 낳은 아이는 정착지 없이 기록으로 태어난다. 정착지 밖에서도 자란다. */
    private static void birthOfPlayers(DynastyData data, MinecraftServer server, Pregnancy pregnancy) {
        data.pregnancies.remove(pregnancy);
        data.setDirty();
        Person mother = data.state.person(pregnancy.player());
        Person father = data.state.person(pregnancy.spouse());
        if (mother == null || father == null || !mother.alive || !father.alive) {
            return;
        }
        Map.Entry<UUID, Role> role = data.roleOf(mother);
        if (role != null) {
            role.getValue().nextChild = now(server) + ModConfig.childCooldownDays() * Life.DAY;
        }
        var rules = ModConfig.rules();
        Genome genome = data.state.conceive(mother, father, trainingOf(data, server, mother), trainingOf(data, server, father), rules, new Random());
        boolean female = new Random().nextBoolean();
        Person child = data.state.addChild(UUID.randomUUID(), childName(data, mother, father), female, genome, mother, father);
        child.adult = false;
        data.setDirty();
        Component message = Component.translatable("message.colonydynasty.your_child", child.name).withStyle(ChatFormatting.LIGHT_PURPLE);
        for (Person parent : List.of(mother, father)) {
            Map.Entry<UUID, Role> parentRole = data.roleOf(parent);
            ServerPlayer online = parentRole == null ? null : server.getPlayerList().getPlayer(parentRole.getKey());
            if (online != null) {
                online.sendSystemMessage(Whereabouts.link(data, null, message));
            }
        }
    }

    private static final String[] FIRST_NAMES = {"Ann", "Bob", "Cid", "Dan", "Eve", "Fay", "Gil", "Hal", "Ivy", "Jon", "Kai", "Lea", "Max", "Nia", "Oto", "Pia"};

    /** 정착지의 이름 목록 없이 정한 이름. 가문이 있으면 가문 이름을 붙인다. */
    private static String childName(DynastyData data, Person mother, Person father) {
        String first = FIRST_NAMES[new Random().nextInt(FIRST_NAMES.length)];
        UUID houseId = mother.house != null ? mother.house : father.house;
        House house = houseId == null ? null : data.state.house(houseId);
        return house == null ? first : first + " " + house.name;
    }

    /** 플레이어가 아이에게 물려주는 숙련. 온라인이 아니면 0이다. */
    private static double[] trainingOf(DynastyData data, MinecraftServer server, Person person) {
        Map.Entry<UUID, Role> role = data.roleOf(person);
        ServerPlayer online = role == null ? null : server.getPlayerList().getPlayer(role.getKey());
        return online != null ? PlayerService.training(online) : new double[Aptitude.COUNT];
    }

    /** 정착지 없이 사는 배우자와의 아이. 배우자의 집에서 자란다. 배우자가 가까이 없어도 태어난다. */
    private static void birthOfLodger(DynastyData data, MinecraftServer server, Pregnancy pregnancy, Person mother, Person father) {
        data.pregnancies.remove(pregnancy);
        data.setDirty();
        if (!mother.alive || !father.alive) {
            return;
        }
        Lodger parent = Households.lodgerOf(server, father.id);
        Map.Entry<UUID, Role> role = data.roleOf(mother);
        if (role != null) {
            role.getValue().nextChild = now(server) + ModConfig.childCooldownDays() * Life.DAY;
        }
        Genome genome = data.state.conceive(mother, father, trainingOf(data, server, mother), trainingOf(data, server, father), ModConfig.rules(), new Random());
        boolean female = new Random().nextBoolean();
        Person child = data.state.addChild(UUID.randomUUID(), childName(data, mother, father), female, genome, mother, father);
        child.adult = false;
        WorldData world = WorldData.get(server);
        world.lodgers.put(child.id, new Lodger(child.id, parent.land, role == null ? null : role.getKey(), parent.home, parent.origin, parent.job));
        world.setDirty();
        data.setDirty();
        if (role != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(role.getKey());
            if (online != null) {
                online.sendSystemMessage(Component.translatable("message.colonydynasty.your_child", child.name).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    /** 플레이어의 아이가 배우자 곁에서 시민으로 태어난다. */
    static void birth(DynastyData data, MinecraftServer server, Pregnancy pregnancy) {
        Person mother0 = data.state.person(pregnancy.player());
        Person father0 = data.state.person(pregnancy.spouse());
        if (mother0 != null && father0 != null && mother0.player && father0.player) {
            birthOfPlayers(data, server, pregnancy);
            return;
        }
        if (mother0 != null && father0 != null && Households.lodgerOf(server, father0.id) != null) {
            birthOfLodger(data, server, pregnancy, mother0, father0);
            return;
        }
        Person me = data.state.person(pregnancy.player());
        Person spouse = data.state.person(pregnancy.spouse());
        IColony colony = spouse == null || !spouse.alive ? null : Citizens.byKey(spouse.colony);
        ICitizenData partner = colony == null ? null : Citizens.find(colony, spouse.id);
        if (me == null || partner == null) {
            // 배우자가 세상을 떠났거나, 플레이어가 배우자를 이어받았다
            data.pregnancies.remove(pregnancy);
            data.setDirty();
            return;
        }
        BlockPos pos = partner.getEntity().map(e -> e.blockPosition()).orElse(null);
        if (pos == null) {
            return; // 배우자가 가까이 있을 때까지 기다린다. 정착지 인구는 따지지 않는다
        }
        data.pregnancies.remove(pregnancy);
        Map.Entry<UUID, Role> role = data.roleOf(me);
        ServerPlayer player = role == null ? null : server.getPlayerList().getPlayer(role.getKey());
        if (role != null) {
            role.getValue().nextChild = now(server) + ModConfig.childCooldownDays() * Life.DAY;
        }
        boolean female = new Random().nextBoolean();
        ICitizenData child = Citizens.create(colony, "", female, true, null);
        child.getCitizenSkillHandler().init(colony, partner, partner, new Random());
        child.generateName(new Random(), me.name, spouse.name, colony.getCitizenNameFile());
        child.setParents(me.name, spouse.name);
        partner.addChildren(child.getId());
        for (Person sibling : data.state.childrenOf(spouse.id)) {
            ICitizenData known = Citizens.find(colony, sibling.id);
            if (known != null) {
                known.addSiblings(child.getId());
                child.addSiblings(known.getId());
            }
        }
        DynastyService.born(child, me, PlayerService.training(player), spouse, Citizens.training(partner));
        Citizens.spawn(colony, child, pos);
        if (player != null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.your_child", child.getName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** 플레이어의 배우자는 다른 시민과 아이를 갖지 않는다. 아이를 가질 수 없는 사람도 뺀다. */
    public static List<ICitizenData> withoutPlayersPartners(List<ICitizenData> citizens) {
        if (citizens.isEmpty()) {
            return citizens;
        }
        DynastyData data = DynastyService.data(citizens.get(0).getColony());
        if (data == null) {
            return citizens;
        }
        return new java.util.ArrayList<>(citizens.stream().filter(citizen -> {
            Person person = data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            Person partner = person == null ? null : data.state.person(person.partner);
            return (partner == null || !partner.player) && !infertile(data, person);
        }).toList());
    }
}
