package com.neighborsbear.colonydynasty.core;

import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 여럿 고르기의 셈. 화면의 칸과 상자, 범위를 사람 번호의 집합으로 바꾼다. 마인크래프트와 상관없다. */
public final class Picking {
    /** 고르는 방식. REPLACE는 새로 고르기, ADD는 더하기(Shift), REMOVE는 빼기(Ctrl). */
    public enum Mode {
        REPLACE, ADD, REMOVE
    }

    /** 화면의 칸 하나. 사람 번호 id와 왼쪽 위 좌표 x, y, 너비 w, 높이 h를 가진다. */
    public record Cell(long id, int x, int y, int w, int h) {
        /** 상자와 겹치는지. 닿기만 해도 겹친다. */
        public boolean touches(int x0, int y0, int x1, int y1) {
            return x < x1 && x + w > x0 && y < y1 && y + h > y0;
        }
    }

    private Picking() {
    }

    /** 상자 안(또는 닿은) 칸의 사람 번호. 상자는 두 모서리 어느 쪽이 먼저든 된다. */
    public static Set<Long> inBox(List<Cell> cells, int ax, int ay, int bx, int by) {
        int x0 = Math.min(ax, bx);
        int y0 = Math.min(ay, by);
        int x1 = Math.max(ax, bx) + 1;
        int y1 = Math.max(ay, by) + 1;
        Set<Long> hit = new HashSet<>();
        for (Cell cell : cells) {
            if (cell.touches(x0, y0, x1, y1)) {
                hit.add(cell.id());
            }
        }
        return hit;
    }

    /** 마지막으로 누른 사람 from부터 to까지, 보이는 차례대로. from이 보이지 않으면 to만 고른다. */
    public static Set<Long> range(List<Long> visible, long from, long to) {
        Set<Long> hit = new HashSet<>();
        int a = visible.indexOf(from);
        int b = visible.indexOf(to);
        if (a < 0 || b < 0) {
            if (b >= 0) {
                hit.add(to);
            }
            return hit;
        }
        for (int i = Math.min(a, b); i <= Math.max(a, b); i++) {
            hit.add(visible.get(i));
        }
        return hit;
    }

    /** 고른 집합 current에 hit를 방식에 따라 합친다. 새 집합을 돌려준다. */
    public static <T> Set<T> apply(Set<T> current, Set<T> hit, Mode mode) {
        Set<T> next = new LinkedHashSet<>(mode == Mode.REPLACE ? Set.of() : current);
        switch (mode) {
            case REPLACE, ADD -> next.addAll(hit);
            case REMOVE -> next.removeAll(hit);
        }
        return next;
    }

    /** 한 사람을 누른 것: 고르지 않았으면 넣고, 고른 것이면 뺀다. */
    public static <T> Set<T> toggle(Set<T> current, T id) {
        Set<T> next = new LinkedHashSet<>(current);
        if (!next.remove(id)) {
            next.add(id);
        }
        return next;
    }

    /** 보이는 사람 모두. */
    public static Set<Long> all(List<Long> visible) {
        return new HashSet<>(new ArrayList<>(visible));
    }

    /** 화면 좌표 y를 목록 안의 좌표로 바꾼다. 스크롤해도 상자 시작점이 목록과 함께 움직이게 하려고 시작점은 이 좌표로 저장한다. */
    public static int inContent(int screenY, int scroll) {
        return screenY + scroll;
    }
}
