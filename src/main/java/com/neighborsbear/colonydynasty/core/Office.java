package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 왕이 시민에게 맡기는 자리. 맡은 사람의 재능이 높을수록 나라에 도움이 된다. */
public enum Office {
    /** 집사: 세금과 교역의 벌이. */
    STEWARD(Aptitude.LEARNING),
    /** 원수: 전쟁에서의 힘. */
    MARSHAL(Aptitude.MIGHT),
    /** 첩보관: 파벌과 음모를 막고, 이웃의 사정을 알아낸다. */
    SPYMASTER(Aptitude.WIT);

    public final Aptitude aptitude;

    Office(Aptitude aptitude) {
        this.aptitude = aptitude;
    }

    /** 자리가 주는 도움(0~0.5). 재능 40이면 0.2, 100이면 0.5다. 사람이 없으면 0. */
    public static double skill(Person person, Office office) {
        return person == null ? 0 : Math.max(0, Math.min(100, person.genome.effective(office.aptitude))) / 200.0;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Office byKey(String key) {
        for (Office office : values()) {
            if (office.key().equals(key)) {
                return office;
            }
        }
        return null;
    }
}
