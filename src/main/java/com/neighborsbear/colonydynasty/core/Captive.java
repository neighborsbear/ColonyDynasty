package com.neighborsbear.colonydynasty.core;

import java.util.UUID;

/**
 * 전투에서 잡힌 이웃의 병사나 통치자.
 *
 * @param land   잡힌 사람이 나온 이웃
 * @param name   이름. 병사는 "소속 병사" 같은 이름이다
 * @param person 통치자의 사람 id. 병사면 null
 * @param female 여성인지
 * @param captor 잡은 플레이어
 * @param day    잡힌 날
 * @param ruler  통치자인지
 */
public record Captive(UUID land, String name, UUID person, boolean female, UUID captor, long day, boolean ruler) {
}
