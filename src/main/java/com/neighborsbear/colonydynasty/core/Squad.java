package com.neighborsbear.colonydynasty.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 분대 하나. 플레이어가 묶은 사람들의 이름과 색이다. 한 사람은 한 분대에만 있다. 마인크래프트와 상관없다. */
public final class Squad {
    /** 이름의 최대 글자 수. */
    public static final int NAME_MAX = 32;
    /** 색의 수. 색 번호는 0부터 이 수보다 작다. */
    public static final int COLORS = 16;

    public final long id;
    public String name;
    public int color;
    /** 분대의 사람 id 목록(정착지와 시민의 사람 UUID). 순서는 넣은 순서다. */
    public final List<UUID> members = new ArrayList<>();

    public Squad(long id, String name, int color) {
        this.id = id;
        this.name = clip(name);
        this.color = Math.floorMod(color, COLORS);
    }

    /** 이름을 다듬는다. 앞뒤 공백을 지우고 32글자까지만 남긴다. 빈 이름이면 "분대"다. */
    public static String clip(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return "분대";
        }
        return trimmed.length() > NAME_MAX ? trimmed.substring(0, NAME_MAX) : trimmed;
    }

    public boolean has(UUID person) {
        return members.contains(person);
    }

    /** 사람을 넣는다. 이미 있으면 아무것도 하지 않는다. */
    public void add(UUID person) {
        if (person != null && !members.contains(person)) {
            members.add(person);
        }
    }

    public void remove(UUID person) {
        members.remove(person);
    }
}
