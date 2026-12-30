package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 인장의 무늬. 바탕색 하나와 층의 목록이다. 색은 DyeColor의 번호(0~15)이고,
 * 무늬는 PATTERNS의 이름이다. 무늬의 차례가 그림(아틀라스)의 칸 번호다.
 */
public record Seal(int base, List<Layer> layers) {
    /** 바닐라 배너와 같은 최대 층 수. */
    public static final int MAX_LAYERS = 16;

    /** 무늬 이름의 차례. 여기서 바꾸면 cfg/tools/signet.py의 목록도 같게 바꾼다. */
    public static final List<String> PATTERNS = List.of(
            "top_half", "bottom_half", "left_half", "right_half",
            "corner_tl", "corner_tr", "corner_bl", "corner_br",
            "h_top", "h_mid", "h_bottom", "v_left", "v_mid", "v_right",
            "cross", "saltire", "slash_a", "slash_b",
            "tri_top", "tri_bottom", "tri_left", "tri_right",
            "rhombus", "dot", "border", "scalloped", "bricks", "stripes", "fade_up", "fade_down",
            "tower", "tree", "ship", "horse", "deer", "crow", "fish", "wheat",
            "star", "sun", "moon", "mountain", "key", "hammer", "swords", "shield",
            "flower", "acorn", "anchor", "fire", "wave", "horn", "bridge", "bee");

    /** 이 차례부터 문양(상징)이다. 그 앞은 띠와 모양이다. */
    public static final int EMBLEM_FROM = 30;

    /** 기본 무늬에 쓰는 띠. 문양과 겹치지 않는 가장자리 모양만 고른다. */
    private static final List<String> BANDS = List.of("border", "h_top", "h_bottom", "v_left", "v_right");

    /** 기본 무늬의 색 짝(바탕, 무늬). 색 차이가 큰 것만 고른다. */
    private static final int[][] PAIRS = {
            {0, 15}, {15, 4}, {11, 4}, {14, 0}, {13, 4}, {12, 0}, {7, 4}, {9, 14}, {10, 4}, {3, 15}
    };

    /** DyeColor 번호의 RGB. 바닐라 염료 색과 같다. */
    private static final int[] RGB = {
            0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    /** 무늬 한 층. */
    public record Layer(String pattern, int dye) {
    }

    public Seal {
        layers = List.copyOf(layers);
    }

    /** 색 번호의 RGB. 범위 밖이면 흰색이다. */
    public static int rgb(int dye) {
        return dye >= 0 && dye < RGB.length ? RGB[dye] : RGB[0];
    }

    /** 범위 밖의 색과 모르는 무늬를 뺀다. 층은 16개까지만 남긴다. */
    public Seal check() {
        int base = base() >= 0 && base() < RGB.length ? base() : 0;
        List<Layer> kept = new ArrayList<>();
        for (Layer layer : layers) {
            if (kept.size() < MAX_LAYERS && PATTERNS.contains(layer.pattern()) && layer.dye() >= 0 && layer.dye() < RGB.length) {
                kept.add(layer);
            }
        }
        return new Seal(base, kept);
    }

    /** 씨앗으로 정한 기본 무늬. 같은 씨앗이면 언제나 같다. 바탕과 무늬의 색이 다른 짝에서 고른다. */
    public static Seal wild(long seed) {
        Random random = new Random(seed);
        int[] pair = PAIRS[random.nextInt(PAIRS.length)];
        String band = BANDS.get(random.nextInt(BANDS.size()));
        String emblem = PATTERNS.get(EMBLEM_FROM + random.nextInt(PATTERNS.size() - EMBLEM_FROM));
        return new Seal(pair[0], List.of(new Layer(band, pair[1]), new Layer(emblem, pair[1])));
    }
}
