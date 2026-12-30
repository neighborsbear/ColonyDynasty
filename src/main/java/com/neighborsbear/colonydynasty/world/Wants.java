package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.sounds.EventType;
import com.neighborsbear.colonydynasty.compat.FieldGuide;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.core.Want;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 이웃 마을 사람들이 바라는 물품, 정보, 장소. 기한도 불이익도 없다. */
public final class Wants {
    /** 이 틱마다 알아 왔는지, 다녀왔는지 살핀다. */
    public static final int INTERVAL = 20;
    /** 마을에서 이보다 가까운 곳은 다녀온 것으로 치지 않는다. */
    private static final int AWAY = 300;
    /** 망원경으로 알아볼 수 있는 거리. */
    private static final int SIGHT = 64;

    private Wants() {
    }

    /** 이 이웃이 지금 바라는 것 하나와 그에 대한 약속. */
    record Post(int line, Want want, Relation.Favor favor) {
    }

    /** 이 이웃이 지금 바라는 것. 한꺼번에 여러 가지일 수 있다. */
    static List<Post> of(ServerPlayer player, Land land) {
        List<Post> posts = new ArrayList<>();
        Relation relation = land.relation(player.getUUID());
        if (land.ruined || relation.hostile()) {
            return posts;
        }
        long today = Stories.day(player.server);
        int lines = Want.lines(land.scale);
        for (int line = 0; line < Math.max(lines, relation.favors.size()); line++) {
            Relation.Favor favor = relation.favor(line);
            long turn = favor.wanting(today);
            // 마을이 작아져도 이미 맡은 것은 남는다
            if (turn >= 0 && (line < lines || favor.taken())) {
                posts.add(new Post(line, Want.of(land.seed, line, turn), favor));
            }
        }
        return posts;
    }

    /** @param board 길드의 게시판에서 보고 있는지. 그러면 먼 마을의 부탁도 맡을 수 있다 */
    static List<Act> acts(ServerPlayer player, Land land, Post post, boolean board) {
        List<Act> acts = new ArrayList<>();
        Want want = post.want;
        boolean near = Residents.near(player, land);
        if (!post.favor.taken()) {
            acts.add(Act.of("wish", Act.need(near || board, "far"), Money.at(player.server, land).text(Money.emeralds(want.kind().emeralds))));
        } else {
            acts.add(Act.of("wish_grant", !near ? Act.why("far") : Act.need(done(player, post), "wish_" + want.kind().key()), Money.at(player.server, land).text(Money.emeralds(want.kind().emeralds))));
            acts.add(Act.of("wish_drop", null));
        }
        return acts;
    }

    static Result act(ServerPlayer player, Land land, int line, String act) {
        Relation relation = land.relation(player.getUUID());
        long today = Stories.day(player.server);
        Post post = of(player, land).stream().filter(p -> p.line == line).findFirst().orElse(null);
        if (post == null) {
            return Result.fail("not_now");
        }
        Want want = post.want;
        Relation.Favor favor = post.favor;
        WorldData.get(player.server).setDirty();
        switch (act) {
            case "wish" -> {
                favor.turn = favor.wanting(today);
                favor.seen = false;
                return Result.ok("wish");
            }
            case "wish_grant" -> {
                Residence.Place called = Guilds.called(player, land);
                if (want.kind() == Want.Kind.GOODS) {
                    Residents.take(player, item(want), want.count());
                }
                favor.close(today);
                relation.change(want.kind().opinion);
                relation.remember(Relation.Memory.HELPED);
                land.help();
                Money.give(player, Money.emeralds(want.kind().emeralds), Money.at(player.server, land));
                // 부탁을 들어준 사람의 호감도가 오르고, 눈앞의 그 사람은 기뻐한다
                DynastyData dynasty = DynastyData.get(player.server);
                int opinion = 2 * want.kind().opinion;
                SocialService.bond(dynasty, SocialService.personOf(dynasty, player), Lands.meet(player.server, land, want.asker())).change(opinion, "reason.colonydynasty.want");
                dynasty.setDirty();
                Villages.folk(land).stream().filter(t -> t.slot == want.asker()).findFirst().ifPresent(t -> t.speak(EventType.HAPPY));
                Residence home = Residents.home(player);
                if (home != null && home.land.equals(land.id)) {
                    home.standing += 4;
                }
                Guilds.deed(player, land, called);
                String asker = Villages.nameOf(player.server, land, want.asker());
                if (want.kind() == Want.Kind.LORE) {
                    // 이야기에는 이야기로 답한다
                    player.sendSystemMessage(Component.translatable("rumor.colonydynasty.said", asker, Rumors.pick(player, new Random())).withStyle(ChatFormatting.AQUA));
                }
                return Result.ok("wish_granted", asker, Money.at(player.server, land).text(Money.emeralds(want.kind().emeralds)), String.format("%+d", opinion));
            }
            default -> {
                favor.close(today);
                return Result.ok("wish_dropped");
            }
        }
    }

    private static boolean done(ServerPlayer player, Post post) {
        Want want = post.want;
        return switch (want.kind()) {
            case GOODS -> Residents.held(player, item(want)) >= want.count();
            // 도감에 이미 적혀 있으면 그대로 이야기해 줄 수 있다
            case LORE -> post.favor.seen || FieldGuide.knows(player, creature(want));
            case PLACE -> post.favor.seen;
        };
    }

    /** 바라는 것을 적은 글. */
    static Component text(ServerPlayer player, Land land, Post post) {
        Want want = post.want;
        String asker = Villages.nameOf(player.server, land, want.asker());
        Component what = switch (want.kind()) {
            case GOODS -> item(want).getDescription();
            case LORE -> BuiltInRegistries.ENTITY_TYPE.get(creature(want)).getDescription();
            case PLACE -> Component.translatable(want.biome() ? "biome.minecraft." + want.name() : "place_name.colonydynasty." + want.name());
        };
        String key = "wish.colonydynasty." + want.kind().key() + (post.favor.taken() && want.kind() != Want.Kind.GOODS && done(player, post) ? "_done" : "");
        return Component.translatable(key, asker, what, want.count(), Math.min(want.count(), want.kind() == Want.Kind.GOODS ? Residents.held(player, item(want)) : 0));
    }

    private static Item item(Want want) {
        return BuiltInRegistries.ITEM.get(Ids.of("minecraft", want.name()));
    }

    private static ResourceLocation creature(Want want) {
        return Ids.of("minecraft", want.name());
    }

    // ---- 보고 듣기 ----

    /** INTERVAL마다 부른다. 들어주기로 한 것이 있는 플레이어만 살핀다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Secrets.look(player);
            for (Land land : data.lands.values()) {
                Relation relation = land.relations.get(player.getUUID());
                if (relation != null) {
                    for (int line = 0; line < relation.favors.size(); line++) {
                        look(player, land, line);
                    }
                }
            }
        }
    }

    /** 지금 보고 있거나 서 있는 곳이 바라던 것인지. */
    public static void look(ServerPlayer player, Land land, int line) {
        Relation.Favor favor = land.relation(player.getUUID()).favor(line);
        if (!favor.taken() || favor.seen) {
            return;
        }
        Want want = Want.of(land.seed, line, favor.turn);
        boolean seen = want.kind() == Want.Kind.LORE ? player.isScoping() && creature(want).equals(watched(player))
                : want.kind() == Want.Kind.PLACE && stands(player, want) && land.distance(player.getX(), player.getZ()) > AWAY;
        if (seen) {
            favor.seen = true;
            WorldData.get(player.server).setDirty();
            player.sendSystemMessage(Component.translatable("message.colonydynasty.wish_seen", land.name).withStyle(ChatFormatting.GOLD));
        }
    }

    /** 망원경 끝에 있는 동물. */
    private static ResourceLocation watched(ServerPlayer player) {
        Entity entity = scoped(player);
        return entity == null ? null : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
    }

    static Entity scoped(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = player.getViewVector(1).scale(SIGHT);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach), player.getBoundingBox().expandTowards(reach).inflate(1),
                e -> e.isAlive() && !e.isSpectator() && player.hasLineOfSight(e), SIGHT * SIGHT);
        return hit == null ? null : hit.getEntity();
    }

    private static boolean stands(ServerPlayer player, Want want) {
        ServerLevel level = player.serverLevel();
        if (want.biome()) {
            return level.getBiome(player.blockPosition()).is(Ids.of("minecraft", want.name()));
        }
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        // 난파선이나 무너진 차원문은 지형마다 이름이 조금씩 다르다
        return level.structureManager().getAllStructuresAt(player.blockPosition()).keySet().stream().map(registry::getKey)
                .anyMatch(id -> id != null && id.getPath().startsWith(want.name()));
    }
}
