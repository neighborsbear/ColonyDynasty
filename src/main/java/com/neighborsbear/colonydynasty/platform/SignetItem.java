package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.world.Seals;
import com.neighborsbear.colonydynasty.world.Signets;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 인장. 집단의 수장이 받는다. 자료는 모두 StackData로 붙인다.
 * 색은 바탕(1층), 맨 위 문양(2층)이다.
 */
public class SignetItem extends Item {
    private static final String KEY = "signet_key";
    private static final String NAME = "signet_name";
    private static final String HEAD = "signet_head";
    /** 가진 사람(Person)의 id. */
    private static final String HOLDER = "signet_holder";
    private static final String ENGRAVING = "signet_engraving";
    private static final String DAY = "signet_day";
    private static final String PAST = "signet_past";
    private static final String SEAL = "signet_seal";
    private static final int WHITE = 0xFFFFFFFF;

    /** 인장 하나의 자료. name은 화면용 글(Net의 JSON)이다. */
    public record Data(String key, String name, String head, UUID holder, int engraving, long day, boolean past, Seal seal) {
    }

    /** 툴팁의 그림. 48칸으로 그린다. */
    public record Tip(Seal seal, boolean past) implements TooltipComponent {
    }

    public SignetItem(Properties properties) {
        super(properties);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof SignetItem;
    }

    public static ItemStack make(Data data) {
        ItemStack stack = new ItemStack(ModItems.signet());
        write(stack, data);
        return stack;
    }

    public static void write(ItemStack stack, Data data) {
        StackData.setText(stack, KEY, data.key());
        StackData.setText(stack, NAME, data.name());
        StackData.setText(stack, HEAD, data.head());
        StackData.setId(stack, HOLDER, data.holder());
        StackData.setInt(stack, ENGRAVING, data.engraving());
        StackData.setLong(stack, DAY, data.day());
        StackData.setFlag(stack, PAST, data.past());
        StackData.setCompound(stack, SEAL, Seals.write(data.seal(), new net.minecraft.nbt.CompoundTag()));
    }

    public static Data read(ItemStack stack) {
        return new Data(StackData.getText(stack, KEY), StackData.getText(stack, NAME), StackData.getText(stack, HEAD),
                StackData.getId(stack, HOLDER), StackData.getInt(stack, ENGRAVING), StackData.getLong(stack, DAY),
                StackData.getFlag(stack, PAST), Seals.read(StackData.getCompound(stack, SEAL)));
    }

    /** 지난 인장으로 적는다. 바뀔 때만 쓴다. */
    public static void markPast(ItemStack stack) {
        if (!StackData.getFlag(stack, PAST)) {
            StackData.setFlag(stack, PAST, true);
        }
    }

    /** 색 칸의 색. 1은 바탕, 2는 맨 위 문양, 나머지는 원래 색이다. */
    public static int tint(ItemStack stack, int index) {
        Seal seal = read(stack).seal();
        if (index == 1) {
            return 0xFF000000 | Seal.rgb(seal.base());
        }
        if (index == 2 && !seal.layers().isEmpty()) {
            return 0xFF000000 | Seal.rgb(seal.layers().get(seal.layers().size() - 1).dye());
        }
        return WHITE;
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = StackData.getText(stack, NAME);
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.colonydynasty.signet.named", Net.read(name));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Data data = read(stack);
        if (!data.name().isEmpty()) {
            tooltip.add(Component.translatable("text.colonydynasty.signet_group", Net.read(data.name())).withStyle(ChatFormatting.GRAY));
        }
        if (!data.head().isEmpty()) {
            tooltip.add(Component.translatable("text.colonydynasty.signet_head", data.head()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("text.colonydynasty.signet_day", data.day()).withStyle(ChatFormatting.GRAY));
        if (data.past()) {
            tooltip.add(Component.translatable("item.colonydynasty.signet.past").withStyle(ChatFormatting.DARK_RED));
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        Data data = read(stack);
        return Optional.of(new Tip(data.seal(), data.past()));
    }

    /** 웅크리고 우클릭하면 인장 꾸미기 화면을 연다. 지난 인장이면 이유를 알린다. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer server && server.isShiftKeyDown()) {
            Data data = read(stack);
            if (data.past()) {
                server.sendSystemMessage(Component.translatable("why.colonydynasty.signet_past").withStyle(ChatFormatting.DARK_RED));
            } else {
                Component refused = Signets.open(server, data.key());
                if (refused != null) {
                    server.sendSystemMessage(refused);
                }
            }
            return InteractionResultHolder.success(stack);
        }
        // 주손의 인장으로 다른 손의 서명한 책을 봉한다
        ItemStack book = player.getOffhandItem();
        if (!level.isClientSide && hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server && book.is(Items.WRITTEN_BOOK)) {
            Component refused = SealedLetterItem.seal(server, stack, book);
            if (refused != null) {
                server.sendSystemMessage(refused);
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }
}
