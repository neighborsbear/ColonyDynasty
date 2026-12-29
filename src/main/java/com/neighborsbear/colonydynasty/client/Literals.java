package com.neighborsbear.colonydynasty.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** 화면에 그릴 한 줄의 글을 번역 표에서 찾는다. 표의 키는 literal.원문이다. 없으면 그대로 그린다. */
public final class Literals {
    private Literals() {
    }

    /** 그릴 줄을 한글로 바꾼 줄. 저장된 글은 바뀌지 않는다. */
    public static FormattedCharSequence draw(FormattedCharSequence line) {
        StringBuilder text = new StringBuilder();
        Style[] first = new Style[1];
        line.accept((index, style, codePoint) -> {
            if (text.isEmpty()) {
                first[0] = style;
            }
            text.appendCodePoint(codePoint);
            return true;
        });
        if (text.isEmpty()) {
            return line;
        }
        // "좌표: 10 64 20"처럼 뒤에 값이 붙는 줄은 앞말만 바꾼다
        int split = text.indexOf(": ") + 2;
        String key = "literal." + text;
        String head = "literal." + text.substring(0, split < 2 ? 0 : split);
        if (I18n.exists(key)) {
            return FormattedCharSequence.forward(I18n.get(key), first[0]);
        }
        return split > 1 && I18n.exists(head) ? FormattedCharSequence.forward(I18n.get(head) + text.substring(split), first[0]) : line;
    }
}
