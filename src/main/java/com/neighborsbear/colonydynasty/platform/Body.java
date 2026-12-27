package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Person;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 수명이 있는 플레이어의 몸. 맡은 사람의 재능이 능력치가 된다. */
public final class Body {
    private Body() {
    }

    /** person이 null이면 보정을 없앤다. */
    public static void apply(ServerPlayer player, Person person) {
        double might = strength(person, Aptitude.MIGHT);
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

    /** 재능 50이 0, 100이 1이다. */
    private static double strength(Person person, Aptitude aptitude) {
        return person == null ? 0 : (person.genome.effective(aptitude) - 50) / 50.0;
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {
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
