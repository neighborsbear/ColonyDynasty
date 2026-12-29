package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Exchange;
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

/** 환전. 왼쪽에서 낼 돈을, 오른쪽에서 받을 돈을 고르고 아래에서 개수를 정한다. */
public final class ExchangeScreen extends BaseScreen {
    private static final int EDGE = 20;
    private static final int GAP = 8;
    private static final int COLUMN = (Parchment.WIDTH - 2 * EDGE - GAP) / 2;
    private static final int LIST = 52;
    private static final int ROW = 20;
    private static final int ROWS = 7;

    private record Kind(String id, ItemStack stack, long value, long have) {
    }

    private CompoundTag view;
    private final List<Kind> kinds = new ArrayList<>();
    /** 두 칸에 보이는 돈의 번호. 왼쪽에는 지닌 것만 나온다. */
    private final List<List<Integer>> shown = List.of(new ArrayList<>(), new ArrayList<>());
    /** 이 지역의 화폐. */
    private final List<Parchment.Unit> local = new ArrayList<>();
    private long purse;
    private final int[] scroll = new int[2];
    /** 고른 줄. 0은 낼 돈, 1은 받을 돈. */
    private final int[] chosen = {-1, -1};
    private long count = 1;
    private int left;
    private int top;
    private double pointer;

    ExchangeScreen(CompoundTag view) {
        super(Component.translatable("gui.colonydynasty.exchange"));
        update(view);
    }

    void update(CompoundTag tag) {
        view = tag;
        kinds.clear();
        ListTag list = tag.getList("kinds", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag each = list.getCompound(i);
            kinds.add(new Kind(each.getString("id"), ShopScreen.stack(each), each.getLong("value"), each.getLong("have")));
        }
        shown.forEach(List::clear);
        local.clear();
        purse = 0;
        for (int i = 0; i < kinds.size(); i++) {
            Kind kind = kinds.get(i);
            shown.get(1).add(i);
            if (kind.have > 0) {
                shown.get(0).add(i);
            }
            if (i < tag.getInt("local")) {
                local.add(new Parchment.Unit(kind.stack, kind.value));
                purse += kind.value * kind.have;
            }
        }
        if (chosen[0] < 0 || chosen[0] >= kinds.size() || chosen[1] >= kinds.size() || kinds.get(chosen[0]).have == 0 && !shown.get(0).isEmpty()) {
            // 지닌 것 가운데 이곳의 화폐가 아닌 것을 먼저 고른다
            chosen[0] = shown.get(0).stream().filter(i -> i >= local.size()).findFirst().orElse(shown.get(0).isEmpty() ? kinds.size() - 1 : shown.get(0).get(0));
            chosen[1] = Math.min(1, local.size() - 1);
            if (chosen[1] == chosen[0]) {
                chosen[1] = Math.min(kinds.size() - 1, chosen[0] + 1);
            }
        }
        count = Math.max(1, Math.min(count, Math.max(1, most())));
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    private Kind from() {
        return kinds.get(chosen[0]);
    }

    private Kind to() {
        return kinds.get(chosen[1]);
    }

    private int fee(int index) {
        return index < local.size() ? 0 : view.getInt("fee");
    }

    private Coin.Swap swap() {
        return Coin.swap(from().value, to().value, count, fee(chosen[1]));
    }

    private long most() {
        return Math.min(Exchange.MOST, Coin.most(from().value, from().have, to().value, fee(chosen[1])));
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
            scroll[column] = Math.max(0, Math.min(scroll[column], shown.get(column).size() - ROWS));
        }
        int y = top + LIST + ROWS * ROW + 20;
        int[] steps = {-10, -1, 1, 10};
        for (int i = 0; i < steps.length; i++) {
            int step = steps[i];
            addRenderableWidget(new Parchment.Tab(left + EDGE + i * 32 + (i > 1 ? 40 : 0), y, 30, 16, Component.literal(step > 0 ? "+" + step : String.valueOf(step)), pressed -> count(count + step)));
        }
        addRenderableWidget(new Parchment.Tab(left + EDGE + 170, y, 44, 16, Component.translatable("gui.colonydynasty.exchange.most"), pressed -> count(most())));
        Button button = addRenderableWidget(new Parchment.Tab(left + Parchment.WIDTH - EDGE - 80, y, 80, 16, Component.translatable("gui.colonydynasty.exchange.swap"), pressed -> send()));
        button.active = chosen[0] != chosen[1] && most() >= count;
    }

    private void count(long value) {
        count = Math.max(1, Math.min(value, Exchange.MOST));
        rebuildWidgets();
    }

    private void send() {
        CompoundTag tag = ClientViews.message("exchange");
        tag.put("place", view.getCompound("place"));
        tag.putString("from", from().id);
        tag.putString("to", to().id);
        tag.putInt("count", (int) count);
        Net.toServer(tag);
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        pointer = mouseX;
        Parchment.sheet(g, left, top);
        int right = left + Parchment.WIDTH - EDGE;
        g.drawString(font, title, left + EDGE, top + 16, Parchment.INK, false);
        Parchment.money(g, font, local, purse, right - Parchment.moneyWidth(font, local, purse) + 4, top + 16, Parchment.INK);
        g.drawString(font, Component.translatable("gui.colonydynasty.exchange.fee", Net.read(view.getString("money")), view.getInt("fee")), left + EDGE, top + 27, Parchment.SOFT, false);
        for (int column = 0; column < 2; column++) {
            g.drawString(font, Component.translatable("gui.colonydynasty.exchange.column_" + column), x(column), top + 40, Parchment.SOFT, false);
            Parchment.line(g, x(column), top + LIST - 2, COLUMN);
            for (int row = 0; row < Math.min(ROWS, shown.get(column).size()); row++) {
                int index = shown.get(column).get(row + scroll[column]);
                row(g, column, index, x(column), y(row), hovered(mouseX, mouseY, column) == index);
            }
        }
        Parchment.column(g, left + EDGE + COLUMN + GAP / 2 - 1, top + 40, ROWS * ROW + 10);
        String number = String.valueOf(count);
        int y = top + LIST + ROWS * ROW + 6;
        g.drawString(font, number, left + EDGE + 82 - font.width(number) / 2, y + 18, Parchment.INK, false);
        g.drawString(font, view.contains("said") ? Net.read(view.getString("said")) : result(), left + EDGE, y, Parchment.INK, false);
    }

    /** 무엇을 내고 무엇을 받는지. */
    private Component result() {
        if (chosen[0] == chosen[1]) {
            return Component.translatable("gui.colonydynasty.exchange.same");
        }
        Coin.Swap swap = swap();
        MutableComponent text = Component.translatable("gui.colonydynasty.exchange.result", from().stack.getHoverName(), swap.pieces(), to().stack.getHoverName(), count);
        long change = swap.change() / local.get(local.size() - 1).value();
        if (change > 0) {
            text.append(Component.translatable("gui.colonydynasty.exchange.change"));
            long left = swap.change();
            for (Parchment.Unit unit : local) {
                if (left >= unit.value()) {
                    text.append(" ").append(unit.stack().getHoverName()).append(" " + left / unit.value());
                    left %= unit.value();
                }
            }
        }
        return text;
    }

    private void row(GuiGraphics g, int column, int index, int x, int y, boolean hovered) {
        Kind kind = kinds.get(index);
        if (chosen[column] == index) {
            g.fill(x, y - 1, x + COLUMN, y + ROW - 2, 0x50D9A520);
        } else if (hovered) {
            g.fill(x, y - 1, x + COLUMN, y + ROW - 2, 0x28805E38);
        }
        g.renderItem(kind.stack, x + 2, y);
        g.drawString(font, Parchment.clip(font, kind.stack.getHoverName(), 76), x + 22, y + 5, Parchment.INK, false);
        if (column == 0) {
            Component have = Component.translatable("gui.colonydynasty.shop.have", kind.have);
            g.drawString(font, have, x + COLUMN - 4 - font.width(have), y + 5, kind.have > 0 ? Parchment.INK : Parchment.SOFT, false);
        } else {
            // 이 지역의 화폐로 얼마인지. 끝자리는 올린다
            long least = local.get(local.size() - 1).value();
            long price = (Coin.cost(kind.value, 1, fee(index)) + least - 1) / least * least;
            Parchment.money(g, font, local, price, x + COLUMN - Parchment.moneyWidth(font, local, price), y + 5, Parchment.INK);
        }
        Parchment.line(g, x, y + ROW - 2, COLUMN);
    }

    private int hovered(double mouseX, double mouseY, int column) {
        int row = (int) Math.floor((mouseY - y(0) + 1) / ROW);
        return mouseX >= x(column) && mouseX < x(column) + COLUMN && row >= 0 && row < ROWS && row + scroll[column] < shown.get(column).size() ? shown.get(column).get(row + scroll[column]) : -1;
    }

    /** 줄을 고른다. column이 0이면 낼 돈, 1이면 받을 돈이다. */
    public void choose(int column, int index) {
        chosen[column] = index;
        view.remove("said");
        count(Math.max(1, Math.min(count, most())));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int column = 0; column < 2; column++) {
            int index = hovered(mouseX, mouseY, column);
            if (index >= 0) {
                choose(column, index);
                return true;
            }
        }
        view.remove("said");
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean scrolled(double amount) {
        scroll[pointer < x(1) ? 0 : 1] -= (int) Math.signum(amount);
        rebuildWidgets();
        return true;
    }
}
