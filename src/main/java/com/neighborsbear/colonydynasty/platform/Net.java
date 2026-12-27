package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.world.Views;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 클라이언트와 서버가 주고받는 패킷. 종류는 하나뿐이고 내용은 NBT의 "type"으로 나눈다. 버전마다 이 파일만 다르다. */
public final class Net {
    private record Packet(CompoundTag tag) implements CustomPacketPayload {
        static final Type<Packet> TYPE = new Type<>(Ids.of(ColonyDynasty.MOD_ID, "main"));
        static final StreamCodec<FriendlyByteBuf, Packet> CODEC = StreamCodec.composite(ByteBufCodecs.TRUSTED_COMPOUND_TAG, Packet::tag, Packet::new);

        @Override
        public Type<Packet> type() {
            return TYPE;
        }

        void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    Views.receive(player, tag);
                } else {
                    ClientViews.receive(tag);
                }
            });
        }
    }

    private Net() {
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(Packet.TYPE, Packet.CODEC, Packet::handle);
    }

    public static void toPlayer(ServerPlayer player, CompoundTag tag) {
        PacketDistributor.sendToPlayer(player, new Packet(tag));
    }

    public static void toServer(CompoundTag tag) {
        PacketDistributor.sendToServer(new Packet(tag));
    }

    public static String write(Component text) {
        return Component.Serializer.toJson(text, RegistryAccess.EMPTY);
    }

    public static Component read(String json) {
        Component text = Component.Serializer.fromJson(json, RegistryAccess.EMPTY);
        return text == null ? Component.empty() : text;
    }
}
