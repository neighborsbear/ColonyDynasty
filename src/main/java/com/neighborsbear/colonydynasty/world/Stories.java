package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Story;
import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 연대기: 큰 선택을 한 줄씩 남긴다. */
public final class Stories {
    /** 연대기에 적는 별명의 이름 앞에 붙는 말. */
    static final String EPITHET = "epithet.colonydynasty.";

    /** 글의 key마다 앞에 붙이는 아이템. 적지 않은 key는 아이콘이 없다. */
    private static final Map<String, String> ICONS = new HashMap<>();

    static {
        // 왕관과 현수막, 검과 방패: 왕위와 나라, 싸움
        icon("colonydynasty:crown", "coronation", "coronation_land", "new_king", "new_ruler", "succession", "usurped", "inherited_land");
        icon("minecraft:white_banner", "founded", "founded_noble", "nation", "nation_joined", "colonized", "place_noble", "rank_up");
        icon("minecraft:red_banner", "nation_fallen", "coup", "faction_crushed");
        icon("minecraft:iron_sword", "war", "war_defend", "rival_war");
        icon("minecraft:shield", "land_freed", "land_spare");
        icon("minecraft:golden_sword", "land_conquered", "land_annex", "land_won", "rival_won", "land_plunder");
        icon("minecraft:fire_charge", "land_fallen", "land_raze", "land_lost", "war_lost");
        // 평화와 조약
        icon("minecraft:white_tulip", "peace", "rival_peace");
        // 플레이어끼리의 싸움 이야기
        icon("minecraft:iron_sword", "rival_fight");
        icon("minecraft:golden_sword", "rival_fight_won");
        icon("minecraft:red_banner", "rival_fight_draw");
        icon("colonydynasty:treaty", "alliance", "sworn", "land_tribute", "land_vassal");
        icon("minecraft:paper", "alliance_broken");
        // 죽음과 음모
        icon("minecraft:skeleton_skull", "ruler_slain", "assassinated", "secret_ruler", "lost", "throne_empty");
        icon("minecraft:spider_eye", "murder_failed", "plot_failed", "avenger");
        // 가족과 아이
        icon("colonydynasty:marriage_contract", "royal_marriage", "wed_abroad");
        icon("minecraft:cake", "came_of_age");
        icon("minecraft:book", "foster");
        icon("minecraft:bread", "adopted", "secret_family");
        icon("minecraft:nether_star", "prodigy");
        // 땅과 길
        icon("minecraft:compass", "found_land", "found_by_voyage", "found_by_rumor");
        icon("minecraft:oak_chest_boat", "route", "silk_road");
        icon("minecraft:spyglass", "pirates_beaten");
        // 싸움의 결과
        icon("minecraft:golden_sword", "battle_won_field", "battle_won_plunder", "battle_won_defend");
        icon("minecraft:iron_sword", "battle_lost_field");
        icon("minecraft:skeleton_skull", "battle_leader");
        icon("minecraft:lead", "battle_captured");
        icon("minecraft:iron_bars", "player_captured");
        icon("minecraft:emerald", "player_freed");
        icon("minecraft:bell", "land_grew");
        icon("minecraft:red_bed", "moved_in", "recruit_refugee", "recruit_claimant", "place_resident");
        icon("minecraft:writable_book", "place_officer");
        // 법과 재물
        icon("colonydynasty:septim_gold", "reform", "reform_end");
        icon("colonydynasty:elixir_herb", "elixir");
        icon("minecraft:oak_door", "exiled", "secret_heir");
        icon("minecraft:gold_ingot", "grateful");
        // 병역 제도를 바꾼 날
        icon("minecraft:iron_helmet", "conscription");
        // secret_rival은 아무 아이콘도 두지 않는다
    }

    private Stories() {
    }

    private static void icon(String item, String... keys) {
        for (String key : keys) {
            ICONS.put(key, item);
        }
    }

    /** 글의 key에 맞는 아이템. 아이콘이 없거나 레지스트리에 없는 아이템이면 null. */
    public static Item icon(Story story) {
        String id = ICONS.get(story.key());
        if (id == null) {
            return null;
        }
        int colon = id.indexOf(':');
        ResourceLocation location = Ids.of(id.substring(0, colon), id.substring(colon + 1));
        return BuiltInRegistries.ITEM.containsKey(location) ? BuiltInRegistries.ITEM.get(location) : null;
    }

    public static long day(MinecraftServer server) {
        return server.overworld().getGameTime() / Life.DAY;
    }

    public static void tell(MinecraftServer server, String key, String place, Object... args) {
        List<String> words = Arrays.stream(args).map(arg -> arg instanceof Component text ? text.getString() : String.valueOf(arg)).toList();
        WorldData.get(server).tell(new Story(day(server), key, place, words));
    }

    public static MutableComponent text(Story story) {
        Object[] args = new Object[story.args().size() + 1];
        args[0] = story.place();
        for (int i = 1; i < args.length; i++) {
            String word = story.args().get(i - 1);
            // 화폐의 이름과 별명은 보는 사람의 언어로 나온다
            args[i] = word.startsWith(EPITHET) || word.startsWith(Policies.NAME) ? Component.translatable(word) : word.startsWith(Reforms.CURRENCY) ? Component.translatableWithFallback(word, word.substring(Reforms.CURRENCY.length())) : word;
        }
        return Component.translatable("story.colonydynasty." + story.key(), args);
    }
}
