package com.neighborsbear.colonydynasty.client;

import net.minecraft.ChatFormatting;
import com.neighborsbear.colonydynasty.platform.BaseScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import com.neighborsbear.colonydynasty.world.Seals;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 왕국 화면. 위에서 탭을, 왼쪽에서 줄을 고르면 오른쪽에 그 내용과 할 수 있는 일이 나온다. */
public final class BoardScreen extends BaseScreen {
    private static final int WIDTH = 400;
    private static final int HEIGHT = 218;
    private static final int LIST = 122;
    private static final int ROW = 24;
    private static final int ROWS = 7;
    private static final int LIST_TOP = 36;
    private static final int PORTRAIT = 56;
    private static final int TALL = 70;
    private static final int TAB = 18;
    /** 연대기에서 아이콘이 차지하는 들여쓰기 칸 수(픽셀). */
    private static final int ICON_INDENT = 22;
    /** 버튼은 이만큼의 줄까지 보이고 나머지는 넘겨 본다. */
    private static final int BUTTON_ROWS = 4;

    /** 창의 실제 너비와 높이, 그리고 목록에 보이는 줄 수. 화면에 맞춰 줄어든다. */
    private int wide = WIDTH;
    private int tall = HEIGHT;
    private int visibleRows = ROWS;

    private CompoundTag view;
    private Mob body;
    private Component said;
    private EditBox input;
    private int scroll;
    /** 설명 글을 몇 줄째부터 보이는지. 다른 줄이나 탭을 고르면 처음으로 돌아간다. */
    private int detailScroll;
    /** 마지막으로 그린 마우스 자리. 1.20.1의 휠 입력은 자리를 주지 않아 여기서 기억한다. */
    private int pointerX = -1;
    private int pointerY = -1;
    /** 설명 글 자리의 범위. 휠이 여기 있을 때만 글을 넘긴다. */
    private int detailLeft;
    private int detailTop;
    private int detailRight;
    private int detailBottom;
    /** 호감도 기록을 보고 있는지. */
    private boolean logging;
    /** 호감도 막대의 실제 그려진 자리와, 지금 눌릴 수 있는지(글에 가려지지 않았는지). */
    private int barX;
    private int barY;
    private int barRight;
    private boolean barShown;
    private int page;
    private int left;
    private int top;

    BoardScreen(CompoundTag view) {
        super(Component.translatable("gui.colonydynasty.realm"));
        update(view);
    }

    void update(CompoundTag tag) {
        boolean same = view != null && view.getString("tab").equals(tag.getString("tab"));
        if (!same) {
            scroll = 0;
        }
        if (!same || !view.getString("selected").equals(tag.getString("selected"))) {
            page = 0;
            detailScroll = 0;
            logging = false;
        }
        view = tag;
        said = tag.contains("said") ? Net.read(tag.getString("said")) : null;
        body = tag.contains("look") ? McaLooks.create(Minecraft.getInstance().level, tag.getCompound("look"), tag.getBoolean("child")) : null;
        if (minecraft != null) {
            rebuildWidgets();
        }
    }

    private boolean feed() {
        return view.getBoolean("feed");
    }

    private ListTag rows() {
        return view.getList("rows", Tag.TAG_COMPOUND);
    }

    private ListTag acts() {
        return view.getList("acts", Tag.TAG_COMPOUND);
    }

    // ---- 위젯 ----

    @Override
    protected void init() {
        wide = Math.min(WIDTH, width - 4);
        tall = Math.min(HEIGHT, height - TAB - 4);
        visibleRows = Math.max(1, Math.min(ROWS, (tall - LIST_TOP - 14) / ROW));
        left = (width - wide) / 2;
        top = Math.max(TAB + 2, (height - tall + TAB) / 2);
        ListTag tabs = view.getList("tabs", Tag.TAG_STRING);
        int tabWide = (wide - (tabs.size() - 1) * 2) / tabs.size();
        for (int i = 0; i < tabs.size(); i++) {
            String tab = tabs.getString(i);
            Component name = Component.translatable("tab.colonydynasty." + tab);
            boolean alert = tab.equals(view.getString("alert"));
            Button button = addRenderableWidget(Button.builder(alert ? Component.literal("! ").withStyle(ChatFormatting.RED).append(name) : name, pressed -> ask(tab, "", null))
                    .bounds(left + i * (tabWide + 2), top - TAB, tabWide, TAB - 1).build());
            button.active = !tab.equals(view.getString("tab"));
        }
        if (feed()) {
            return;
        }
        ListTag acts = acts();
        int x = left + LIST + 18;
        int inner = wide - LIST - 26;
        int column = (inner - 4) / 2;
        int each = BUTTON_ROWS * 2;
        int pages = (acts.size() + each - 1) / each;
        page = pages == 0 ? 0 : Math.floorMod(page, pages);
        int shown = Math.min(each, acts.size() - page * each);
        int lines = buttonRows();
        for (int i = 0; i < shown; i++) {
            CompoundTag act = acts.getCompound(page * each + i);
            Button button = addRenderableWidget(Button.builder(Net.read(act.getString("name")), pressed -> act(act))
                    .bounds(x + i % 2 * (column + 4), top + tall - 6 - (lines - i / 2) * 21, column, 20)
                    .tooltip(Tooltip.create(Net.read(act.getString("tip")))).build());
            button.active = act.getBoolean("active");
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.translatable("gui.colonydynasty.more", page + 1, pages), pressed -> {
                page++;
                rebuildWidgets();
            }).bounds(left + wide - 66, top + 5, 58, 14).build());
        }
        input = null;
        if (view.contains("input")) {
            input = addRenderableWidget(new EditBox(font, x, top + tall - 6 - lines * 21 - 22, inner, 18, Component.translatable("gui.colonydynasty.nation_name")));
            input.setMaxLength(32);
            input.setValue(view.getString("input"));
            input.setHint(Component.translatable("gui.colonydynasty.nation_name"));
        }
    }

    private int buttonRows() {
        return (Math.min(BUTTON_ROWS * 2, acts().size()) + 1) / 2;
    }

    private void ask(String tab, String id, CompoundTag act) {
        CompoundTag tag = ClientViews.message("board");
        tag.putString("tab", tab);
        tag.putString("id", id);
        if (view.contains("entity")) {
            tag.putInt("entity", view.getInt("entity"));
        }
        if (act != null) {
            tag.putString("act", act.getString("act"));
            tag.putString("text", input == null ? "" : input.getValue());
        }
        Net.toServer(tag);
    }

    private void act(CompoundTag act) {
        String tab = view.getString("tab");
        String id = view.getString("selected");
        if (!act.getBoolean("grave")) {
            ask(tab, id, act);
            return;
        }
        // 되돌리기 어려운 일이라 한 번 더 묻는다
        minecraft.setScreen(new ConfirmScreen(yes -> {
            minecraft.setScreen(this);
            if (yes) {
                ask(tab, id, act);
            }
        }, Component.translatable("gui.colonydynasty.realm.confirm", Net.read(act.getString("name")), selectedName()), Net.read(act.getString("tip"))));
    }

    private static String label(CompoundTag row) {
        return row.contains("label") ? Net.read(row.getString("label")).getString() : row.getString("name");
    }

    private String selectedName() {
        for (Tag row : rows()) {
            if (((CompoundTag) row).getString("id").equals(view.getString("selected"))) {
                return label((CompoundTag) row);
            }
        }
        return "";
    }

    // ---- 그리기 ----

    @Override
    protected void drawFront(GuiGraphics g, int mouseX, int mouseY) {
        super.drawFront(g, mouseX, mouseY);
        SealBadge.draw(g, font, SealBadge.of(view), sealRight(), top + 8, mouseX, mouseY);
        if (barShown && mouseX >= barX && mouseX < barRight && mouseY >= barY && mouseY < barY + 8) {
            g.renderTooltip(font, Component.translatable(logging ? "gui.colonydynasty.opinion_log.back" : "gui.colonydynasty.opinion_log.tip"), mouseX, mouseY);
        }
    }

    /** 위의 인장이 찍히는 오른쪽 끝. 쪽이 여럿이면 "더 보기" 단추의 왼쪽이다. */
    private int sealRight() {
        int each = BUTTON_ROWS * 2;
        int pages = (acts().size() + each - 1) / each;
        return left + wide - (pages > 1 ? 70 : 8);
    }

    @Override
    protected void drawBack(GuiGraphics g, int mouseX, int mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
        Paper.panel(g, left, top, wide, tall);
        List<Component> header = ClientViews.lines(view, "header");
        int seal = SealBadge.of(view).isEmpty() ? 0 : SealBadge.width(SealBadge.of(view)) + 8;
        for (int i = 0; i < Math.min(2, header.size()); i++) {
            g.drawString(font, font.split(header.get(i), wide - 84 - seal).get(0), left + 10, top + 8 + i * 12, i == 0 ? Paper.INK : Paper.SOFT_INK, false);
        }
        if (feed()) {
            feed(g);
            return;
        }
        ListTag rows = rows();
        for (int i = 0; i < Math.min(visibleRows, rows.size() - scroll); i++) {
            row(g, rows.getCompound(i + scroll), left + 8, top + LIST_TOP + i * ROW, hovered(mouseX, mouseY) == i + scroll);
        }
        if (rows.size() > visibleRows) {
            g.drawString(font, (scroll + 1) + "-" + Math.min(rows.size(), scroll + visibleRows) + " / " + rows.size(), left + 10, top + tall - 11, Paper.SOFT_INK, false);
        }
        detail(g, mouseX, mouseY);
    }

    private void detail(GuiGraphics g, int mouseX, int mouseY) {
        int x = left + LIST + 18;
        int y = top + LIST_TOP;
        int bottom = top + tall - 8 - buttonRows() * 21 - (view.contains("input") ? 22 : 0);
        int beside = x;
        if (body != null) {
            beside = x + PORTRAIT + 6;
        }
        int start = y;
        if (view.contains("opinion")) {
            y += 12;
        }
        // 답은 늘 보이도록 자리를 먼저 남긴다
        List<FormattedCharSequence> answer = said == null ? List.of() : font.split(said, left + wide - 10 - x);
        int room = bottom - Math.min(3, answer.size()) * 10 - (answer.isEmpty() ? 0 : 2);
        // 줄마다 어디에 그릴지 먼저 모아, 휠로 넘긴 만큼 건너뛰고 그린다
        List<Piece> pieces = new ArrayList<>();
        boolean first = true;
        for (Component line : logLines()) {
            // 초상화 밑으로 내려오면 온 너비를 쓴다
            boolean under = body == null || y + 9 > start + TALL;
            int at = under ? x : beside;
            y = under && body != null ? Math.max(y, start + TALL + 3) : y;
            for (FormattedCharSequence part : font.split(line, left + wide - 10 - at)) {
                pieces.add(new Piece(part, at, y, first));
                y += 10;
            }
            first = false;
        }
        detailScroll = Math.max(0, Math.min(detailScroll, pieces.size() - 1));
        detailLeft = x;
        detailTop = start;
        detailRight = left + wide - 8;
        detailBottom = room;
        int shift = pieces.isEmpty() ? 0 : pieces.get(detailScroll).y - pieces.get(0).y;
        // 초상화와 호감도도 글과 함께 넘어간다. 그대로 두면 초상화 아래의 글이 그 위에 겹친다
        g.enableScissor(left, start, left + wide, Math.max(start, room));
        if (body != null && shift < TALL) {
            int up = start - shift;
            Paper.inset(g, x, up, PORTRAIT, TALL);
            // 아이는 작아서 더 크게 그린다. 자라면 그림에서도 커진다
            int scale = 30 + Math.round(Math.max(0, 1.9F - body.getBbHeight()) * 20);
            drawPerson(g, body, x + 1, up + 1, x + PORTRAIT - 1, up + TALL - 1, up + TALL - 4, scale, mouseX, mouseY);
        }
        barShown = false;
        if (view.contains("opinion")) {
            opinion(g, beside, start + 1 - shift);
            barShown = view.contains("log") && barY >= start && barY + 8 <= room;
        }
        g.disableScissor();
        for (int i = detailScroll; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece.y - shift + 9 > room) {
                break;
            }
            g.drawString(font, dark(piece.text), piece.x, piece.y - shift, piece.first ? Paper.INK : Paper.SOFT_INK, false);
        }
        // 더 있으면 화살표로 알린다
        if (!pieces.isEmpty() && pieces.get(pieces.size() - 1).y - shift + 9 > room) {
            g.drawString(font, "▼", left + wide - 14, room - 9, Paper.SOFT_INK, false);
        }
        if (detailScroll > 0) {
            g.drawString(font, "▲", left + wide - 14, start, Paper.SOFT_INK, false);
        }
        for (int i = 0; i < Math.min(3, answer.size()); i++) {
            g.drawString(font, dark(answer.get(i)), x, room + 2 + i * 10, Paper.INK, false);
        }
    }

    /** 설명 글 한 줄 조각과 그릴 자리. */
    private record Piece(FormattedCharSequence text, int x, int y, boolean first) {
    }

    /** 채팅에 맞춘 밝은 글자색을 양피지에서 읽히도록 어둡게 한다. */
    private static FormattedCharSequence dark(FormattedCharSequence text) {
        return sink -> text.accept((index, style, letter) -> {
            int color = style.getColor() == null ? 0 : style.getColor().getValue();
            int red = color >> 16 & 255;
            int green = color >> 8 & 255;
            int blue = color & 255;
            double light = 0.3 * red + 0.6 * green + 0.1 * blue;
            double part = light > 75 ? 75 / light : 1;
            return sink.accept(index, part == 1 ? style : style.withColor((int) (red * part) << 16 | (int) (green * part) << 8 | (int) (blue * part)), letter);
        });
    }

    /** 호감도 막대. 가운데가 0이다. */
    private void opinion(GuiGraphics g, int x, int y) {
        int opinion = view.getInt("opinion");
        int bar = 80;
        int middle = x + bar / 2;
        int length = opinion * (bar / 2 - 1) / 100;
        g.fill(x, y + 1, x + bar, y + 7, Paper.EDGE);
        g.fill(Math.min(middle, middle + length), y + 2, Math.max(middle, middle + length), y + 6, opinion >= 0 ? 0xFF5FA046 : 0xFFB8443A);
        g.fill(middle, y, middle + 1, y + 8, Paper.INK);
        Component text = Component.translatable("gui.colonydynasty.opinion", String.format("%+d", opinion));
        barX = x;
        barY = y;
        barRight = x + bar + 5 + font.width(text);
        g.drawString(font, text, x + bar + 5, y, Paper.INK, false);
    }

    /** 기록을 보는 중이면 기록을, 아니면 글을 돌려준다. 기록의 맨 위 줄은 굵은 제목이다. */
    private List<Component> logLines() {
        if (!logging || !view.contains("log")) {
            return ClientViews.lines(view, "lines");
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.colonydynasty.opinion_log").withStyle(ChatFormatting.BOLD));
        lines.addAll(ClientViews.lines(view, "log"));
        return lines;
    }

    /** 연대기처럼 글만 있는 쪽. 아이콘이 있으면 글을 들여 쓰고, 아이콘 항목은 적어도 두 줄을 차지한다. */
    private void feed(GuiGraphics g) {
        List<Component> items = ClientViews.lines(view, "lines");
        ListTag icons = view.contains("icons", Tag.TAG_LIST) ? view.getList("icons", Tag.TAG_STRING) : null;
        int indent = icons == null ? 0 : ICON_INDENT;
        List<FeedRow> rows = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            ItemStack icon = icons == null ? ItemStack.EMPTY : icon(icons.getString(i));
            List<FormattedCharSequence> text = font.split(items.get(i), wide - 36 - indent);
            int height = icon.isEmpty() ? text.size() : Math.max(text.size(), 2);
            for (int line = 0; line < height; line++) {
                // 한 줄짜리 글은 아이콘의 가운데에 맞춘다
                int dy = !icon.isEmpty() && text.size() == 1 ? 6 : 0;
                rows.add(new FeedRow(line < text.size() ? text.get(line) : null, line == 0 ? icon : ItemStack.EMPTY, dy));
            }
        }
        int visible = (tall - LIST_TOP - 12) / 11;
        scroll = Math.max(0, Math.min(scroll, rows.size() - visible));
        // 글을 읽기 좋게 양피지보다 밝은 바탕을 깐다
        g.fill(left + 8, top + LIST_TOP - 4, left + wide - 8, top + tall - 8, Paper.EDGE);
        g.fill(left + 9, top + LIST_TOP - 3, left + wide - 9, top + tall - 9, 0xFFF7EDD0);
        int count = Math.min(visible, rows.size() - scroll);
        for (int i = 0; i < count; i++) {
            FeedRow row = rows.get(i + scroll);
            if (row.text() != null) {
                g.drawString(font, row.text(), left + 16 + indent, top + LIST_TOP + 2 + i * 11 + row.dy(), Paper.INK, false);
            }
        }
        // 아이콘은 16칸 그대로 정수 자리에 그리고, 칸 밖으로 나가지 않게 가둔다. 항목의 첫 줄이 보일 때만 그린다
        g.enableScissor(left + 9, top + LIST_TOP - 3, left + wide - 9, top + tall - 9);
        for (int i = 0; i < count; i++) {
            ItemStack icon = rows.get(i + scroll).icon();
            if (!icon.isEmpty()) {
                g.renderItem(icon, left + 16, top + LIST_TOP + 5 + i * 11);
            }
        }
        g.disableScissor();
    }

    /** 연대기의 한 줄. 아이콘은 항목의 첫 줄에만 있다. dy는 한 줄짜리 글을 아이콘 가운데에 맞추는 높이다. */
    private record FeedRow(FormattedCharSequence text, ItemStack icon, int dy) {
    }

    /** 아이템 id로 아이콘을 찾는다. 모르는 id나 빈 글이면 빈 스택이라 그리지 않는다. */
    private static ItemStack icon(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location != null && BuiltInRegistries.ITEM.containsKey(location) ? new ItemStack(BuiltInRegistries.ITEM.get(location)) : ItemStack.EMPTY;
    }

    private void row(GuiGraphics g, CompoundTag row, int x, int y, boolean hovered) {
        boolean chosen = row.getString("id").equals(view.getString("selected"));
        g.fill(x, y, x + LIST, y + ROW - 2, chosen ? 0xFFB28019 : hovered ? Paper.INK : Paper.EDGE);
        g.fill(x + 1, y + 1, x + LIST - 1, y + ROW - 3, chosen ? 0xFFF7EDD0 : 0xFFDDCDA4);
        g.fill(x + 4, y + 4, x + 8, y + 8, row.getInt("dot"));
        // 이웃이나 다른 왕의 줄에는 오른쪽 끝에 16칸 인장이 있어 글을 그만큼 줄인다
        ListTag seals = row.getList("seals", Tag.TAG_COMPOUND);
        boolean sealed = !seals.isEmpty();
        g.drawString(font, font.plainSubstrByWidth(label(row), sealed ? LIST - 40 : LIST - 22), x + 11, y + 2, Paper.INK, false);
        List<FormattedCharSequence> sub = font.split(Net.read(row.getString("sub")), sealed ? LIST - 34 : LIST - 14);
        if (sealed) {
            SealDraw.draw(g, x + LIST - 18, y + 3, SealBadge.SMALL, Seals.read(seals.getCompound(0).getCompound("seal")));
        }
        if (!sub.isEmpty()) {
            g.drawString(font, sub.get(0), x + 11, y + 12, Paper.SOFT_INK, false);
        }
        if (row.getBoolean("mark")) {
            g.drawString(font, "!", x + LIST - 7, y + 3, 0xFFB8443A, false);
        }
    }

    // ---- 조작 ----

    /** 마우스가 놓인 줄의 번호. 없으면 -1. */
    private int hovered(double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - top - LIST_TOP) / ROW);
        return !feed() && mouseX >= left + 8 && mouseX < left + 8 + LIST && row >= 0 && row < visibleRows && row + scroll < rows().size() ? row + scroll : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (barShown && mouseX >= barX && mouseX < barRight && mouseY >= barY && mouseY < barY + 8) {
            // 호감도 막대나 그 옆 글을 누르면 기록과 글이 바뀐다
            logging = !logging;
            detailScroll = 0;
            return true;
        }
        int row = hovered(mouseX, mouseY);

        if (row >= 0) {
            select(row);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 목록의 줄을 고른다. */
    public void select(int row) {
        ask(view.getString("tab"), rows().getCompound(row).getString("id"), null);
    }

    @Override
    public boolean scrolled(double amount) {
        if (!feed() && pointerX >= detailLeft && pointerX < detailRight && pointerY >= detailTop && pointerY < detailBottom) {
            // 설명 글 위의 휠은 글을 한 줄씩 넘긴다. 목록은 그대로다
            detailScroll = Math.max(0, detailScroll - (int) Math.signum(amount));
            return true;
        }
        int step = (int) Math.signum(amount) * (feed() ? 3 : 1);
        scroll = Math.max(0, feed() ? scroll - step : Math.min(Math.max(0, rows().size() - visibleRows), scroll - step));
        return true;
    }
}
