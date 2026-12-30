package com.neighborsbear.colonydynasty.platform;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.neighborsbear.colonydynasty.core.Adoption;
import com.neighborsbear.colonydynasty.core.Mint;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Rules;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.world.Horses;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** 설정 파일 config/colonydynasty-common.toml. */
public final class ModConfig {
    /** 설정 경로마다 값 하나. 정의한 순서대로 든다. */
    private static final Map<String, ModConfigSpec.ConfigValue<?>> VALUES = new LinkedHashMap<>();

    private static <V extends ModConfigSpec.ConfigValue<?>> V reg(V value) {
        VALUES.put(String.join(".", value.getPath()), value);
        return value;
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.DoubleValue COMMONER_MEAN = reg(number("heredity.commonerMean", "Average aptitude of people with unknown parents.", 40, 1, 100));
    private static final ModConfigSpec.DoubleValue PLAYER_MEAN = reg(number("heredity.playerMean", "Average aptitude players pass on to their children.", 60, 1, 100));
    private static final ModConfigSpec.DoubleValue MUTATION = reg(number("heredity.mutation", "Random spread of a child's aptitude around the parents.", 4, 0, 50));
    private static final ModConfigSpec.DoubleValue LEGACY = reg(number("heredity.legacy", "Aptitude a child gains when both parents have maximum skills.", 8, 0, 100));
    private static final ModConfigSpec.DoubleValue INBREEDING = reg(number("heredity.inbreedingPenalty", "Aptitude lost per 1.0 inbreeding coefficient (siblings are 0.25).", 80, 0, 400));
    private static final ModConfigSpec.DoubleValue KIN_AVERSION = reg(number("heredity.kinAversion", "How much people dislike marriages between relatives. The closer the couple, the more often they refuse, and the more opinion and prestige the marriage costs. 0: nobody minds. Marriages between ancestors and descendants never happen.", 1, 0, 10));
    private static final ModConfigSpec.DoubleValue KIN_LIMIT = reg(number("heredity.kinLimit", "Two citizens related at or above this coefficient cannot be married to each other. Cousins are 0.0625. Players are not affected. 1: no limit.", 1, 0, 1));

    private static final ModConfigSpec.DoubleValue BIRTH_LEVELS = reg(number("effects.birthLevelMultiplier", "Multiplier for bonus skill levels at birth.", 1, 0, 10));
    private static final ModConfigSpec.DoubleValue LEARNING = reg(number("effects.learningMultiplier", "Multiplier for the experience bonus or penalty of aptitudes, rank and ruler. 0 disables it.", 1, 0, 10));

    private static final ModConfigSpec.IntValue PRESTIGE_BIRTH = reg(whole("prestige.birth", "Prestige for a birth in the ruling house.", 10));
    private static final ModConfigSpec.IntValue PRESTIGE_ADULT = reg(whole("prestige.adult", "Prestige when a child of the ruling house comes of age.", 5));
    private static final ModConfigSpec.IntValue PRESTIGE_BUILDING = reg(whole("prestige.buildingLevel", "Prestige per level of a finished building.", 5));
    private static final ModConfigSpec.IntValue PRESTIGE_TOP = reg(whole("prestige.topGrade", "Prestige for a child born with a grade 3 trait.", 25));
    private static final ModConfigSpec.IntValue PRESTIGE_SUCCESSION = reg(whole("prestige.succession", "Prestige for a peaceful succession.", 20));
    private static final ModConfigSpec.DoubleValue CRISIS = reg(number("prestige.crisisLoss", "Share of prestige lost when a ruler dies without an heir.", 0.3, 0, 1));
    private static final ModConfigSpec.DoubleValue FAMILY_SHIELD = reg(number("prestige.familyShield", "How far a settlement of family softens a prestige loss. 1 cuts the loss by the share of family, 0 turns this off.", 1.0, 0, 1));

    private static final ModConfigSpec.BooleanValue DEFAULT_MORTAL = reg(BUILDER.comment("Preselected choice when a player founds a dynasty: false = immortal founder, true = mortal ruler who lives on as the heir.").define("life.defaultMortal", false));
    private static final ModConfigSpec.IntValue PLAYER_DAYS = reg(whole("life.playerDays", "Average lifespan of mortal players in played Minecraft days (20 minutes each). 0 disables aging.", 400));
    private static final ModConfigSpec.IntValue CITIZEN_DAYS = reg(whole("life.citizenDays", "Average adult lifespan of dynasty members and their spouses in Minecraft days. 0 disables aging.", 400));
    private static final ModConfigSpec.DoubleValue LIFE_SPREAD = reg(number("life.spread", "How far a lifespan may be above or below the average. 0.2 means 80% to 120%.", 0.2, 0, 0.9));
    private static final ModConfigSpec.BooleanValue EVERYONE_AGES = reg(BUILDER.comment("Let every citizen grow old, not only dynasty members and their spouses.").define("life.everyoneAges", false));
    private static final ModConfigSpec.BooleanValue DEATH_IS_FINAL = reg(BUILDER.comment("Mortal players continue as their heir after any death, not only after dying of old age.").define("life.deathIsFinal", false));
    private static final ModConfigSpec.IntValue PREGNANCY = reg(whole("life.pregnancyDays", "Days until the child of a player and a citizen is born.", 1));
    private static final ModConfigSpec.IntValue CHILD_COOLDOWN = reg(whole("life.childCooldownDays", "Days a player must wait between two births.", 2));

    private static final ModConfigSpec.IntValue YOUTH_DAYS = reg(whole("youth.days", "Days a child of a dynasty or a noble house is taught, after infancy and before coming of age. 0 makes them adults right after infancy.", 10));
    private static final ModConfigSpec.DoubleValue YOUTH_LEARNING = reg(number("youth.learning", "How much children learn from their tutors. 1 is normal, 0 disables it.", 1, 0, 10));

    private static final ModConfigSpec.IntValue WHIM_DAYS = reg(whole("people.whimDays", "Average days between things the citizens of a colony do on their own, following their personalities: friendships, quarrels, gifts, gossip. Only while a manager of the colony is online. 0 disables them.", 1));
    private static final ModConfigSpec.BooleanValue WHIM_NEWS = reg(BUILDER.comment("Tell the managers of the colony in chat what the citizens did.").define("people.whimMessages", true));

    private static final ModConfigSpec.EnumValue<Adoption> ADOPTION = reg(BUILDER.comment("Whether adopted children can inherit. NEVER: they cannot. LAST: only when no blood relative is left, or when chosen as heir. EQUAL: like any other child.").defineEnum("adoption.heirs", Adoption.LAST));
    private static final ModConfigSpec.DoubleValue ADOPTION_BACKLASH = reg(number("adoption.backlash", "How much people resent an adopted heir or ruler, most of all when a blood relative was passed over. 0: nobody minds.", 1, 0, 10));
    private static final ModConfigSpec.IntValue ADOPTION_DAYS = reg(whole("adoption.citizenDays", "Average days until a family of the colony adopts an orphan: relatives first, then people who like the child. 0: only players adopt.", 4));

    private static final ModConfigSpec.IntValue FOUNDLING_DAYS = reg(whole("adoption.foundlingDays", "Average days until an orphan from a neighbor arrives at a nursery with room. 0: none arrive.", 12));

    private static final ModConfigSpec.IntValue COURT_DAYS = reg(whole("court.days", "Average days between court events while a manager of the colony is online. 0 disables them.", 3));
    private static final ModConfigSpec.IntValue COURT_ANSWER = reg(whole("court.answerDays", "Days to answer a court event before it resolves on its own.", 2));

    private static final ModConfigSpec.IntValue GRANT = reg(whole("realm.grantGold", "Gold coins a king pays when granting a petition for gold.", 8));
    private static final ModConfigSpec.BooleanValue REBELLION = reg(BUILDER.comment("Let citizen players rebel against the king and take over the colony. Time only passes while both are online.").define("realm.rebellion", false));
    private static final ModConfigSpec.IntValue REBELLION_DAYS = reg(whole("realm.rebellionDays", "Days between the call to rebel and its outcome.", 2));
    private static final ModConfigSpec.IntValue TRUCE = reg(whole("realm.truceDays", "Days a defeated rebel must wait before trying again.", 20));

    private static final ModConfigSpec.BooleanValue ASSASSINATION = reg(BUILDER.comment("Let players of one colony have each other's character assassinated. Only characters with a lifespan can die, and only while both players are online.").define("realm.assassination", false));
    private static final ModConfigSpec.BooleanValue PLAYER_WARS = reg(BUILDER.comment("Let kings challenge each other to a war. It starts only when the other king accepts the stakes.").define("realm.playerWars", true));

    private static final ModConfigSpec.BooleanValue PLAYER_FOUNDING = reg(BUILDER.comment("Let players found new colonies. Existing colonies stay as they are, and operators can still use the MineColonies commands.").define("realm.playerFounding", true));
    private static final ModConfigSpec.BooleanValue PLAYER_KINGS = reg(BUILDER.comment("Let players become the ruler of a place that already exists. Off: no throne by abdication, succession or rebellion, and no neighbor by inheritance, plot or war. Players can still live there and rise up to noble or minister. Players who already rule stay rulers. Founding a colony has its own option.").define("realm.playerKings", true));

    private static final ModConfigSpec.BooleanValue LANDS = reg(BUILDER.comment("Turn vanilla villages into neighbors ruled by NPCs that grow on their own. Their villagers are replaced.").define("lands.enabled", true));
    private static final ModConfigSpec.BooleanValue LAND_BUILDINGS = reg(BUILDER.comment("Let neighbors put up MineColonies buildings while a player is near.").define("lands.buildings", true));
    private static final ModConfigSpec.IntValue SAFE_DISTANCE = reg(whole("lands.safeDistance", "Blocks around the world spawn and player colonies in which only small neighbors are found. Empires are found only beyond 2.5 times this distance.", 1500));
    private static final ModConfigSpec.IntValue LAND_CROWD = reg(whole("lands.crowd", "Most people of one neighbor that walk around at the same time.", 24));
    private static final ModConfigSpec.BooleanValue LAND_WARS = reg(BUILDER.comment("Let neighbors conquer each other.").define("lands.wars", true));
    private static final ModConfigSpec.BooleanValue PIRATE_RAIDS = reg(BUILDER.comment("Let raids on coastal colonies come by pirate ship from Not So Friendly Ships, which sails to the shore and lands pirates.").define("lands.pirateRaids", true));
    private static final ModConfigSpec.BooleanValue RAIDS = reg(BUILDER.comment("Let hostile neighbors declare war on players and send soldiers to their colonies. Only while the player is online.").define("lands.raids", true));
    private static final ModConfigSpec.BooleanValue PLAYER_DOWN = reg(BUILDER.comment("Let a player who falls in a battle lie down for a minute instead of dying. Then the neighbor takes the player captive, unless the player is lifted before.").define("lands.playerDown", true));
    private static final ModConfigSpec.BooleanValue DISTANT_BATTLES = reg(BUILDER.comment("Fight wars with numbers once a day without going to the battlefield. Off: a day without a battle moves the war score by 3, and every third day the neighbor sends a raid that the player must defend on the field.").define("lands.distantBattles", false));
    private static final ModConfigSpec.IntValue MAX_TROOPS = reg(whole("lands.maxTroops", "Most citizens of the player who join a battle. 0 means no limit.", 0));
    private static final ModConfigSpec.IntValue MAX_FOES = reg(whole("lands.maxFoes", "Most foes that come to one battle. 0 means no limit, otherwise the share of the neighbor's army is cut to this.", 0));
    private static final ModConfigSpec.IntValue BATTLE_FRONT = reg(whole("lands.battleFront", "Most foes out on the field at the same time. 0 means no limit.", 0));
    private static final ModConfigSpec.EnumValue<Horses.Trade> HORSE_TRADE = reg(BUILDER.comment("When towns and larger neighbors have a stable with a horse trader. MOD: only with Icy's Better Horses. ALWAYS: also without it, selling vanilla horses.").defineEnum("lands.horseTraders", Horses.Trade.MOD));
    private static final ModConfigSpec.EnumValue<Horses.Trade> SHIP_TRADE = reg(BUILDER.comment("When towns and larger neighbors on the coast have a harbor with a shipwright. MOD: only with a ship mod (Small Ships or Not So Small Ships). ALWAYS: also without one, selling vanilla boats. NEVER: no harbor.").defineEnum("lands.shipTraders", Horses.Trade.ALWAYS));
    private static final ModConfigSpec.EnumValue<Names.Tongue> LANGUAGE_NAMES = reg(BUILDER.comment("Language of the names of people, families and settlements, and of the citizens of MineColonies colonies. AUTO: in singleplayer the game language, on a dedicated server English. KOREAN: Korean names (choose it on a dedicated server). ENGLISH: English names.").defineEnum("language.names", Names.Tongue.AUTO));
    private static final ModConfigSpec.EnumValue<Horses.Trade> STABLE_CARE = reg(BUILDER.comment("When the stablemaster of a colony looks after every horse in the stable: feeds hurt horses and foals, never turns a horse with an owner into a cavalry mount, and sells one horse without an owner a day when it is not needed. MOD: only with Icy's Better Horses. ALWAYS: also without it.").defineEnum("colony.stableCare", Horses.Trade.MOD));
    private static final ModConfigSpec.BooleanValue SECRETS = reg(BUILDER.comment("Let someone ask well-known players for a secret favor now and then. It is never listed anywhere and can be ignored.").define("lands.secrets", true));
    private static final ModConfigSpec.BooleanValue SECRET_KILLINGS = reg(BUILDER.comment("Let some of these favors be about killing a person of a neighbor. Players, their citizens and their family are never the target.").define("lands.secretKillings", true));
    private static final ModConfigSpec.BooleanValue START_KINGDOM = reg(BUILDER.comment("When a new world is created, build a kingdom ruled by an NPC on a flat coast near the center of the world and start players on its pier. Needs lands.enabled and lands.buildings. Existing worlds do not change.").define("start.kingdom", false));
    private static final ModConfigSpec.EnumValue<Scale> START_SCALE = reg(BUILDER.comment("Size of the starting kingdom.").defineEnum("start.scale", Scale.REALM));
    private static final ModConfigSpec.IntValue START_BORDER = reg(BUILDER.comment("Width of the world border in blocks, centered on the starting kingdom. 0 leaves the world border alone.").defineInRange("start.border", 0, 0, 59_999_968));
    private static final ModConfigSpec.BooleanValue START_PROTECTION = reg(BUILDER.comment("Protect the starting kingdom. Nothing can be broken or built there. Blocks and items that may still be used are listed in the tags colonydynasty:kingdom_usable and colonydynasty:kingdom_placeable.").define("start.protection", true));

    private static final ModConfigSpec.BooleanValue START_ADVENTURER = reg(BUILDER.comment("Players who join for the first time start as adventurers, as if they had signed up at a guild. Off: anyone can still sign up at a guild for free.").define("adventurers.start", false));

    private static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_GOODS = reg(BUILDER.comment("More specialties of neighbors, one per line: item or #item tag, climate, price in gold ingots. Climate is any, cold, mild, hot, a biome or a #biome tag. Example: \"minecraft:honey_bottle, mild, 3\". Data packs can say more: data/<name>/colonydynasty/specialties/<good>.json").defineList("goods.extra", List.of(), line -> line instanceof String));
    private static final ModConfigSpec.DoubleValue GOODS_DISTANCE = reg(BUILDER.comment("How much the distance to the nearest town that makes a specialty raises what other towns pay for it. Precious goods rise faster. 0: distance does not matter.").defineInRange("goods.distance", 1.0, 0.0, 10.0));

    private static final ModConfigSpec.ConfigValue<List<? extends String>> CURRENCIES = reg(BUILDER.comment("What hamlets take instead of coins, one per line: item or #item tag, value of one. A gold ingot is 100. Prices there are written in the cheapest of them. Exchanges change these too. Items of missing mods are skipped. An empty list makes hamlets use the currency of their region.").defineList("money.currencies", List.of("minecraft:gold_ingot, 100", "minecraft:emerald, 20", "minecraft:diamond, 300"), line -> line instanceof String));
    private static final ModConfigSpec.ConfigValue<List<? extends String>> COINS = reg(BUILDER.comment("Currencies of the regions, one per line: name = item value, item value, ... The item may be a #item tag, and a gold ingot is worth 100. Every region uses one of these currencies, and its towns take nothing else. A currency can have any number of coins, also from other mods. Its name is shown as written unless a resource pack translates currency.colonydynasty.<name>. With one line the whole world shares a currency. An empty list turns coins off: everyone takes money.currencies.").defineList("money.coins", Arrays.stream(Mint.values()).map(Mint::line).toList(), line -> line instanceof String));
    private static final ModConfigSpec.IntValue MONEY_REGION = reg(BUILDER.comment("Width in blocks of a region that shares a currency. Changing this changes the currency of towns that already exist.").defineInRange("money.regionSize", 3000, 256, 100000));
    private static final ModConfigSpec.BooleanValue REFORMS = reg(BUILDER.comment("Kings can reform the currency: every place they rule then uses the currency they chose.").define("money.reforms", true));
    private static final ModConfigSpec.IntValue EXCHANGE_FEE = reg(BUILDER.comment("Percent an exchange keeps. Changing into the currency of its own region is free.").defineInRange("money.exchangeFee", 10, 0, 100));
    private static final ModConfigSpec.BooleanValue EXCHANGES = reg(BUILDER.comment("Towns and larger neighbors have an exchange where players change money. Towns without one take any money. The counter can also be crafted.").define("money.exchanges", true));

    private static final ModConfigSpec.BooleanValue PHOTO_REACTIONS = reg(BUILDER.comment("With Caught on Camera: people notice when they are photographed up close, answer according to their opinion of the player, and sometimes ask for a photo.").define("photos.reactions", true));
    private static final ModConfigSpec.IntValue PHOTO_DISTANCE = reg(BUILDER.comment("Blocks within which people can notice that they are photographed. They must see the photographer: the farther away, the more directly they have to be looking. Crouching halves this distance.").defineInRange("photos.noticeDistance", 12, 1, 64));
    private static final ModConfigSpec.IntValue PHOTO_OFTEN = reg(BUILDER.comment("Photos of one person a player can take before that person gets tired of it.").defineInRange("photos.often", 3, 1, 1000));
    private static final ModConfigSpec.IntValue PHOTO_DAYS = reg(BUILDER.comment("Days after which that count starts again.").defineInRange("photos.days", 3, 1, 1000));

    private static final ModConfigSpec.IntValue NATION = reg(whole("nation.holdings", "Colonies and conquered neighbors needed to found a nation.", 3));
    private static final ModConfigSpec.IntValue VOYAGES = reg(whole("voyages.limit", "Expeditions of one colony that may be under way at the same time. 0 means no limit.", 0));

    private static final ModConfigSpec.BooleanValue TRAVELERS = reg(BUILDER.comment("Show caravans and ships on their way while a player is near.").define("voyages.visible", true));

    private static final ModConfigSpec.IntValue ARCHIVE = reg(whole("records.archiveDays", "Days after a death until the record is reduced to name, parents, house, aptitudes and portrait. The family tree stays complete. 0 disables it.", 100));

    private static final ModConfigSpec.BooleanValue MCA_VILLAGERS = reg(BUILDER.comment("Let MCA turn villagers into MCA villagers and run its own villages (inn visitors, bounty hunters, grim reaper). Off: MCA only provides the looks of citizens.").define("mca.villagers", false));

    public static final ModConfigSpec SPEC = BUILDER.build();


    private ModConfig() {
    }

    private static ModConfigSpec.DoubleValue number(String path, String comment, double value, double min, double max) {
        return BUILDER.comment(comment).defineInRange(path, value, min, max);
    }

    private static ModConfigSpec.IntValue whole(String path, String comment, int value) {
        return BUILDER.comment(comment).defineInRange(path, value, 0, 100000);
    }

    public static Rules rules() {
        return new Rules(MUTATION.get(), LEGACY.get(), INBREEDING.get(), BIRTH_LEVELS.get(), LEARNING.get(),
                PRESTIGE_BIRTH.get(), PRESTIGE_ADULT.get(), PRESTIGE_BUILDING.get(), PRESTIGE_TOP.get(),
                PRESTIGE_SUCCESSION.get(), CRISIS.get(), FAMILY_SHIELD.get());
    }

    public static double commonerMean() {
        return COMMONER_MEAN.get();
    }

    public static double playerMean() {
        return PLAYER_MEAN.get();
    }

    public static double kinAversion() {
        return KIN_AVERSION.get();
    }

    public static double kinLimit() {
        return KIN_LIMIT.get();
    }

    public static boolean defaultMortal() {
        return DEFAULT_MORTAL.get();
    }

    public static int playerDays() {
        return PLAYER_DAYS.get();
    }

    public static int citizenDays() {
        return CITIZEN_DAYS.get();
    }

    public static double lifeSpread() {
        return LIFE_SPREAD.get();
    }

    public static boolean everyoneAges() {
        return EVERYONE_AGES.get();
    }

    public static boolean deathIsFinal() {
        return DEATH_IS_FINAL.get();
    }

    public static int pregnancyDays() {
        return PREGNANCY.get();
    }

    public static int childCooldownDays() {
        return CHILD_COOLDOWN.get();
    }

    public static int youthDays() {
        return YOUTH_DAYS.get();
    }

    public static double youthLearning() {
        return YOUTH_LEARNING.get();
    }

    public static int whimDays() {
        return WHIM_DAYS.get();
    }

    public static boolean whimMessages() {
        return WHIM_NEWS.get();
    }

    public static Adoption adoption() {
        return ADOPTION.get();
    }

    public static double adoptionBacklash() {
        return ADOPTION_BACKLASH.get();
    }

    public static int adoptionDays() {
        return ADOPTION_DAYS.get();
    }

    public static int foundlingDays() {
        return FOUNDLING_DAYS.get();
    }

    public static int courtDays() {
        return COURT_DAYS.get();
    }

    public static int courtAnswerDays() {
        return COURT_ANSWER.get();
    }

    public static int grantGold() {
        return GRANT.get();
    }

    public static boolean rebellion() {
        return REBELLION.get() && playerKings();
    }

    public static void setRebellion(boolean value) {
        REBELLION.set(value);
    }

    public static int rebellionDays() {
        return REBELLION_DAYS.get();
    }

    public static int truceDays() {
        return TRUCE.get();
    }

    public static boolean assassination() {
        return ASSASSINATION.get();
    }

    public static void setAssassination(boolean value) {
        ASSASSINATION.set(value);
    }

    public static boolean playerWars() {
        return PLAYER_WARS.get();
    }

    /** 플레이어가 새 정착지를 세울 수 있는지. */
    public static boolean playerFounding() {
        return PLAYER_FOUNDING.get();
    }

    public static void setPlayerFounding(boolean value) {
        PLAYER_FOUNDING.set(value);
    }

    /** 플레이어가 이미 있는 정착지나 이웃의 왕이 될 수 있는지. */
    public static boolean playerKings() {
        return PLAYER_KINGS.get();
    }

    public static void setPlayerKings(boolean value) {
        PLAYER_KINGS.set(value);
    }

    public static boolean startAdventurer() {
        return START_ADVENTURER.get();
    }

    public static void setStartAdventurer(boolean value) {
        START_ADVENTURER.set(value);
    }

    public static List<? extends String> currencies() {
        return trialCurrencies != null ? trialCurrencies : CURRENCIES.get();
    }

    /** 시험에서만 쓴다. 설정 파일은 고치지 않는다. 시험이 실패해도 파일에 시험의 값이 남지 않는다. null이면 설정대로 한다. */
    public static void setCurrencies(List<String> value) {
        trialCurrencies = value;
    }

    private static List<String> trialCoins;
    private static List<String> trialCurrencies;

    public static List<? extends String> coins() {
        return trialCoins != null ? trialCoins : COINS.get();
    }

    /** 시험에서만 쓴다. {@link #setCurrencies}와 같다. */
    public static void setCoins(List<String> value) {
        trialCoins = value;
    }

    public static int moneyRegion() {
        return MONEY_REGION.get();
    }

    public static boolean reforms() {
        return REFORMS.get();
    }

    public static int exchangeFee() {
        return EXCHANGE_FEE.get();
    }

    public static boolean exchanges() {
        return EXCHANGES.get();
    }

    public static double goodsDistance() {
        return GOODS_DISTANCE.get();
    }

    public static List<? extends String> extraGoods() {
        return EXTRA_GOODS.get();
    }

    public static boolean photoReactions() {
        return PHOTO_REACTIONS.get();
    }

    public static int photoDistance() {
        return PHOTO_DISTANCE.get();
    }

    public static int photoOften() {
        return PHOTO_OFTEN.get();
    }

    public static int photoDays() {
        return PHOTO_DAYS.get();
    }

    public static boolean travelers() {
        return TRAVELERS.get();
    }

    public static boolean lands() {
        return LANDS.get();
    }

    public static boolean landBuildings() {
        return LAND_BUILDINGS.get();
    }

    public static int safeDistance() {
        return SAFE_DISTANCE.get();
    }

    public static int landCrowd() {
        return LAND_CROWD.get();
    }

    public static boolean landWars() {
        return LAND_WARS.get();
    }

    public static boolean playerDown() {
        return PLAYER_DOWN.get();
    }

    public static boolean pirateRaids() {
        return PIRATE_RAIDS.get();
    }

    public static boolean raids() {
        return RAIDS.get();
    }

    public static boolean distantBattles() {
        return DISTANT_BATTLES.get();
    }

    /** 시험용: 싸움을 숫자로 치르는지 바꾼다. */
    public static void setDistantBattles(boolean value) {
        DISTANT_BATTLES.set(value);
    }

    public static int maxTroops() {
        return MAX_TROOPS.get();
    }

    public static int maxFoes() {
        return MAX_FOES.get();
    }

    public static int battleFront() {
        return BATTLE_FRONT.get();
    }

    public static boolean startKingdom() {
        return START_KINGDOM.get();
    }

    public static Scale startScale() {
        return START_SCALE.get();
    }

    public static int startBorder() {
        return START_BORDER.get();
    }

    public static Horses.Trade shipTrade() {
        return SHIP_TRADE.get();
    }

    public static Names.Tongue languageNames() {
        return LANGUAGE_NAMES.get();
    }

    public static void setLanguageNames(Names.Tongue value) {
        LANGUAGE_NAMES.set(value);
    }

    public static Horses.Trade horseTrade() {
        return HORSE_TRADE.get();
    }

    public static Horses.Trade stableCare() {
        return STABLE_CARE.get();
    }

    public static void setStableCare(Horses.Trade value) {
        STABLE_CARE.set(value);
    }

    public static void setHorseTrade(Horses.Trade value) {
        HORSE_TRADE.set(value);
    }

    public static boolean secrets() {
        return SECRETS.get();
    }

    public static boolean secretKillings() {
        return SECRET_KILLINGS.get();
    }

    public static boolean startProtection() {
        return START_PROTECTION.get();
    }

    public static int nationHoldings() {
        return Math.max(1, NATION.get());
    }

    public static int voyages() {
        return VOYAGES.get();
    }

    public static int archiveDays() {
        return ARCHIVE.get();
    }

    public static boolean mcaVillagers() {
        return MCA_VILLAGERS.get();
    }

    public static void setMcaVillagers(boolean value) {
        MCA_VILLAGERS.set(value);
    }

    /** 설정의 정의(기본값, 설명, 검사)를 경로로 찾는다. 모르는 경로면 null이다. */
    private static ModConfigSpec.ValueSpec spec(String path) {
        Object found = SPEC.getSpec().get(path);
        return found instanceof ModConfigSpec.ValueSpec value ? value : null;
    }

    /** 모든 설정의 경로. 정의한 순서다. */
    public static List<String> paths() {
        return List.copyOf(VALUES.keySet());
    }

    public static Object value(String path) {
        ModConfigSpec.ConfigValue<?> leaf = VALUES.get(path);
        return leaf == null ? null : leaf.get();
    }

    public static Object fallback(String path) {
        ModConfigSpec.ValueSpec spec = spec(path);
        return spec == null ? null : spec.getDefault();
    }

    public static String comment(String path) {
        ModConfigSpec.ValueSpec spec = spec(path);
        return spec == null ? null : spec.getComment();
    }

    /** 값을 글로 쓴다. 목록은 줄마다 하나씩, 열거형은 이름이다. */
    public static String text(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).collect(Collectors.joining("\n"));
        }
        if (value instanceof Enum<?> constant) {
            return constant.name();
        }
        return String.valueOf(value);
    }

    /** 글을 기본값의 형에 맞춰 읽는다. 읽을 수 없거나 범위를 벗어나면 null이다. */
    public static Object parse(String path, String text) {
        ModConfigSpec.ValueSpec spec = spec(path);
        Object base = fallback(path);
        if (spec == null || base == null || text == null) {
            return null;
        }
        Object value;
        if (base instanceof Boolean) {
            String word = text.trim();
            if (!word.equalsIgnoreCase("true") && !word.equalsIgnoreCase("false")) {
                return null;
            }
            value = Boolean.parseBoolean(word);
        } else if (base instanceof Integer) {
            try {
                value = Integer.parseInt(text.trim());
            } catch (NumberFormatException error) {
                return null;
            }
        } else if (base instanceof Double) {
            try {
                value = Double.parseDouble(text.trim());
            } catch (NumberFormatException error) {
                return null;
            }
            if (!Double.isFinite((Double) value)) {
                return null;
            }
        } else if (base instanceof Enum<?> constant) {
            String name = text.trim();
            value = Arrays.stream(constant.getDeclaringClass().getEnumConstants()).filter(c -> ((Enum<?>) c).name().equals(name)).findFirst().orElse(null);
            if (value == null) {
                return null;
            }
        } else if (base instanceof List<?>) {
            value = text.lines().map(String::trim).filter(line -> !line.isEmpty()).toList();
        } else {
            return null;
        }
        return spec.test(value) ? value : null;
    }

    /** 읽을 수 있는 것만 바꾸고, 바뀐 개수를 돌려준다. 하나라도 바뀌면 파일에 쓴다. */
    public static int put(Map<String, String> changes) {
        int changed = 0;
        for (Map.Entry<String, String> entry : changes.entrySet()) {
            ModConfigSpec.ConfigValue<?> leaf = VALUES.get(entry.getKey());
            Object value = parse(entry.getKey(), entry.getValue());
            if (leaf == null || value == null || Objects.equals(leaf.get(), value)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            ModConfigSpec.ConfigValue<Object> typed = (ModConfigSpec.ConfigValue<Object>) leaf;
            typed.set(value);
            changed++;
        }
        if (changed > 0) {
            SPEC.save();
        }
        return changed;
    }
}
