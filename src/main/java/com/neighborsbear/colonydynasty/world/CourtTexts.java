package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.CourtEvent.Choice;
import com.neighborsbear.colonydynasty.core.CourtEvent.Effect;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 궁정 사건의 답을 설명하는 글. 사건 창과 왕국 화면이 같이 쓴다. names는 사건에 나오는 사람들의 이름이다. */
public final class CourtTexts {
    private CourtTexts() {
    }

    /** 버튼 옆의 짧은 설명: 드는 금괴와 성공 확률. */
    public static Component price(Choice choice) {
        MutableComponent line = Component.empty();
        if (choice.gold() > 0) {
            line.append(Component.translatable("gui.colonydynasty.court.gold", Money.gold(choice.gold())));
        }
        if (choice.chance() < 1) {
            line.append(choice.gold() > 0 ? "  " : "").append(Component.translatable("gui.colonydynasty.court.chance", Math.round(choice.chance() * 100)));
        }
        return line;
    }

    public static Component details(Choice choice, List<String> names, double[] shrink) {
        if (choice.chance() >= 1) {
            return effects(choice, true, names, shrink, null);
        }
        return Component.translatable("gui.colonydynasty.court.good").append("\n").append(effects(choice, true, names, shrink, null))
                .append("\n").append(Component.translatable("gui.colonydynasty.court.bad")).append("\n").append(effects(choice, false, names, shrink, null));
    }

    /** 미리보기 위신. 깎일 때만 줄며, DynastyService.lose처럼 가문을 대표하는 사람의 카리스마와 가족 몫이 차례로 막아 준다. shrink는 그 둘이다. */
    static int shown(int prestige, double[] shrink) {
        return prestige >= 0 ? prestige : -(int) Math.round(Math.round(-prestige * (1 - shrink[0])) * (1 - shrink[1]));
    }

    /** actual이 있으면 실제로 바뀐 위신이고, 없으면 미리보기다. */
    public static Component effects(Choice choice, boolean good, List<String> names, double[] shrink, Integer actual) {
        Effect effect = choice.effect(good);
        List<Component> parts = new ArrayList<>();
        if (effect.prestige() != 0) {
            parts.add(effect("prestige", signed(actual != null ? actual : shown(effect.prestige(), shrink))));
        }
        for (int i = 0; i < names.size(); i++) {
            if (effect.opinion(i) != 0) {
                parts.add(effect("opinion", names.get(i), signed(effect.opinion(i))));
            }
        }
        if (effect.levels() != 0) {
            parts.add(effect(effect.levels() > 0 ? "levels" : "weak", names.get(0), signed(effect.levels())));
        }
        if (effect.days() != 0) {
            parts.add(effect("days", names.get(0), effect.days()));
        }
        if (good && choice.growth() != null) {
            if (choice.growth().aptitude() != null) {
                parts.add(effect("learn", names.get(0), Component.translatable("aptitude.colonydynasty." + choice.growth().aptitude().key()), signed(choice.growth().points())));
            }
            if (choice.growth().nature() != null) {
                parts.add(effect("nature", names.get(0), Component.translatable("personality.colonydynasty." + choice.growth().nature().key())));
            }
        }
        if (choice.act() == CourtEvent.Act.NAME_HEIR) {
            parts.add(effect("heir", names.get(0)));
        } else if (choice.act() == CourtEvent.Act.REMARRY) {
            parts.add(effect("remarry", names.get(0), names.get(2)));
        } else if (choice.act() != CourtEvent.Act.NONE) {
            parts.add(effect(choice.act().name().toLowerCase(Locale.ROOT), names.get(0)));
        }
        if (parts.isEmpty()) {
            return effect("none");
        }
        MutableComponent all = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            all.append(i == 0 ? "" : "\n").append(parts.get(i));
        }
        return all;
    }

    private static MutableComponent effect(String key, Object... args) {
        return Component.translatable("gui.colonydynasty.court.effect." + key, args);
    }

    private static String signed(int value) {
        return String.format("%+d", value);
    }
}
