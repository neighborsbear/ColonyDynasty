package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Spot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 사람이 지금 어디 있는지. 채팅의 이름을 누르면 그 사람의 자리를 알려 준다. */
public final class Whereabouts {
    private Whereabouts() {
    }

    /** 메시지의 인자 가운데 가계도에 있는 사람의 이름을 누를 수 있게 바꾼다. 스타일과 바깥의 누름 동작은 그대로 둔다. */
    public static Component link(DynastyData data, IColony colony, Component message) {
        return rebuild(message, names(data, colony));
    }

    /** 이름 -> 사람. 이 정착지의 산 사람, 산 사람, 나머지 차례로 고른다. */
    private static Map<String, Person> names(DynastyData data, IColony colony) {
        Map<String, Person> names = new HashMap<>();
        Map<String, Integer> ranks = new HashMap<>();
        for (Person person : data.state.people()) {
            if (person.name == null) {
                continue;
            }
            int rank = !person.alive ? 2 : colony != null && Citizens.key(colony).equals(person.colony) ? 0 : 1;
            if (!ranks.containsKey(person.name) || rank < ranks.get(person.name)) {
                ranks.put(person.name, rank);
                names.put(person.name, person);
            }
        }
        return names;
    }

    private static MutableComponent rebuild(Component message, Map<String, Person> names) {
        MutableComponent out;
        if (message.getContents() instanceof TranslatableContents translatable) {
            Object[] args = translatable.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                args[i] = argument(args[i], names);
            }
            out = MutableComponent.create(new TranslatableContents(translatable.getKey(), translatable.getFallback(), args));
        } else {
            out = MutableComponent.create(message.getContents());
        }
        out.setStyle(message.getStyle());
        for (Component sibling : message.getSiblings()) {
            out.append(rebuild(sibling, names));
        }
        return out;
    }

    private static Object argument(Object arg, Map<String, Person> names) {
        if (arg instanceof String text) {
            if (text.contains(", ")) {
                // 여러 이름을 ", "로 이은 글은 이름마다 따로 바꾼다
                MutableComponent joined = Component.empty();
                boolean any = false;
                String[] parts = text.split(", ", -1);
                for (int i = 0; i < parts.length; i++) {
                    if (i > 0) {
                        joined.append(", ");
                    }
                    Person person = names.get(parts[i]);
                    any |= person != null;
                    joined.append(person == null ? Component.literal(parts[i]) : clickable(person, Component.literal(parts[i])));
                }
                return any ? joined : arg;
            }
            Person person = names.get(text);
            return person == null ? arg : clickable(person, Component.literal(text));
        }
        if (arg instanceof Component text && text.getStyle().getClickEvent() == null) {
            Person person = names.get(text.getString());
            if (person != null && text.getSiblings().isEmpty()) {
                return clickable(person, text);
            }
        }
        return arg;
    }

    /** 누르면 그 사람의 자리를 알려 주는 이름. */
    private static Component clickable(Person person, Component base) {
        return base.copy().withStyle(style -> style
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty where " + person.id))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("gui.colonydynasty.where.tip"))));
    }

    /** 그 사람이 지금 있는 곳을 채팅으로 보낸다. */
    public static void tell(ServerPlayer player, UUID id) {
        MinecraftServer server = player.server;
        DynastyData data = DynastyData.get(server);
        Person person = data.state.person(id);
        if (person == null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.where_unknown", id.toString()));
            return;
        }
        if (!person.alive) {
            Spot grave = grave(server, person);
            if (grave == null) {
                player.sendSystemMessage(Component.translatable("message.colonydynasty.where_dead", person.name));
            } else {
                player.sendSystemMessage(Component.translatable("message.colonydynasty.where_grave", person.name, grave.pos().getX(), grave.pos().getY(), grave.pos().getZ()));
            }
            return;
        }
        Spot at = locate(server, data, person);
        if (at == null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.where_unknown", person.name));
            return;
        }
        BlockPos pos = at.pos();
        String here = player.serverLevel().dimension().location().toString();
        if (here.equals(at.dimension()) && pos.distSqr(player.blockPosition()) >= 8 * 8) {
            int blocks = (int) Math.round(Math.sqrt(pos.distSqr(player.blockPosition())));
            player.sendSystemMessage(Component.translatable("message.colonydynasty.where_near", person.name, pos.getX(), pos.getY(), pos.getZ(),
                    Component.translatable("direction.colonydynasty." + direction(player.blockPosition(), pos)), blocks));
        } else {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.where", person.name, pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    /** 사람이 지금 있는 곳. 찾지 못하면 null. */
    private static Spot locate(MinecraftServer server, DynastyData data, Person person) {
        // 플레이어가 맡은 사람은 접속해 있을 때 플레이어의 자리다
        Map.Entry<UUID, DynastyData.Role> role = data.roleOf(person);
        if (role != null) {
            ServerPlayer played = server.getPlayerList().getPlayer(role.getKey());
            return played == null ? null : new Spot(played.serverLevel().dimension().location().toString(), played.blockPosition());
        }
        // 시민은 엔티티가 있으면 그 자리, 없으면 마지막으로 본 자리다
        IColony colony = colonyOf(person.colony);
        ServerLevel level = colony == null ? null : DynastyService.level(colony);
        ICitizenData citizen = colony == null ? null : Citizens.find(colony, person.id);
        if (citizen != null && level != null) {
            BlockPos pos = citizen.getEntity().map(LivingEntity::blockPosition).orElse(citizen.getLastPosition());
            if (pos != null) {
                return new Spot(level.dimension().location().toString(), pos);
            }
        }
        // 정착지 밖에서 불러와 있는 사람
        for (ServerLevel world : server.getAllLevels()) {
            for (Entity entity : world.getAllEntities()) {
                if (entity instanceof Townsman townsman && person.id.equals(townsman.guise)) {
                    return new Spot(world.dimension().location().toString(), townsman.blockPosition());
                }
            }
        }
        // 정착지 없이 사는 사람은 머무는 곳, 따라다니면 따르는 사람의 자리
        Lodger lodger = Households.lodgerOf(server, person.id);
        if (lodger != null) {
            ServerPlayer keeper = lodger.mode == Lodger.FOLLOW && lodger.keeper != null ? server.getPlayerList().getPlayer(lodger.keeper) : null;
            if (keeper != null) {
                return new Spot(keeper.serverLevel().dimension().location().toString(), keeper.blockPosition());
            }
            Spot spot = lodger.mode == Lodger.WAIT && lodger.wait != null ? lodger.wait : lodger.home;
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    /** 죽은 사람의 무덤 자리. 모르면 null. */
    private static Spot grave(MinecraftServer server, Person person) {
        IColony colony = colonyOf(person.colony);
        ServerLevel level = colony == null || person.grave == null ? null : DynastyService.level(colony);
        return level == null ? null : new Spot(level.dimension().location().toString(), BlockPos.of(person.grave));
    }

    private static IColony colonyOf(String key) {
        if (key == null) {
            return null;
        }
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (Citizens.key(colony).equals(key)) {
                return colony;
            }
        }
        return null;
    }

    /** from에서 to를 본 8방위의 key. 북은 -z다. */
    private static String direction(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        // 북에서 시계 방향으로 세어 45도마다 하나
        int step = (int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0);
        return switch (Math.floorMod(step, 8)) {
            case 0 -> "north";
            case 1 -> "north_east";
            case 2 -> "east";
            case 3 -> "south_east";
            case 4 -> "south";
            case 5 -> "south_west";
            case 6 -> "west";
            default -> "north_west";
        };
    }
}
