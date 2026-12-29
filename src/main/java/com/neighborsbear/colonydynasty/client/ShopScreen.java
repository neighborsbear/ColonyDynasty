package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.platform.StackData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 이웃 사람과의 거래. 왼쪽은 살 수 있는 물건, 오른쪽은 사 주는 물건이다. */
public final class ShopScreen extends BaseScreen {
    private static final int EDGE = 20;
    private static final int GAP = 8;
    private static final int COLUMN = (Parchment.WIDTH - 2 * EDGE - GAP) / 2;
    private static final int LIST = 52;
    private static final int ROW = 24;
    private static final int ROWS = 7;
    private static final int PRESS = 34;
    private static final int ALL = 64;

    private record Item(ItemStack stack, long have) {
    }

    private record Deal(int index, List<Item> wants, long price, ItemStack gives, long pays, int far, int left, boolean can) {
        /** 줄의 맨 앞에 그릴 물건. */
        ItemStack face() {
            return gives.isEmpty() ? wants.get(0).stack : gives;
        }
    }

    private CompoundTag view;
    /** 0은 살 수 있는 것, 1은 사 주는 것. */
    private final List<List<Deal>> columns = List.of(new ArrayList<>(), new ArrayList<>());
    /** 이곳에서 값을 적는 돈. */
    private final List<Parchment.Unit> units = new ArrayList<>();
    private final int[] scroll = new int[2];
    private int left;
    private int top;
    private double pointer;

    ShopScreen(CompoundTag view) {
        super(Component.translatable("gui.colonydynasty.shop"));
        update(view);
    }

    void update(CompoundTag tag) {
        view = tag;
        columns.forEach(List::clear);
        units.clear();
        for (Tag unit : tag.getList("units", Tag.TAG_COMPOUND)) {
            units.add(new Parchment.Unit(stack((CompoundTag) unit), ((CompoundTag) unit).getLong("value")));
        }
        ListTag list = tag.getList("deals", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag each = list.getCompound(i);
            List<Item> wants = new ArrayList<>();
            for (Tag want : each.getList("wants", Tag.TAG_COMPOUND)) {
                wants.add(new Item(stack((CompoundTag) want), ((CompoundTag) want).getLong("have")));
            }
            ItemStack gives = each.contains("gives") ? stack(each.getCompound("gives")) : ItemStack.EMPTY;
            if (!gives.isEmpty() || !wants.isEmpty()) {
                columns.get(gives.isEmpty() ? 1 : 0).add(new Deal(i, wants, each.getLong("price"), gives, each.getLong("pays"), each.getInt("far"), each.getInt("left"), each.getBoolean("can")));
            }
        }
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    static ItemStack stack(CompoundTag tag) {
        return StackData.load(Minecraft.getInstance().level.registryAccess(), tag.getCompound("stack"));
    }

    private int x(int column) {
        return left + EDGE + column * (COLUMN + GAP);
    }

    private int y(int row) {
        return top + LIST + row * ROW;
    }

    @Override
    protected void init() {
        left = (width - Parchment.WIDTH) / 2;
        top = Math.max(-4, (height - Parchment.HEIGHT) / 2);
        for (int column = 0; column < 2; column++) {
            List<Deal> deals = columns.get(column);
            scroll[column] = Math.max(0, Math.min(scroll[column], deals.size() - ROWS));
            for (int row = 0; row < Math.min(ROWS, deals.size()); row++) {
                Deal deal = deals.get(row + scroll[column]);
                Button button = addRenderableWidget(new Parchment.Tab(x(column) + COLUMN - PRESS, y(row) + 3, PRESS, 16,
                        Component.translatable("gui.colonydynasty.shop." + (column == 0 ? "buy" : "sell")), pressed -> trade(deal)));
                button.active = deal.can;
            }
        }
    }

    private void trade(Deal deal) {
        CompoundTag tag = ClientViews.message("shop");
        tag.putInt("entity", view.getInt("entity"));
        tag.putLong("day", view.getLong("day"));
        tag.putInt("deal", deal.index);
        tag.putInt("count", hasShiftDown() ? ALL : 1);
        Net.toServer(tag);
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        pointer = mouseX;
        Parchment.sheet(g, left, top);
        int right = left + Parchment.WIDTH - EDGE;
        long purse = view.getLong("purse");
        int wide = Parchment.moneyWidth(font, units, purse);
        g.drawString(font, Parchment.clip(font, Net.read(view.getString("title")), right - left - EDGE - wide - 10), left + EDGE, top + 16, Parchment.INK, false);
        Parchment.money(g, font, units, purse, right - wide + 4, top + 16, Parchment.INK);
        Component hint = view.contains("said") ? Net.read(view.getString("said")) : Component.translatable("gui.colonydynasty.shop.hint");
        g.drawString(font, hint, right - font.width(hint), top + 27, Parchment.SOFT, false);
        Component place = Component.literal(view.getString("place") + "  ").append(Net.read(view.getString("money")));
        g.drawString(font, Parchment.clip(font, place, right - left - EDGE - font.width(hint) - 8), left + EDGE, top + 27, Parchment.SOFT, false);
        for (int column = 0; column < 2; column++) {
            List<Deal> deals = columns.get(column);
            MutableComponent name = Component.translatable("gui.colonydynasty.shop.column_" + column);
            if (deals.size() > ROWS) {
                name.append("  " + (scroll[column] + 1) + "-" + Math.min(deals.size(), scroll[column] + ROWS) + " / " + deals.size());
            }
            g.drawString(font, name, x(column), top + 40, Parchment.SOFT, false);
            Parchment.line(g, x(column), top + LIST - 2, COLUMN);
            if (deals.isEmpty()) {
                g.drawString(font, Component.translatable("gui.colonydynasty.shop.none"), x(column), y(0) + 6, Parchment.SOFT, false);
            }
            for (int row = 0; row < Math.min(ROWS, deals.size()); row++) {
                row(g, deals.get(row + scroll[column]), x(column), y(row));
            }
        }
        Parchment.column(g, left + EDGE + COLUMN + GAP / 2 - 1, top + 40, ROWS * ROW + 10);
    }

    private void row(GuiGraphics g, Deal deal, int x, int y) {
        ItemStack face = deal.face();
        g.renderItem(face, x, y + 3);
        g.renderItemDecorations(font, face, x, y + 3);
        int room = COLUMN - PRESS - 24;
        g.drawString(font, Parchment.clip(font, face.getHoverName(), room), x + 20, y + 2, deal.left > 0 ? Parchment.INK : Parchment.SOFT, false);
        int at = x + 20;
        long money = deal.gives.isEmpty() ? deal.pays : deal.price;
        if (money > 0) {
            boolean poor = !deal.gives.isEmpty() && !deal.can && view.getLong("purse") < money;
            at += Parchment.money(g, font, units, money, at, y + 13, poor ? Parchment.RED : Parchment.INK);
        }
        // 돈 말고도 내야 하는 물건, 또는 파는 쪽이면 함께 내는 물건
        for (Item want : deal.wants) {
            if (want.stack != face) {
                Parchment.small(g, want.stack, at, y + 12);
                String count = String.valueOf(want.stack.getCount());
                g.drawString(font, count, at + 11, y + 13, want.have < want.stack.getCount() ? Parchment.RED : Parchment.INK, false);
                at += 15 + font.width(count);
            }
        }
        if (deal.gives.isEmpty()) {
            g.drawString(font, Component.translatable("gui.colonydynasty.shop.have", deal.wants.get(0).have), at + 2, y + 13, Parchment.SOFT, false);
        }
        Parchment.line(g, x, y + ROW - 2, COLUMN);
    }

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        int column = mouseX < x(1) ? 0 : 1;
        int row = Math.floorDiv(mouseY - y(0), ROW);
        if (row < 0 || row >= ROWS || row + scroll[column] >= columns.get(column).size() || mouseX < x(column) || mouseX >= x(column) + COLUMN - PRESS) {
            return;
        }
        Deal deal = columns.get(column).get(row + scroll[column]);
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, deal.face()));
        deal.wants.stream().filter(want -> want.stack != deal.face()).forEach(want -> lines.add(Component.translatable("gui.colonydynasty.shop.also", want.stack.getHoverName(), want.stack.getCount(), want.have)));
        lines.add(Component.translatable("gui.colonydynasty.shop.left", deal.left));
        if (deal.far >= -1) {
            lines.add(deal.far < 0 ? Component.translatable("gui.colonydynasty.shop.far_unknown") : Component.translatable("gui.colonydynasty.shop.far", Math.round(deal.far / 100F) * 100));
        }
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    public boolean scrolled(double amount) {
        int column = pointer < x(1) ? 0 : 1;
        scroll[column] -= (int) Math.signum(amount);
        rebuildWidgets();
        return true;
    }
}
