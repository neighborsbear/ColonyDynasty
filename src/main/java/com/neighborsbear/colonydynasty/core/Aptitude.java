package com.neighborsbear.colonydynasty.core;

import java.util.Locale;
import java.util.Set;

/** 재능. MineColonies의 능력 여러 개를 하나로 묶는다. */
public enum Aptitude {
    MIGHT("Athletics", "Strength", "Stamina"),
    FINESSE("Dexterity", "Agility", "Focus"),
    LEARNING("Knowledge", "Intelligence", "Mana"),
    WIT("Creativity", "Adaptability");

    public static final int COUNT = values().length;

    private final Set<String> skills;

    Aptitude(String... skills) {
        this.skills = Set.of(skills);
    }

    /** MineColonies 능력 이름에 해당하는 재능. 모르는 능력이면 WIT로 본다. */
    public static Aptitude ofSkill(String skillName) {
        for (Aptitude aptitude : values()) {
            if (aptitude.skills.contains(skillName)) {
                return aptitude;
            }
        }
        return WIT;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
