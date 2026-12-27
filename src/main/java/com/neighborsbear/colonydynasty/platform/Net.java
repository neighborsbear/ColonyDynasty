package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.client.ClientViews;
import com.neighborsbear.colonydynasty.world.Views;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** 클라이언트와 서버가 주고받는 패킷. 종류는 하나뿐이고 내용은 NBT의 "type"으로 나눈다. 버전마다 이 파일만 다르다. */
public final class Net {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(ColonyDynasty.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private record Packet(CompoundTag tag) {
        void write(FriendlyByteBuf buffer) {
            buffer.writeNbt(tag);
        }

        static Packet read(FriendlyByteBuf buffer) {
            return new Packet(buffer.readNbt());
        }

        void handle(Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> {
                if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                    Views.receive(context.getSender(), tag);
                } else {
                    ClientViews.receive(tag);
                }
            });
            context.setPacketHandled(true);
        }
    }

    private Net() {
    }

    static void register() {
        CHANNEL.registerMessage(0, Packet.class, Packet::write, Packet::read, Packet::handle);
    }

    public static void toPlayer(ServerPlayer player, CompoundTag tag) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Packet(tag));
    }

    public static void toServer(CompoundTag tag) {
        CHANNEL.sendToServer(new Packet(tag));
    }

    public static String write(Component text) {
        return Component.Serializer.toJson(text);
    }

    public static Component read(String json) {
        Component text = Component.Serializer.fromJson(json);
        return text == null ? Component.empty() : text;
    }
}
