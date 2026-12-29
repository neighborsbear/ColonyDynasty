package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.core.Trait;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Set;

/** 수명이 있는 플레이어의 몸. 맡은 사람의 재능이 능력치가 된다. */
public final class Body {
    private Body() {
    }

    /** person이 null이면 재능의 보정을 없앤다. trained는 몸을 단련한 정도(0~1)다. */
    public static void apply(ServerPlayer player, Person person, double trained) {
        double might = strength(person, Aptitude.MIGHT) + trained;
        double finesse = strength(person, Aptitude.FINESSE);
        set(player, Attributes.MAX_HEALTH, "health", Math.round(might * 5) * 2, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_DAMAGE, "damage", might * 2, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, "speed", finesse * 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.ATTACK_SPEED, "attack_speed", finesse * 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.LUCK, "luck", strength(person, Aptitude.WIT) * 2, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /** 타고난 특성과 성격이 몸에 나타난다. 플레이어와 시민이 같이 쓴다. personality가 null이면 성격은 보지 않는다. */
    public static void nature(LivingEntity entity, Set<Trait> traits, Personality personality) {
        boolean night = !entity.level().isDay();
        boolean rain = entity.level().isRaining();
        int sturdy = traits.contains(Trait.TOUGH) == traits.contains(Trait.WEAK) ? 0 : traits.contains(Trait.TOUGH) ? 1 : -1;
        set(entity, Attributes.MAX_HEALTH, "trait_health", 6 * sturdy, AttributeModifier.Operation.ADD_VALUE);
        set(entity, Attributes.ATTACK_DAMAGE, "trait_damage", sturdy - (traits.contains(Trait.COWARD) ? 1 : 0), AttributeModifier.Operation.ADD_VALUE);
        set(entity, Attributes.MOVEMENT_SPEED, "trait_speed", (traits.contains(Trait.ATHLETIC) ? 0.12 : 0) + (traits.contains(Trait.DILIGENT) ? 0.04 : 0) - (traits.contains(Trait.LAZY) ? 0.06 : 0)
                + (traits.contains(Trait.NIGHT_OWL) ? night ? 0.1 : -0.05 : 0) + (rain && traits.contains(Trait.RAIN_LOVER) ? 0.08 : 0) - (personality == Personality.RELAXED ? 0.08 : 0), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(entity, Attributes.KNOCKBACK_RESISTANCE, "trait_steady", traits.contains(Trait.STEADFAST) ? 0.3 : 0, AttributeModifier.Operation.ADD_VALUE);
        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    /** 재능 50이 0, 100이 1이다. */
    private static double strength(Person person, Aptitude aptitude) {
        return person == null ? 0 : (person.effective(aptitude) - 50) / 50.0;
    }

    private static void set(LivingEntity player, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        ResourceLocation id = Ids.of("colonydynasty", name);
        instance.removeModifier(id);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    public static void title(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new ClientboundSetTitleTextPacket(title));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
    }
}
