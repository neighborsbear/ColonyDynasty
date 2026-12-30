package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Gift;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** 특산품 아이템. 이름마다 음식, 음료, 무기, 도구, 옷, 악기, 책, 장신구 가운데 하나의 성질을 가진다. */
public final class Wares {
    /** 특산품으로 새로 만드는 아이템의 이름. 여덟 가지 원래 특산품은 Good이 만든다. */
    public static final List<String> NAMES = List.of(
            "honey_cake", "dried_fruit", "smoked_fish", "aged_cheese", "cured_ham", "rice_cake", "chocolate", "pickled_olives", "rye_bread", "berry_jam", "spiced_stew",
            "mead", "coffee", "cider", "amber", "jade", "indigo", "saffron", "cotton_cloth", "damascus_ingot", "lacquer", "incense", "perfume",
            "damascus_sword", "horn_bow", "curved_sword", "hunting_knife", "steel_pickaxe", "felling_axe", "harvest_sickle", "bamboo_rod",
            "fur_hat", "silk_robe", "mail_shirt", "riding_boots", "lute", "reed_flute", "illuminated_book", "star_chart", "tapestry", "pearl_necklace",
            "dragon_tear", "moon_silk", "kings_honey", "singing_shell", "brewed_tea");
    /** 직접 가 보기 전에는 알려 주지 않는 것. */
    private static final Set<String> HIDDEN = Set.of("dragon_tear", "moon_silk", "kings_honey", "singing_shell");
    /** 특산품의 종류. 여덟 가지 원래 특산품도 여기에 든다. */
    private static final Map<String, String> KINDS = new HashMap<>();
    /** 철과 다이아 사이의 등급. 내구는 이 등급이 정한다. */
    private static final Tier DAMASCUS = new Tier() {
        @Override
        public int getUses() {
            return 900;
        }

        @Override
        public float getSpeed() {
            return 7F;
        }

        @Override
        public float getAttackDamageBonus() {
            return 2.5F;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_IRON_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return 14;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(BuiltInRegistries.ITEM.get(Ids.of(ColonyDynasty.MOD_ID, "damascus_ingot")));
        }
    };

    static {
        kinds("food", "honey_cake", "dried_fruit", "smoked_fish", "aged_cheese", "cured_ham", "rice_cake", "chocolate", "pickled_olives", "rye_bread", "berry_jam", "spiced_stew", "kings_honey");
        kinds("drink", "mead", "coffee", "cider", "brewed_tea", "wine");
        kinds("food_material", "spice", "tea");
        kinds("jewel", "amber", "jade", "dragon_tear", "pearl");
        kinds("material", "indigo", "lacquer");
        kinds("scent", "saffron", "incense", "perfume");
        kinds("clothing", "cotton_cloth", "fur_hat", "silk_robe", "moon_silk", "silk", "fur");
        kinds("armor", "mail_shirt", "riding_boots");
        kinds("metal", "damascus_ingot");
        kinds("weapon", "damascus_sword", "horn_bow", "curved_sword", "hunting_knife");
        kinds("tool", "steel_pickaxe", "felling_axe", "harvest_sickle", "bamboo_rod");
        kinds("music", "lute", "reed_flute", "singing_shell");
        kinds("book", "illuminated_book", "star_chart");
        kinds("decoration", "tapestry", "pearl_necklace", "porcelain", "glassware");
    }

    private Wares() {
    }

    /** 쓰면 하는 일. consumes면 한 개를 쓰고, cooldown은 다시 쓰기까지의 틱이다. */
    record Power(boolean consumes, int cooldown, Consumer<ServerPlayer> act) {
    }

    /** 특산품 아이템. power가 없으면 음식이거나 보통 아이템이고, drink면 마시는 동작을 한다. */
    static final class Ware extends Item {
        private final Power power;
        private final boolean drink;

        Ware(Properties props, Power power, boolean drink) {
            super(props);
            this.power = power;
            this.drink = drink;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return drink ? UseAnim.DRINK : super.getUseAnimation(stack);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (power == null) {
                return super.use(level, player, hand);
            }
            ItemStack stack = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(this)) {
                return InteractionResultHolder.fail(stack);
            }
            if (player instanceof ServerPlayer server) {
                power.act().accept(server);
                if (power.consumes() && !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (power.cooldown() > 0) {
                    player.getCooldowns().addCooldown(this, power.cooldown());
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** 아이템 하나를 만든다. 이름은 NAMES나 여덟 가지 원래 특산품의 이름이다. */
    public static Item create(String name) {
        Item.Properties props = new Item.Properties().stacksTo(stack(name));
        if (HIDDEN.contains(name)) {
            props = props.rarity(Rarity.RARE);
        }
        return switch (name) {
            case "honey_cake", "dried_fruit", "rice_cake", "pickled_olives", "berry_jam" -> new Ware(props.food(eat(6, 0.6F, false)), null, false);
            case "smoked_fish", "aged_cheese", "rye_bread" -> new Ware(props.food(eat(7, 0.7F, false)), null, false);
            case "cured_ham" -> new Ware(props.food(eat(8, 0.8F, false)), null, false);
            case "chocolate" -> new Ware(props.food(eat(6, 0.6F, false, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks(10), 0))), null, false);
            case "spiced_stew" -> new Ware(props.food(new FoodProperties.Builder().nutrition(10).saturationModifier(0.9F).usingConvertsTo(Items.BOWL).build()), null, false);
            case "kings_honey" -> new Ware(props.food(eat(8, 0.9F, false,
                    new MobEffectInstance(MobEffects.REGENERATION, ticks(10), 1), new MobEffectInstance(MobEffects.ABSORPTION, ticks(120), 0))), null, false);
            case "coffee" -> new Ware(props.food(eat(6, 0.3F, true, new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks(180), 0))), null, true);
            case "mead" -> new Ware(props.food(eat(6, 0.3F, true, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks(60), 0))), null, true);
            case "cider" -> new Ware(props.food(eat(6, 0.3F, true, new MobEffectInstance(MobEffects.REGENERATION, ticks(8), 0))), null, true);
            case "wine" -> new Ware(props.food(eat(6, 0.3F, true, new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks(60), 0))), null, true);
            case "brewed_tea" -> new Ware(props.food(eat(6, 0.3F, true, new MobEffectInstance(MobEffects.DIG_SPEED, ticks(180), 0))), null, true);
            case "damascus_sword" -> new SwordItem(DAMASCUS, props.attributes(SwordItem.createAttributes(DAMASCUS, 3, -2.4F)));
            case "curved_sword" -> new SwordItem(DAMASCUS, props.attributes(SwordItem.createAttributes(DAMASCUS, 2, -2.0F)));
            case "hunting_knife" -> new SwordItem(DAMASCUS, props.attributes(SwordItem.createAttributes(DAMASCUS, 1, -1.4F)));
            case "horn_bow" -> new BowItem(props.durability(600));
            case "steel_pickaxe" -> new PickaxeItem(DAMASCUS, props.attributes(DiggerItem.createAttributes(DAMASCUS, 1F, -2.8F)));
            case "felling_axe" -> new AxeItem(DAMASCUS, props.attributes(DiggerItem.createAttributes(DAMASCUS, 6F, -3.1F)));
            case "harvest_sickle" -> new HoeItem(DAMASCUS, props.attributes(DiggerItem.createAttributes(DAMASCUS, -2F, -1.0F)));
            case "bamboo_rod" -> new FishingRodItem(props.durability(100));
            case "fur_hat" -> new ArmorItem(ArmorMaterials.LEATHER, ArmorItem.Type.HELMET, props.durability(140));
            case "silk_robe" -> new ArmorItem(ArmorMaterials.LEATHER, ArmorItem.Type.CHESTPLATE, props.durability(200));
            case "mail_shirt" -> new ArmorItem(ArmorMaterials.CHAIN, ArmorItem.Type.CHESTPLATE, props.durability(400));
            case "riding_boots" -> new ArmorItem(ArmorMaterials.LEATHER, ArmorItem.Type.BOOTS, props.durability(200));
            case "lute", "reed_flute" -> new Ware(props, new Power(false, ticks(30), song(new MobEffectInstance(MobEffects.REGENERATION, ticks(5), 0))), false);
            case "singing_shell" -> new Ware(props, new Power(false, ticks(60), song(
                    new MobEffectInstance(MobEffects.LUCK, ticks(120), 0), new MobEffectInstance(MobEffects.WATER_BREATHING, ticks(120), 0))), false);
            case "illuminated_book" -> new Ware(props, new Power(true, 0, player -> {
                player.giveExperiencePoints(30);
                chime(player);
            }), false);
            case "star_chart" -> new Ware(props, new Power(true, 0, self(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks(480), 0))), false);
            case "pearl_necklace" -> new Ware(props, new Power(false, ticks(300), self(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, ticks(60), 0))), false);
            case "dragon_tear" -> new Ware(props, new Power(true, 0, self(
                    new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ticks(120), 1), new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks(120), 0),
                    new MobEffectInstance(MobEffects.REGENERATION, ticks(120), 1))), false);
            case "incense" -> new Ware(props, new Power(true, 0, self(new MobEffectInstance(MobEffects.REGENERATION, ticks(30), 0))), false);
            case "perfume" -> new Ware(props, new Power(true, 0, self(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, ticks(300), 0))), false);
            case "jade" -> new Ware(props, new Power(true, 0, self(new MobEffectInstance(MobEffects.LUCK, ticks(300), 0))), false);
            case "moon_silk" -> new Ware(props, new Power(true, 0, self(
                    new MobEffectInstance(MobEffects.INVISIBILITY, ticks(60), 0), new MobEffectInstance(MobEffects.SLOW_FALLING, ticks(60), 0))), false);
            default -> new Ware(props, null, false);
        };
    }

    /** 특산품의 종류. 특산품이 아니면 null. */
    public static String kind(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals(ColonyDynasty.MOD_ID) ? KINDS.get(id.getPath()) : null;
    }

    /** 직접 가 보기 전에는 알려 주지 않는 것인지. */
    public static boolean hidden(String name) {
        return HIDDEN.contains(name);
    }

    /** 쓰면 효과가 있는지. */
    public static boolean usable(Item item) {
        return item instanceof Ware ware && ware.power != null;
    }

    /** 먹거나 마시거나, 쓰거나, 장비로 쓸 수 있는지. */
    public static boolean useful(Item item) {
        return new ItemStack(item).has(DataComponents.FOOD) || usable(item) || item instanceof TieredItem || item instanceof ArmorItem || item instanceof BowItem || item instanceof FishingRodItem;
    }

    /** 특산품이면 종류와 쓰임을 한두 줄 더한다. */
    public static void describe(ItemStack stack, List<Component> lines) {
        String kind = kind(stack.getItem());
        if (kind == null) {
            return;
        }
        lines.add(Component.translatable("ware.colonydynasty.tip", Component.translatable("ware.colonydynasty." + kind)).withStyle(ChatFormatting.GRAY));
        Gift gift = Gift.of(kind);
        if (gift != null) {
            lines.add(Component.translatable("ware.colonydynasty.liked", Component.translatable("gift.colonydynasty." + gift.key())).withStyle(ChatFormatting.GRAY));
        }
        if (usable(stack.getItem())) {
            lines.add(Component.translatable("ware.colonydynasty.use").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void kinds(String kind, String... names) {
        for (String name : names) {
            KINDS.put(name, kind);
        }
    }

    /** 몇 개씩 쌓이는지. 무기, 도구, 갑옷, 악기, 장신구는 하나씩, 책과 음료는 열여섯 개다. */
    private static int stack(String name) {
        if (List.of("damascus_sword", "horn_bow", "curved_sword", "hunting_knife", "steel_pickaxe", "felling_axe", "harvest_sickle", "bamboo_rod", "fur_hat", "silk_robe", "mail_shirt", "riding_boots",
                "lute", "reed_flute", "singing_shell", "pearl_necklace", "spiced_stew").contains(name)) {
            return 1;
        }
        return List.of("illuminated_book", "star_chart", "mead", "coffee", "cider", "wine", "brewed_tea").contains(name) ? 16 : 64;
    }

    private static int ticks(int seconds) {
        return seconds * 20;
    }

    private static FoodProperties eat(int nutrition, float saturation, boolean always, MobEffectInstance... effects) {
        FoodProperties.Builder food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
        if (always) {
            food.alwaysEdible();
        }
        for (MobEffectInstance effect : effects) {
            food.effect(effect, 1F);
        }
        return food.build();
    }

    private static Consumer<ServerPlayer> self(MobEffectInstance... effects) {
        return player -> {
            for (MobEffectInstance effect : effects) {
                player.addEffect(new MobEffectInstance(effect));
            }
            chime(player);
        };
    }

    /** 반경 8칸 안의 플레이어에게 효과를 주고 음표를 띄운다. */
    private static Consumer<ServerPlayer> song(MobEffectInstance... effects) {
        return player -> {
            ServerLevel level = player.serverLevel();
            for (ServerPlayer one : level.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(8))) {
                for (MobEffectInstance effect : effects) {
                    one.addEffect(new MobEffectInstance(effect));
                }
                level.sendParticles(ParticleTypes.NOTE, one.getX(), one.getY() + 2, one.getZ(), 4, 0.5, 0.3, 0.5, 1);
            }
            chime(player);
        };
    }

    private static void chime(ServerPlayer player) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1F);
    }
}
