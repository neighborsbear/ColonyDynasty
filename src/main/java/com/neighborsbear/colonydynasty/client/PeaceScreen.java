package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.core.Peace;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * 평화 협상 화면. 왼쪽은 받을 것, 오른쪽은 내줄 것이다. 막대와 글은 core/Peace로 바로 셈하고,
 * 제안을 보내면 서버가 같은 식으로 다시 확인한다.
 */
public final class PeaceScreen extends BaseScreen {
    /** 목록에 한 번에 보이는 줄 수. */
    private static final int ROWS = 5;
    private static final int ROW = 16;
    private static final int LIST_TOP = 66;
    private static final int[] STEPS = {-10, -1, 1, 10};
    private static final int BAR_TOP = 150;
    private static final int GOOD = 0xFF3A9B4E;
    private static final int BAD = 0xFF8A2A2A;
    /** 막대의 한쪽 끝이 나타내는 값. */
    private static final int RANGE = 60;
    /** 고를 수 있는 휴전 날수 가운데 처음 고르는 것. */
    private static final int TRUCE_DEFAULT = 0;

    /** 목록의 한 땅. */
    private record Piece(UUID id, String name, int size) {
    }

    private final Screen parent;
    private final UUID land;
    private final String landName;
    private final int score;
    private final double own;
    private final double enemy;
    private final int maxGold;
    private final int ourGold;
    private final List<Piece> theirs = new ArrayList<>();
    private final List<Piece> ours = new ArrayList<>();
    private final int soldiers;
    private final int rulers;
    private final boolean vassalOffered;
    private final boolean homageOffered;
    private final boolean marriageOffered;
    private final int[] truces;

    private int gold;
    private int giveGold;
    private final Set<UUID> receive = new LinkedHashSet<>();
    private final Set<UUID> give = new LinkedHashSet<>();
    private boolean vassal;
    private boolean captives;
    private boolean homage;
    private boolean marriage;
    private int truce = TRUCE_DEFAULT;
    private int leftScroll;
    private int rightScroll;
    private int mouseX;
    private Component note = Component.empty();

    public PeaceScreen(CompoundTag tag, Screen last) {
        super(Component.translatable("screen.colonydynasty.peace"));
        parent = last;
        land = tag.getUUID("land");
        landName = tag.getString("name");
        score = tag.getInt("score");
        own = tag.getDouble("own");
        enemy = tag.getDouble("enemy");
        maxGold = tag.getInt("maxGold");
        ourGold = tag.getInt("gold");
        readPieces(tag.getList("theirs", Tag.TAG_COMPOUND), theirs);
        readPieces(tag.getList("ours", Tag.TAG_COMPOUND), ours);
        soldiers = tag.getInt("soldiers");
        rulers = tag.getInt("rulers");
        vassalOffered = tag.getBoolean("vassal");
        homageOffered = tag.getBoolean("homage");
        marriageOffered = tag.getBoolean("marriage");
        truces = tag.getIntArray("truces");
    }

    private static void readPieces(ListTag list, List<Piece> into) {
        for (Tag each : list) {
            CompoundTag t = (CompoundTag) each;
            into.add(new Piece(t.getUUID("id"), t.getString("name"), t.getInt("size")));
        }
    }

    /** 서버의 답을 받는다. 받아들여졌으면 게임으로 돌아간다. */
    void answer(Component text, boolean close) {
        note = text;
        if (close) {
            Minecraft.getInstance().setScreen(null);
        } else {
            init();
        }
    }

    /** 화면이 크면 가운데에 420x225로 놓는다. */
    private int wide() {
        return Math.min(width, 420);
    }

    private int x() {
        return (width - wide()) / 2;
    }

    private int y() {
        return Math.max(0, (height - 225) / 2);
    }

    /** 지금 고른 조건을 core/Peace의 값으로 바꾼다. 서버가 같은 식으로 다시 셈한다. */
    private Peace.Terms terms() {
        List<Integer> in = theirs.stream().filter(p -> receive.contains(p.id())).map(Piece::size).toList();
        List<Integer> out = ours.stream().filter(p -> give.contains(p.id())).map(Piece::size).toList();
        boolean take = captives && soldiers + rulers > 0;
        return new Peace.Terms(gold, in, vassal && vassalOffered, giveGold, out, take, take ? soldiers : 0, take ? rulers : 0,
                homage && homageOffered, marriage && marriageOffered, truces[truce]);
    }

    private double balance() {
        return Peace.balance(terms(), score, own, enemy);
    }

    @Override
    protected void init() {
        clearWidgets();
        int left = x() + 14;
        int inner = wide() - 28;
        int col = (inner - 8) / 2;
        int right = left + col + 8;
        int step = (col - 6) / 4;
        // 금을 고르는 줄: 받을 것과 내줄 것 각각 네 번 누른다
        for (int i = 0; i < STEPS.length; i++) {
            int delta = STEPS[i];
            String label = (delta > 0 ? "+" : "") + delta;
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                gold = Math.max(0, Math.min(maxGold, gold + delta));
                init();
            }).bounds(left + i * (step + 2), y() + 48, step, 14).build());
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                giveGold = Math.max(0, Math.min(ourGold, giveGold + delta));
                init();
            }).bounds(right + i * (step + 2), y() + 48, step, 14).build());
        }
        // 받을 것: 속국으로 삼기(섬길 때만), 그다음 상대가 거느린 땅
        List<IntConsumer> leftRows = new ArrayList<>();
        if (vassalOffered) {
            leftRows.add(y -> toggle(left, y, col, Component.translatable("button.colonydynasty.peace_vassal"), vassal, () -> {
                vassal = !vassal;
                homage &= !vassal;
            },
                    "button.colonydynasty.peace_vassal.tip"));
        }
        for (Piece piece : theirs) {
            leftRows.add(y -> pick(left, y, col, piece, receive));
        }
        window(leftRows, leftScroll);
        // 내줄 것: 우리 땅, 포로, 섬기기, 혼인 동맹
        List<IntConsumer> rightRows = new ArrayList<>();
        for (Piece piece : ours) {
            rightRows.add(y -> pick(right, y, col, piece, give));
        }
        if (soldiers + rulers > 0) {
            rightRows.add(y -> toggle(right, y, col, Component.translatable("button.colonydynasty.peace_captives", soldiers + rulers), captives,
                    () -> captives = !captives, "button.colonydynasty.peace_captives.tip"));
        }
        if (homageOffered) {
            rightRows.add(y -> toggle(right, y, col, Component.translatable("button.colonydynasty.peace_homage"), homage, () -> {
                homage = !homage;
                vassal &= !homage;
            },
                    "button.colonydynasty.peace_homage.tip"));
        }
        if (marriageOffered) {
            rightRows.add(y -> toggle(right, y, col, Component.translatable("button.colonydynasty.peace_marriage"), marriage, () -> marriage = !marriage,
                    "button.colonydynasty.peace_marriage.tip"));
        }
        window(rightRows, rightScroll);
        // 휴전 날수: 라벨 뒤에 나눠 쓴다
        int each = (inner - 34 - 4) / truces.length;
        for (int i = 0; i < truces.length; i++) {
            int index = i;
            Component days = Component.translatable("text.colonydynasty.peace_days", truces[i]);
            Component label = index == truce ? Component.literal("[").append(days).append("]") : days;
            addRenderableWidget(Button.builder(label, b -> {
                truce = index;
                init();
            }).bounds(left + 34 + i * each, y() + 180, each - 2, 14).build());
        }
        // 맨 아래: 제안과 닫기
        int half = (inner - 8) / 2;
        addRenderableWidget(Button.builder(Component.translatable("button.colonydynasty.peace_offer"), b -> offer())
                .bounds(left, y() + 198, half, 14).tooltip(Tooltip.create(Component.translatable("button.colonydynasty.peace_offer.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("button.colonydynasty.peace_close"), b -> onClose())
                .bounds(right, y() + 198, half, 14).tooltip(Tooltip.create(Component.translatable("button.colonydynasty.peace_close.tip"))).build());
    }

    /** 목록에서 지금 보이는 줄만 단추로 만든다. scroll번째부터 ROWS줄. */
    private void window(List<IntConsumer> rows, int scroll) {
        for (int i = 0; i < ROWS && scroll + i < rows.size(); i++) {
            rows.get(scroll + i).accept(y() + LIST_TOP + i * ROW);
        }
    }

    private void pick(int x, int y, int col, Piece piece, Set<UUID> chosen) {
        boolean on = chosen.contains(piece.id());
        String name = piece.name();
        addRenderableWidget(Button.builder(Component.literal((on ? "[v] " : "[ ] ") + name), b -> {
            if (!chosen.remove(piece.id())) {
                chosen.add(piece.id());
            }
            init();
        }).bounds(x, y, col, 14).build());
    }

    private void toggle(int x, int y, int col, Component label, boolean on, Runnable flip, String tip) {
        addRenderableWidget(Button.builder(Component.literal(on ? "[v] " : "[ ] ").append(label), b -> {
            flip.run();
            init();
        }).bounds(x, y, col, 14).tooltip(Tooltip.create(Component.translatable(tip))).build());
    }

    private void offer() {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "peace_offer");
        tag.putUUID("land", land);
        tag.putInt("gold", gold);
        tag.putInt("giveGold", giveGold);
        tag.putInt("truce", truces[truce]);
        tag.putBoolean("vassal", vassal && vassalOffered);
        tag.putBoolean("captives", captives && soldiers + rulers > 0);
        tag.putBoolean("homage", homage && homageOffered);
        tag.putBoolean("marriage", marriage && marriageOffered);
        ListTag receiveList = new ListTag();
        receive.forEach(id -> receiveList.add(StringTag.valueOf(id.toString())));
        tag.put("receive", receiveList);
        ListTag giveList = new ListTag();
        give.forEach(id -> giveList.add(StringTag.valueOf(id.toString())));
        tag.put("give", giveList);
        Net.toServer(tag);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        this.mouseX = mouseX;
        Paper.panel(g, x() + 8, y() + 6, wide() - 16, 212);
        int left = x() + 14;
        int inner = wide() - 28;
        int col = (inner - 8) / 2;
        int right = left + col + 8;
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("text.colonydynasty.peace_head", landName).getString(), inner - 70), left, y() + 12, Paper.INK, false);
        String war = Component.translatable("text.colonydynasty.peace_war", String.format("%+d", score)).getString();
        g.drawString(font, font.plainSubstrByWidth(war, 66), left + inner - font.width(war), y() + 12, Paper.SOFT_INK, false);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("text.colonydynasty.peace_head_receive").getString(), col), left, y() + 27, Paper.INK, false);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("text.colonydynasty.peace_head_give").getString(), col), right, y() + 27, Paper.INK, false);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("text.colonydynasty.peace_gold", gold, maxGold).getString(), col), left, y() + 38, Paper.SOFT_INK, false);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("text.colonydynasty.peace_gold", giveGold, ourGold).getString(), col), right, y() + 38, Paper.SOFT_INK, false);
        // 반응 막대. 가운데가 0이고, 초록은 받아들인다는 뜻이다
        double balance = balance();
        int middle = left + inner / 2;
        int half = inner / 2;
        Paper.inset(g, left, y() + BAR_TOP, inner, 6);
        int length = (int) (Math.min(1, Math.abs(balance) / RANGE) * (half - 1));
        if (balance >= 0) {
            g.fill(middle, y() + BAR_TOP + 1, middle + length, y() + BAR_TOP + 5, GOOD);
        } else {
            g.fill(middle - length, y() + BAR_TOP + 1, middle, y() + BAR_TOP + 5, BAD);
        }
        g.fill(middle, y() + BAR_TOP - 1, middle + 1, y() + BAR_TOP + 7, Paper.INK);
        int need = Peace.shortGold(balance);
        Component hint = need == 0 ? Component.translatable("text.colonydynasty.peace_ok") : Component.translatable("text.colonydynasty.peace_need", need);
        g.drawString(font, font.plainSubstrByWidth(hint.getString(), inner), left, y() + 158, need == 0 ? GOOD : Paper.INK, false);
        g.drawString(font, font.plainSubstrByWidth(note.getString(), inner), left, y() + 170, Paper.SOFT_INK, false);
        g.drawString(font, Component.translatable("text.colonydynasty.peace_truce_label").getString(), left, y() + 183, Paper.INK, false);
    }

    @Override
    public boolean scrolled(double amount) {
        if (mouseX < width / 2) {
            leftScroll = clampScroll(leftScroll, amount, (vassalOffered ? 1 : 0) + theirs.size());
        } else {
            int extra = (soldiers + rulers > 0 ? 1 : 0) + (homageOffered ? 1 : 0) + (marriageOffered ? 1 : 0);
            rightScroll = clampScroll(rightScroll, amount, ours.size() + extra);
        }
        init();
        return true;
    }

    private static int clampScroll(int scroll, double amount, int rows) {
        return Math.max(0, Math.min(Math.max(0, rows - ROWS), scroll - (int) Math.signum(amount)));
    }
}
