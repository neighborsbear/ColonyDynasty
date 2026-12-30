package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.client.LetterScreen;
import com.neighborsbear.colonydynasty.core.Seal;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Diplomacy;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.Seals;
import com.neighborsbear.colonydynasty.world.Stories;
import com.neighborsbear.colonydynasty.world.Townsman;
import com.neighborsbear.colonydynasty.world.WorldData;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * 봉한 편지. 서명한 책 한 권을 인장으로 봉한 것이다.
 * 책 전체를 스택째 담고, 보낸 집단과 수장, 무늬, 날을 적는다.
 */
public class SealedLetterItem extends Item {
    private static final String BOOK = "letter_book";
    private static final String SENDER = "letter_sender";
    private static final String HEAD = "letter_head";
    private static final String NAME = "letter_name";
    private static final String SEAL = "letter_seal";
    private static final String DAY = "letter_day";

    public SealedLetterItem(Properties properties) {
        super(properties);
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof SealedLetterItem;
    }

    /** 주손의 인장으로 다른 손의 서명한 책을 봉한다. 봉했으면 null, 못 봉하면 이유를 돌려준다. */
    public static Component seal(ServerPlayer player, ItemStack signet, ItemStack book) {
        SignetItem.Data data = SignetItem.read(signet);
        if (data.past()) {
            return Component.translatable("why.colonydynasty.signet_past").withStyle(ChatFormatting.DARK_RED);
        }
        ItemStack letter = new ItemStack(ModItems.sealedLetter());
        StackData.setCompound(letter, BOOK, StackData.save(player.level().registryAccess(), book.copyWithCount(1)));
        StackData.setText(letter, SENDER, data.key());
        StackData.setText(letter, HEAD, data.head());
        StackData.setText(letter, NAME, data.name());
        StackData.setCompound(letter, SEAL, Seals.write(data.seal(), new CompoundTag()));
        StackData.setLong(letter, DAY, Stories.day(player.server));
        book.shrink(1);
        if (!player.getInventory().add(letter)) {
            player.drop(letter, false);
        }
        return null;
    }

    @Override
    public Component getName(ItemStack stack) {
        String name = StackData.getText(stack, NAME);
        return name.isEmpty() ? super.getName(stack) : Component.translatable("item.colonydynasty.sealed_letter.named", Net.read(name));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String name = StackData.getText(stack, NAME);
        if (!name.isEmpty()) {
            tooltip.add(Component.translatable("text.colonydynasty.letter_sender", Net.read(name)).withStyle(ChatFormatting.GRAY));
        }
        String head = StackData.getText(stack, HEAD);
        if (!head.isEmpty()) {
            tooltip.add(Component.translatable("gui.colonydynasty.seal.head", head).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("text.colonydynasty.signet_day", StackData.getLong(stack, DAY)).withStyle(ChatFormatting.GRAY));
    }

    /** 무늬 그림은 인장과 같은 것을 쓴다. */
    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(new SignetItem.Tip(Seals.read(StackData.getCompound(stack, SEAL)), false));
    }

    /** 밀랍 칸(1층)은 봉한 인장의 바탕색이다. */
    public static int tint(ItemStack letter, int index) {
        if (index != 1) {
            return 0xFFFFFFFF;
        }
        return 0xFF000000 | Seal.rgb(Seals.read(StackData.getCompound(letter, SEAL)).base());
    }

    /** 담긴 책을 꺼낸다. */
    public static ItemStack book(ItemStack letter, net.minecraft.core.RegistryAccess registries) {
        return StackData.load(registries, StackData.getCompound(letter, BOOK));
    }

    /** 우클릭하면 담긴 책을 연다. 화면은 클라이언트에서 열고, 자료는 스택에 있다. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            LetterScreen.open(book(stack, level.registryAccess()));
        }
        return InteractionResultHolder.success(stack);
    }

    /** 이웃의 영주에게 쓰면 사절을 보낸 것과 같다. 아직 때가 아니면 편지는 줄지 않는다. */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(player instanceof ServerPlayer server) || !(target instanceof Townsman townsman) || townsman.slot != 0 || townsman.land == null) {
            return InteractionResult.PASS;
        }
        var land = WorldData.get(server.server).lands.get(townsman.land);
        if (land == null || land.owner != null && land.owner.equals(server.getUUID())) {
            return InteractionResult.PASS;
        }
        DynastyService.Result result = Diplomacy.envoyBy(server, land);
        server.sendSystemMessage(result.message());
        if (!result.success()) {
            return InteractionResult.FAIL;
        }
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
