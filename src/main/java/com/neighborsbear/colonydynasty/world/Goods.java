package com.neighborsbear.colonydynasty.world;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Adventurer;
import com.neighborsbear.colonydynasty.core.Haul;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.StackData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * 특산품. 데이터팩의 data/(이름)/colonydynasty/specialties/ 안의 파일 하나가 특산품 하나이고,
 * 설정의 goods.extra와 /dynasty goods 명령어로도 더할 수 있다.
 */
public final class Goods {
    private static final Gson GSON = new Gson();
    private static final String FOLDER = "colonydynasty/specialties";
    /** 사들이는 것의 수. */
    private static final int WANTED = 8;
    /** 특산품을 고르는 판. 이보다 낮게 저장된 마을은 앞의 것을 지킨 채 모자란 만큼만 더 고른다. */
    private static final int EDITION = 1;

    /**
     * 특산품 하나.
     *
     * @param lot    한 번에 사고파는 묶음
     * @param value  나는 곳에서 묶음 하나의 값(금괴). 클수록 먼 길에서 더 많이 오른다
     * @param hidden 직접 가 보기 전에는 알려 주지 않는지
     */
    public record Specialty(String id, ItemStack lot, String kind, List<String> climate, float coldest, float hottest, int value, int weight, boolean hidden) {
        Component name() {
            return lot.getHoverName();
        }

        /** 물건 하나하나의 값에 맞춰 줄인 수. 값이 1인 물건의 수로 센다. */
        ItemStack worth(int count) {
            ItemStack stack = lot.copy();
            stack.setCount(Math.max(1, Math.min(lot.getMaxStackSize(), Math.round(count * lot.getCount() / (float) value))));
            return stack;
        }

        boolean grows(Holder<Biome> biome) {
            if (biome == null) {
                return climate.isEmpty() && coldest <= -10 && hottest >= 10;
            }
            float warmth = biome.value().getBaseTemperature();
            return warmth >= coldest && warmth <= hottest && (climate.isEmpty() || climate.stream().anyMatch(name -> fits(biome, name)));
        }

        private static boolean fits(Holder<Biome> biome, String name) {
            float warmth = biome.value().getBaseTemperature();
            return switch (name) {
                case "any" -> true;
                case "cold" -> warmth < COLD;
                case "mild" -> warmth >= COLD && warmth < HOT;
                case "hot" -> warmth >= HOT;
                default -> name.startsWith("#") ? named(name.substring(1)) != null && biome.is(TagKey.create(Registries.BIOME, named(name.substring(1))))
                        : named(name) != null && biome.is(named(name));
            };
        }
    }

    private static final float COLD = 0.3F;
    private static final float HOT = 1;
    /** 데이터팩에서 읽은 그대로. 아이템은 처음 쓸 때 만든다. */
    private static Map<ResourceLocation, JsonElement> files = Map.of();
    private static Map<String, Specialty> all;

    private Goods() {
    }

    /** 데이터팩을 다시 읽을 때마다 부른다. */
    public static final class Loader extends SimpleJsonResourceReloadListener {
        public Loader() {
            super(GSON, FOLDER);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> read, ResourceManager resources, ProfilerFiller profiler) {
            files = Map.copyOf(read);
            all = null;
            Money.clear();
        }
    }

    static void clear() {
        all = null;
        Money.clear();
    }

    private static ResourceLocation named(String name) {
        return ResourceLocation.tryParse(name);
    }

    // ---- 목록 ----

    /** 지금 있는 모든 특산품. 이름 순서다. */
    public static Map<String, Specialty> all(MinecraftServer server) {
        if (all == null) {
            Map<String, Specialty> found = new TreeMap<>();
            files.forEach((name, json) -> {
                try {
                    add(found, read(server, name.toString(), json.getAsJsonObject()));
                } catch (RuntimeException error) {
                    // 숨긴 특산품일 수도 있으므로 이름만 적는다
                    ColonyDynasty.LOGGER.error("Could not read the specialty {}: {}", name, error.getMessage());
                }
            });
            ModConfig.extraGoods().forEach(line -> extra(found, line));
            WorldData data = WorldData.get(server);
            for (CompoundTag tag : data.goods) {
                ItemStack stack = StackData.load(server.registryAccess(), tag.getCompound("stack"));
                String climate = tag.getString("climate");
                add(found, stack.isEmpty() ? null : new Specialty(tag.getString("id"), stack, "material", climate.isEmpty() ? List.of() : List.of(climate), -10, 10, Math.max(1, tag.getInt("value")), 10, false));
            }
            data.goodsOff.forEach(found::remove);
            all = found;
        }
        return all;
    }

    /** 이 물건과 같은 특산품. 내구가 닳은 것도 같다고 본다. 없으면 null. */
    public static Specialty of(MinecraftServer server, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        CompoundTag same = plain(server, stack);
        for (Specialty one : all(server).values()) {
            if (one.lot.is(stack.getItem()) && plain(server, one.lot).equals(same)) {
                return one;
            }
        }
        return null;
    }

    private static void add(Map<String, Specialty> found, Specialty one) {
        if (one != null) {
            found.put(one.id, one);
        }
    }

    /** 그 아이템이 없으면(그 모드가 없으면) null. */
    private static Specialty read(MinecraftServer server, String name, JsonObject json) {
        String item = GsonHelper.getAsString(json, "item");
        ResourceLocation id = named(item);
        if (id == null) {
            throw new IllegalArgumentException("bad item name " + item);
        }
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            return null;
        }
        ItemStack stack = StackData.read(server.registryAccess(), json, BuiltInRegistries.ITEM.get(id));
        stack.setCount(Math.max(1, Math.min(stack.getMaxStackSize(), GsonHelper.getAsInt(json, "count", 1))));
        List<String> climate = new ArrayList<>();
        float coldest = -10;
        float hottest = 10;
        if (json.has("climate")) {
            JsonObject where = GsonHelper.getAsJsonObject(json, "climate");
            for (JsonElement each : GsonHelper.getAsJsonArray(where, "biomes", new JsonArray())) {
                climate.add(each.getAsString());
            }
            coldest = GsonHelper.getAsFloat(where, "min_temperature", coldest);
            hottest = GsonHelper.getAsFloat(where, "max_temperature", hottest);
        }
        return new Specialty(name, stack, GsonHelper.getAsString(json, "kind", "material"), List.copyOf(climate), coldest, hottest,
                Math.max(1, GsonHelper.getAsInt(json, "value", 2)), Math.max(1, GsonHelper.getAsInt(json, "weight", 10)), GsonHelper.getAsBoolean(json, "hidden", false));
    }

    /** 설정의 한 줄: 아이템이나 #태그, 기후, 값. 뒤의 둘은 없어도 된다. */
    private static void extra(Map<String, Specialty> found, String line) {
        String[] parts = line.trim().split("\\s*,\\s*");
        boolean tag = parts[0].startsWith("#");
        ResourceLocation id = named(tag ? parts[0].substring(1) : parts[0]);
        int value = 2;
        try {
            value = parts.length > 2 ? Math.max(1, Integer.parseInt(parts[2])) : value;
        } catch (NumberFormatException error) {
            id = null;
        }
        if (id == null) {
            ColonyDynasty.LOGGER.error("Could not read the line \"{}\" of goods.extra", line);
            return;
        }
        List<Item> items = new ArrayList<>();
        if (tag) {
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id)).forEach(item -> items.add(item.value()));
        } else if (BuiltInRegistries.ITEM.containsKey(id)) {
            items.add(BuiltInRegistries.ITEM.get(id));
        }
        List<String> climate = parts.length > 1 && !parts[1].isEmpty() ? List.of(parts[1]) : List.of();
        for (Item item : items) {
            add(found, new Specialty(BuiltInRegistries.ITEM.getKey(item).toString(), new ItemStack(item), "material", climate, -10, 10, value, 10, false));
        }
    }

    // ---- 마을마다의 특산품 ----

    /** 그 땅의 생물군계. 땅을 불러오지 않고 알아낸다. */
    private static Holder<Biome> biome(MinecraftServer server, Land land) {
        ServerLevel level = Lands.level(server, land);
        return level == null ? null : level.getChunkSource().getGenerator().getBiomeSource()
                .getNoiseBiome(land.x >> 2, Math.max(level.getSeaLevel(), land.y) >> 2, land.z >> 2, level.getChunkSource().randomState().sampler());
    }

    /** 그 땅이 더운 곳인지. */
    /** 추운 땅인지. 배 상인은 추운 곳에서 드라카르를 판다. */
    public static boolean cold(MinecraftServer server, Land land) {
        return biome(server, land).value().getBaseTemperature() < COLD;
    }

    public static boolean hot(MinecraftServer server, Land land) {
        Holder<Biome> biome = biome(server, land);
        return biome != null && biome.value().getBaseTemperature() >= HOT;
    }

    /** 이 마을에서 나는 것. 맨 앞이 대표 특산품이다. 특산품이 하나도 없는 세계에서만 비어 있다. */
    public static List<Specialty> made(MinecraftServer server, Land land) {
        choose(server, land);
        return known(server, land.goods);
    }

    /** 이 마을이 사들이는 것. 맨 앞이 가장 모자란 것이다. */
    public static List<Specialty> wanted(MinecraftServer server, Land land) {
        choose(server, land);
        return known(server, land.wants);
    }

    private static List<Specialty> known(MinecraftServer server, List<String> ids) {
        return ids.stream().map(all(server)::get).filter(s -> s != null).toList();
    }

    private static void choose(MinecraftServer server, Land land) {
        Map<String, Specialty> all = all(server);
        boolean made = land.goods.stream().anyMatch(all::containsKey);
        boolean wanted = land.wants.stream().anyMatch(all::containsKey);
        boolean grow = land.goodsEdition < EDITION;
        if (all.isEmpty() || made && wanted && !grow || made && all.size() < 2) {
            return;
        }
        Random random = new Random(land.seed * 31 + 17);
        int most = 2 + Math.min(3, land.scale.ordinal());
        if (!made) {
            land.goods.clear();
            // 예전에 저장한 마을은 그때의 특산품을 지킨다
            String old = ColonyDynasty.MOD_ID + ":" + land.good.key();
            if (land.settledGoods && all.containsKey(old)) {
                land.goods.add(old);
            }
        }
        if (!made || grow) {
            Holder<Biome> biome = biome(server, land);
            List<Specialty> local = all.values().stream().filter(s -> s.grows(biome)).toList();
            // 기후에 맞는 것이 하나도 없으면 아무것이나 난다
            List<Specialty> pool = new ArrayList<>(local.isEmpty() ? all.values() : local);
            // 사들이던 것이 이 마을에서 나게 되지 않게 한다
            pool.removeIf(s -> land.goods.contains(s.id) || made && land.wants.contains(s.id));
            if (land.settledGoods && land.goods.contains(ColonyDynasty.MOD_ID + ":" + land.good.key())) {
                pool.remove(all.get(ColonyDynasty.MOD_ID + ":" + land.lack.key()));
            }
            pick(pool, land.goods, most, random, s -> true);
        }
        if (!grow) {
            land.wants.clear();
        }
        List<Specialty> pool = new ArrayList<>(all.values());
        pool.removeIf(s -> land.goods.contains(s.id) || land.wants.contains(s.id) || s.hidden);
        String lack = ColonyDynasty.MOD_ID + ":" + land.lack.key();
        if (!grow && land.settledGoods && pool.contains(all.get(lack))) {
            land.wants.add(lack);
            pool.remove(all.get(lack));
        }
        pick(pool, land.wants, WANTED, random, s -> true);
        land.goodsEdition = EDITION;
        WorldData.get(server).setDirty();
    }

    private static void pick(List<Specialty> pool, List<String> into, int most, Random random, Predicate<Specialty> ok) {
        while (into.size() < most && !pool.isEmpty()) {
            Specialty one = roll(pool, random);
            pool.remove(one);
            if (ok.test(one)) {
                into.add(one.id);
            }
        }
    }

    private static Specialty roll(List<Specialty> pool, Random random) {
        int roll = random.nextInt(pool.stream().mapToInt(Specialty::weight).sum());
        for (Specialty one : pool) {
            roll -= one.weight;
            if (roll < 0) {
                return one;
            }
        }
        return pool.get(0);
    }

    /**
     * 이 마을에서 가장 가까운 산지까지의 거리. 이 마을에서 나면 0이고, 알려진 산지가 없으면 {@link Haul#UNKNOWN}이다.
     * 어디에서 가져왔는지는 보지 않으므로, 멀리서 사 와도 가까운 곳에서 나는 물건은 싸다.
     */
    public static double source(MinecraftServer server, Land land, Specialty good) {
        CompoundTag same = plain(server, good);
        return List.copyOf(WorldData.get(server).lands.values()).stream()
                .filter(other -> !other.ruined && other.dimension.equals(land.dimension))
                .filter(other -> made(server, other).stream().anyMatch(s -> s.id.equals(good.id) || s.lot.is(good.lot.getItem()) && plain(server, s).equals(same)))
                .mapToDouble(other -> other.distance(land.x, land.z)).min().orElse(Haul.UNKNOWN);
    }

    /** 묶음의 수를 뺀 물건 자체. 이름이 다른 특산품이라도 같은 물건이면 같다. */
    private static CompoundTag plain(MinecraftServer server, Specialty good) {
        return plain(server, good.lot);
    }

    /** 내구 손상을 뺀 물건 하나. */
    private static CompoundTag plain(MinecraftServer server, ItemStack stack) {
        ItemStack one = stack.copyWithCount(1);
        if (one.isDamageableItem()) {
            one.setDamageValue(0);
        }
        return StackData.save(server.registryAccess(), one);
    }

    /** 이 마을이 그 특산품 한 묶음을 사들이는 값(금괴). */
    public static double price(MinecraftServer server, Land land, Specialty good, boolean lack) {
        return Haul.price(good.value, lack, source(server, land, good), ModConfig.goodsDistance());
    }

    /** 먼 곳에서 가져온 아무 특산품. 없으면 null. */
    static Specialty any(MinecraftServer server, Random random) {
        List<Specialty> open = all(server).values().stream().filter(s -> !s.hidden).toList();
        return open.isEmpty() ? null : roll(open, random);
    }

    /** 앞 마을에서 난 것이 뒤 마을에 모자란지. */
    static boolean matches(MinecraftServer server, Land from, Land to) {
        List<Specialty> lack = wanted(server, to);
        return !lack.isEmpty() && made(server, from).contains(lack.get(0));
    }

    /** 왕국 화면에 적는 글. 숨긴 특산품은 그 마을에 가 본 사람에게만 보인다. */
    static Component line(ServerPlayer player, Land land) {
        MinecraftServer server = player.server;
        boolean been = Guilds.of(player).knows(Adventurer.Sight.LAND, land.id.toString()) || Lands.at(WorldData.get(server), player.serverLevel(), player.blockPosition(), 160) == land;
        Component made = join(made(server, land).stream().filter(s -> been || !s.hidden).toList());
        List<Specialty> lack = wanted(server, land);
        return Component.translatable("text.colonydynasty.land_goods", made, lack.isEmpty() ? Component.literal("-") : lack.get(0).name());
    }

    private static Component join(List<Specialty> goods) {
        if (goods.isEmpty()) {
            return Component.literal("?");
        }
        var text = Component.empty();
        for (int i = 0; i < goods.size(); i++) {
            text.append(i == 0 ? "" : ", ").append(goods.get(i).name());
        }
        return text;
    }

    // ---- 명령어 ----

    /** 손에 든 것을 특산품으로 올린다. climate이 null이면 지금 서 있는 곳의 기후다. */
    public static Component register(ServerPlayer player, String climate, int value) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return Component.translatable("why.colonydynasty.empty_hand").withStyle(ChatFormatting.RED);
        }
        float warmth = player.level().getBiome(player.blockPosition()).value().getBaseTemperature();
        String where = climate != null ? climate : warmth < COLD ? "cold" : warmth < HOT ? "mild" : "hot";
        WorldData data = WorldData.get(player.server);
        String base = "world:" + BuiltInRegistries.ITEM.getKey(held.getItem()).toString().replace(':', '/');
        String name = base;
        for (int i = 2; all(player.server).containsKey(name); i++) {
            name = base + "_" + i;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("id", name);
        tag.put("stack", StackData.save(player.server.registryAccess(), held.copy()));
        tag.putString("climate", where);
        tag.putInt("value", value);
        data.goods.add(tag);
        data.goodsOff.remove(name);
        data.setDirty();
        all = null;
        // 마을 안에서 올리면 그 마을에서 바로 난다
        Land here = Lands.at(data, player.serverLevel(), player.blockPosition(), 160);
        if (here != null) {
            made(player.server, here);
            wanted(player.server, here);
            here.goods.add(0, name);
            Market.clear();
            return Component.translatable("message.colonydynasty.good_here", held.getHoverName(), name, here.name).withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("message.colonydynasty.good_added", held.getHoverName(), name).withStyle(ChatFormatting.GOLD);
    }

    /** 특산품에서 뺀다. 데이터팩이나 설정에 있는 것도 이 세계에서는 빠진다. */
    public static Component remove(MinecraftServer server, String name) {
        if (!all(server).containsKey(name)) {
            return Component.translatable("message.colonydynasty.good_unknown", name).withStyle(ChatFormatting.RED);
        }
        WorldData data = WorldData.get(server);
        if (!data.goods.removeIf(tag -> tag.getString("id").equals(name))) {
            data.goodsOff.add(name);
        }
        data.setDirty();
        Market.clear();
        all = null;
        return Component.translatable("message.colonydynasty.good_removed", name).withStyle(ChatFormatting.GOLD);
    }

    /** 뺐던 것을 되돌린다. */
    public static Component restore(MinecraftServer server, String name) {
        WorldData data = WorldData.get(server);
        boolean was = data.goodsOff.remove(name);
        data.setDirty();
        all = null;
        return Component.translatable("message.colonydynasty." + (was ? "good_restored" : "good_unknown"), name).withStyle(was ? ChatFormatting.GOLD : ChatFormatting.RED);
    }

    /** 숨긴 것은 수만 알려 준다. */
    public static List<Component> list(MinecraftServer server) {
        List<Component> lines = new ArrayList<>();
        long hidden = all(server).values().stream().filter(Specialty::hidden).count();
        lines.add(Component.translatable("message.colonydynasty.good_list", all(server).size(), hidden).withStyle(ChatFormatting.GOLD));
        for (Specialty one : all(server).values()) {
            if (!one.hidden) {
                String climate = one.climate.isEmpty() ? one.coldest <= -10 && one.hottest >= 10 ? "any" : String.format(Locale.ROOT, "%.1f~%.1f", one.coldest, one.hottest) : String.join(" ", one.climate);
                lines.add(Component.literal(one.id + "  ").withStyle(ChatFormatting.GRAY).append(one.name()).append(" x" + one.lot.getCount() + ", " + one.kind + ", " + climate + ", " + one.value));
            }
        }
        return lines;
    }
}
