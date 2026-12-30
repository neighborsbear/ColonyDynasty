package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.client.TreatyScreen;
import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.world.Signets;
import com.neighborsbear.colonydynasty.world.Stories;
import com.neighborsbear.colonydynasty.world.Treaties;
import com.neighborsbear.colonydynasty.world.Seals;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** 조약서. 두 집단의 무늬와 이름을 그때 것으로 붙여 둔다. 자료는 모두 StackData로 붙인다. */
public class TreatyItem extends Item {
    private static final String ID = "treaty_id";
    private static final String KIND = "treaty_kind";
    private static final String DAY = "treaty_day";
    private static final String KEY_A = "treaty_key_a";
    private static final String KEY_B = "treaty_key_b";
    private static final String NAME_A = "treaty_name_a";
    private static final String NAME_B = "treaty_name_b";
    private static final String HEAD_A = "treaty_head_a";
    private static final String HEAD_B = "treaty_head_b";
    private static final String SEAL_A = "treaty_seal_a";
    private static final String SEAL_B = "treaty_seal_b";
    private static final String BROKEN = "treaty_broken";

    /** 조약서 한 장의 자료. name은 화면용 글(Net의 JSON)이다. */
    public record Data(UUID id, Treaties.Kind kind, long day, String keyA, String keyB, String nameA, String nameB,
                       String headA, String headB, Seal sealA, Seal sealB, boolean broken) {
    }

    public TreatyItem(Properties properties) {
        super(properties);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof TreatyItem;
    }

    /** 맺은 때의 두 집단을 적은 조약서를 만든다. */
    public static ItemStack make(MinecraftServer server, UUID id, Treaties.Kind kind, String keyA, String keyB) {
        ItemStack stack = new ItemStack(ModItems.treaty());
        write(stack, new Data(id, kind, Stories.day(server), keyA, keyB,
                Net.write(Signets.name(server, keyA)), Net.write(Signets.name(server, keyB)),
                headName(server, keyA), headName(server, keyB), Signets.seal(server, keyA), Signets.seal(server, keyB), false));
        return stack;
    }

    private static String headName(MinecraftServer server, String key) {
        return Signets.headName(server, key);
    }

    public static void write(ItemStack stack, Data data) {
        StackData.setText(stack, ID, data.id().toString());
        StackData.setText(stack, KIND, data.kind().name());
        StackData.setLong(stack, DAY, data.day());
        StackData.setText(stack, KEY_A, data.keyA());
        StackData.setText(stack, KEY_B, data.keyB());
        StackData.setText(stack, NAME_A, data.nameA());
        StackData.setText(stack, NAME_B, data.nameB());
        StackData.setText(stack, HEAD_A, data.headA());
        StackData.setText(stack, HEAD_B, data.headB());
        StackData.setCompound(stack, SEAL_A, Seals.write(data.sealA(), new net.minecraft.nbt.CompoundTag()));
        StackData.setCompound(stack, SEAL_B, Seals.write(data.sealB(), new net.minecraft.nbt.CompoundTag()));
        StackData.setFlag(stack, BROKEN, data.broken());
    }

    public static Data read(ItemStack stack) {
        String id = StackData.getText(stack, ID);
        String kind = StackData.getText(stack, KIND);
        return new Data(id.isEmpty() ? null : UUID.fromString(id), kind.isEmpty() ? Treaties.Kind.ALLY : Treaties.Kind.valueOf(kind),
                StackData.getLong(stack, DAY), StackData.getText(stack, KEY_A), StackData.getText(stack, KEY_B),
                StackData.getText(stack, NAME_A), StackData.getText(stack, NAME_B),
                StackData.getText(stack, HEAD_A), StackData.getText(stack, HEAD_B),
                Seals.read(StackData.getCompound(stack, SEAL_A)), Seals.read(StackData.getCompound(stack, SEAL_B)),
                StackData.getFlag(stack, BROKEN));
    }

    @Override
    public Component getName(ItemStack stack) {
        Data data = read(stack);
        if (data.id() == null) {
            return super.getName(stack);
        }
        return Component.translatable("item.colonydynasty.treaty.named", Net.read(data.nameA()), Net.read(data.nameB()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Data data = read(stack);
        if (data.id() == null) {
            return;
        }
        tooltip.add(Component.translatable("treaty.colonydynasty." + data.kind().name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("text.colonydynasty.signet_day", data.day()).withStyle(ChatFormatting.GRAY));
        if (data.broken()) {
            tooltip.add(Component.translatable("item.colonydynasty.treaty.broken").withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** 깨진 조약서로 적는다. */
    public static void markBroken(ItemStack stack) {
        if (!StackData.getFlag(stack, BROKEN)) {
            StackData.setFlag(stack, BROKEN, true);
        }
    }

    /** 우클릭하면 조약서 화면을 연다. 화면은 클라이언트에서 열고, 자료는 스택에 있다. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            TreatyScreen.open(stack);
        }
        return InteractionResultHolder.success(stack);
    }
}
