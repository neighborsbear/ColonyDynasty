package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/** 왕좌를 노리고 일어난 반란. player는 계정의 id다. */
public final class Rebellion {
    /** 왕보다 이만큼은 반란자를 좋아해야 편을 든다. */
    public static final int LOYALTY = 20;

    public final UUID player;
    /** 결판까지 남은 틱. */
    public long ticks;

    public Rebellion(UUID player, long ticks) {
        this.player = player;
        this.ticks = ticks;
    }

    /** 성인 시민이 어느 편인지 센 것. */
    public record Sides(int rebel, int king, int undecided) {
        /** opinions의 한 줄은 {반란자에 대한 호감도, 왕에 대한 호감도}다. */
        public static Sides count(Iterable<int[]> opinions) {
            int rebel = 0;
            int king = 0;
            int undecided = 0;
            for (int[] pair : opinions) {
                if (pair[0] >= LOYALTY && pair[0] > pair[1]) {
                    rebel++;
                } else if (pair[1] > pair[0]) {
                    king++;
                } else {
                    undecided++;
                }
            }
            return new Sides(rebel, king, undecided);
        }

        /** 마음을 정하지 않은 사람은 왕을 따른다. 반란자가 왕가와 이어져 있으면(claim) 어느 쪽도 돕지 않는다. */
        public boolean overthrows(boolean claim) {
            return rebel > king + (claim ? 0 : undecided);
        }
    }
}
