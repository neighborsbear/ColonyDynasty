package com.neighborsbear.colonydynasty.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.neighborsbear.colonydynasty.core.Scale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 배 상인이 파는 배와 부속. 다른 모드의 클래스를 부르지 않고 아이템 등록부에서 이름으로만 찾는다. 없는 이름은 건너뛴다. */
public final class ShipMod {
    /** Small Ships의 이름 공간. */
    static final String SMALL_SHIPS = "smallships";
    /** Not So Small Ships의 이름 공간. */
    static final String NOT_SO_SMALL = "shipwright";

    /** 배의 이름과 값(금괴). */
    private static final Map<String, Integer> VALUE = Map.ofEntries(
            Map.entry("rowboat", 4), Map.entry("cog", 16), Map.entry("drakkar", 18), Map.entry("dhow", 20),
            Map.entry("galley", 26), Map.entry("brigg", 36), Map.entry("caravel", 40), Map.entry("war_galley", 48),
            Map.entry("galleon", 70), Map.entry("treasure_ship", 140), Map.entry("ship_of_the_line", 160));

    /** 부속 하나: 아이템 이름, 값(금괴), 한 번에 파는 수. */
    record Part(String id, int gold, int count) {
    }

    /** 도시부터 파는 부속. */
    private static final List<Part> PARTS = List.of(
            new Part(SMALL_SHIPS + ":sail", 1, 1), new Part(SMALL_SHIPS + ":cannon", 8, 1), new Part(SMALL_SHIPS + ":cannon_ball", 2, 4),
            new Part(SMALL_SHIPS + ":cotton_sails", 6, 1), new Part(SMALL_SHIPS + ":copper_plating", 6, 1), new Part(SMALL_SHIPS + ":iron_scantlings", 6, 1),
            new Part(NOT_SO_SMALL + ":anchor", 4, 1), new Part(NOT_SO_SMALL + ":icebreaker_bow", 8, 1));

    private ShipMod() {
    }

    /** 이 규모와 기후에서 파는 배의 이름. 규모가 커질수록 배가 더해진다. */
    public static List<String> boats(Scale scale, boolean cold) {
        List<String> boats = new ArrayList<>(List.of("rowboat", "cog"));
        if (scale.compareTo(Scale.TOWN) >= 0) {
            boats.add(cold ? "drakkar" : "dhow");
        }
        if (scale.compareTo(Scale.CITY) >= 0) {
            boats.addAll(List.of("galley", "brigg", "caravel"));
        }
        if (scale.compareTo(Scale.REALM) >= 0) {
            boats.addAll(List.of("war_galley", "galleon"));
        }
        if (scale.compareTo(Scale.EMPIRE) >= 0) {
            boats.addAll(List.of("treasure_ship", "ship_of_the_line"));
        }
        return boats;
    }

    /** 마을의 양식에 맞는 나무. 맞는 나무가 없으면 오크다. */
    public static String wood(String style) {
        return switch (style) {
            case "Medieval Birch" -> "birch";
            case "Medieval Dark Oak" -> "dark_oak";
            case "Medieval Spruce", "Nordic Spruce" -> "spruce";
            case "Urban Savanna", "Desert Oasis" -> "acacia";
            default -> "oak";
        };
    }

    /** 등록부에 있는 아이템. 없으면 null이다. */
    public static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key != null && BuiltInRegistries.ITEM.containsKey(key) ? BuiltInRegistries.ITEM.get(key) : null;
    }

    /** 나무와 배의 이름으로 찾는 배. Small Ships를 먼저 보고, 나무가 없으면 오크를 쓴다. 둘 다 없으면 null이다. */
    public static Item boat(String wood, String boat) {
        for (String name : List.of(wood, "oak")) {
            for (String space : List.of(SMALL_SHIPS, NOT_SO_SMALL)) {
                Item found = item(space + ":" + name + "_" + boat);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** 배 모드가 있어서 배를 살 수 있는지. */
    public static boolean present() {
        return VALUE.keySet().stream().anyMatch(boat -> boat(wood("Medieval Oak"), boat) != null);
    }

    /** 배 상인이 오늘 내놓는 물건. 배가 하나도 없으면(모드 없음) 바닐라 배와 상자 배, 낚싯대를 판다. */
    public static List<Market.Deal> wares(Money.Tender tender, Scale scale, boolean cold, String style) {
        List<Market.Deal> deals = new ArrayList<>();
        for (String boat : boats(scale, cold)) {
            Item item = boat(wood(style), boat);
            if (item != null) {
                deals.add(deal(tender, new ItemStack(item), VALUE.get(boat), boat.equals("rowboat") ? 2 : 1));
            }
        }
        if (deals.isEmpty()) {
            deals.add(deal(tender, new ItemStack(Items.OAK_BOAT), 2, 2));
            deals.add(deal(tender, new ItemStack(Items.OAK_CHEST_BOAT), 4, 1));
            deals.add(deal(tender, new ItemStack(Items.FISHING_ROD), 1, 1));
            return deals;
        }
        if (scale.compareTo(Scale.CITY) >= 0) {
            for (Part part : PARTS) {
                Item item = item(part.id());
                if (item != null) {
                    deals.add(deal(tender, new ItemStack(item, part.count()), part.gold(), 1));
                }
            }
        }
        return deals;
    }

    /** 금괴 값으로 파는 거래 하나. 값은 다른 상인과 같이 화폐로 받는다. */
    private static Market.Deal deal(Money.Tender tender, ItemStack stack, int gold, int uses) {
        return new Market.Deal(List.of(), tender.money().charge((long) gold * Money.GOLD), stack, 0, -2, uses);
    }
}
