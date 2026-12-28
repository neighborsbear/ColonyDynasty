package com.neighborsbear.colonydynasty.core;

import java.util.List;

/** 연대기의 한 줄. 세대가 지나도 남는다. place는 어느 정착지나 이웃의 이야기인지, args는 이름처럼 바뀌지 않는 글이다. */
public record Story(long day, String key, String place, List<String> args) {
}
