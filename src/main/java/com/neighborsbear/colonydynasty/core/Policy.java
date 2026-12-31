package com.neighborsbear.colonydynasty.core;

/**
 * 플레이어의 제도. 병역과 세금을 마지막으로 바꾼 날을 함께 적어 3일이 지나야 다시 바꾸게 한다. 계승법은 집안(House)에 있고 바꾼 날만 여기 둔다.
 *
 * @param conscription 병역 제도
 * @param tax          세금의 세기
 * @param conscriptDay 병역을 마지막으로 바꾼 날
 * @param taxDay       세금을 마지막으로 바꾼 날
 * @param lawDay       계승법을 마지막으로 바꾼 날
 */
public record Policy(Conscription conscription, Levy tax, long conscriptDay, long taxDay, long lawDay) {
    /** 제도를 바꾼 뒤 다시 바꿀 수 있을 때까지의 날. */
    public static final int WAIT = 3;
    /** 한 번도 바꾸지 않았을 때의 날. 언제나 기다릴 날이 지났다. */
    public static final long NEVER = -1_000_000L;
    public static final Policy DEFAULT = new Policy(Conscription.LEVY, Levy.NORMAL, NEVER, NEVER, NEVER);

    /** 징집된 사람의 기록. until까지 행복이 떨어진다. whole이면 총동원제라 더 떨어진다. */
    public record Draft(long until, boolean whole) {
    }

    /** 날이 day일 때 제도 하나를 다시 바꿀 수 있는지. */
    public static boolean ready(long changed, long today) {
        return today - changed >= WAIT;
    }

    /** 바꿀 수 있을 때까지 남은 날. 지금 바꿀 수 있으면 0이다. */
    public static long left(long changed, long today) {
        return Math.max(0, WAIT - (today - changed));
    }

    public Policy withConscription(Conscription next, long day) {
        return new Policy(next, tax, day, taxDay, lawDay);
    }

    public Policy withTax(Levy next, long day) {
        return new Policy(conscription, next, conscriptDay, day, lawDay);
    }

    public Policy withLaw(long day) {
        return new Policy(conscription, tax, conscriptDay, taxDay, day);
    }
}
