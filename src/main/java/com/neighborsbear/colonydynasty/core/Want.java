package com.neighborsbear.colonydynasty.core;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 이웃 마을의 누군가가 바라는 것. 마을과 차례만으로 정해지므로 저장하지 않는다.
 *
 * @param what  물건이나 동물의 이름, 장소는 biome/이름 또는 structure/이름
 * @param asker 바라는 사람의 자리
 */
public record Want(Kind kind, String what, int count, int asker) {
    /** 새로 바라는 것이 생기는 간격(일). */
    public static final int DAYS = 5;

    public enum Kind {
        /** 물건을 가져다준다. */
        GOODS(8, 6),
        /** 동물이나 괴물을 보고 와서 이야기해 준다. */
        LORE(6, 5),
        /** 먼 곳에 다녀와서 이야기해 준다. */
        PLACE(14, 10);

        /** 보답으로 주는 에메랄드. */
        public final int emeralds;
        /** 오르는 호감도. */
        public final int opinion;

        Kind(int emeralds, int opinion) {
            this.emeralds = emeralds;
            this.opinion = opinion;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final String[][] GOODS = {
            {"honeycomb", "6"}, {"glow_ink_sac", "3"}, {"amethyst_shard", "8"}, {"cocoa_beans", "8"}, {"pumpkin_pie", "4"}, {"lantern", "6"},
            {"book", "5"}, {"painting", "3"}, {"sweet_berries", "16"}, {"rabbit_hide", "4"}, {"feather", "16"}, {"ink_sac", "6"},
            {"lapis_lazuli", "10"}, {"glass", "24"}, {"honey_bottle", "3"}, {"name_tag", "1"}, {"slime_ball", "6"}, {"cactus", "12"}};
    /** 어느 세계에서나 만날 수 있는 것. 우두머리는 넣지 않는다. */
    public static final List<String> CREATURES = List.of("axolotl", "bee", "camel", "cat", "dolphin", "fox", "frog", "glow_squid", "goat", "horse",
            "llama", "mooshroom", "ocelot", "panda", "parrot", "polar_bear", "rabbit", "sniffer", "strider", "turtle", "wolf", "enderman", "witch", "ghast");
    public static final List<String> PLACES = List.of("biome/desert", "biome/jungle", "biome/badlands", "biome/savanna", "biome/snowy_plains", "biome/dark_forest",
            "biome/swamp", "biome/mangrove_swamp", "biome/cherry_grove", "biome/flower_forest", "biome/warm_ocean", "biome/ice_spikes", "biome/lush_caves",
            "structure/desert_pyramid", "structure/jungle_pyramid", "structure/shipwreck", "structure/ruined_portal", "structure/pillager_outpost",
            "structure/monument", "structure/igloo", "structure/swamp_hut");

    /** 한 마을이 한꺼번에 바라는 것의 수. 작은 마을은 하나, 마을은 둘, 도시부터는 셋이다. */
    public static int lines(Scale scale) {
        return 1 + Math.min(2, scale.ordinal());
    }

    /**
     * 그 차례에 바라는 것.
     *
     * @param line 한꺼번에 바라는 것 가운데 몇 번째인지. 저마다 다른 사람이 바란다
     */
    public static Want of(long seed, int line, long turn) {
        // 이어지는 시드는 첫 난수가 비슷하므로 큰 수를 곱해 흩는다
        Random random = new Random((seed + line * 1_000_003L + turn * 7919) * 0x9E3779B97F4A7C15L);
        random.nextInt(3);
        int asker = 1 + Math.floorMod(seed + line, 3);
        return switch (Kind.values()[random.nextInt(3)]) {
            case GOODS -> {
                String[] pick = GOODS[random.nextInt(GOODS.length)];
                yield new Want(Kind.GOODS, pick[0], Integer.parseInt(pick[1]), asker);
            }
            case LORE -> new Want(Kind.LORE, CREATURES.get(random.nextInt(CREATURES.size())), 1, asker);
            case PLACE -> new Want(Kind.PLACE, PLACES.get(random.nextInt(PLACES.size())), 1, asker);
        };
    }

    /** 장소가 생물군계인지. 아니면 구조물이다. */
    public boolean biome() {
        return what.startsWith("biome/");
    }

    /** 종류를 뺀 이름. */
    public String name() {
        return what.substring(what.indexOf('/') + 1);
    }
}
