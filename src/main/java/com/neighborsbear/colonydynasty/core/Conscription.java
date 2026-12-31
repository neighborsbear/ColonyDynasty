package com.neighborsbear.colonydynasty.core;

import java.util.Locale;

/** 병역 제도. 전쟁 때 누구를 부르는지 정한다. LEVY가 기본이다. */
public enum Conscription {
    /** 징집제: 어른 남성 시민을 모두 부른다. */
    LEVY,
    /** 총동원제: 어른 시민을 남녀 모두 부른다. */
    UNIVERSAL,
    /** 모병제: 스스로 나선 어른만 부른다. 연구 "모병제"가 끝난 정착지가 있어야 고를 수 있다. */
    VOLUNTEER,
    /** 상비군만: 경비병과 치료사만 부른다. */
    GUARDS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Conscription byKey(String key) {
        for (Conscription conscription : values()) {
            if (conscription.key().equals(key)) {
                return conscription;
            }
        }
        return LEVY;
    }
}
