package com.neighborsbear.colonydynasty.world;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** 전투에서 쓰러지거나 붙잡힌 플레이어의 기록. 접속을 끊거나 서버가 꺼져도 남는다. */
public final class Jail {
    /** 쓰러지거나 붙잡힌 곳의 이웃. */
    public final UUID land;
    /** 쓰러진 때(게임 시간). 붙잡힌 뒤에는 붙잡힌 때다. */
    public long since;
    /** 붙잡혔는지. 아직 쓰러져 있으면 거짓이다. */
    public boolean captured;
    /** 마지막으로 탈출을 시도한 날. */
    public long lastTry = -1;
    /** 마지막으로 부하들이 구하러 온 날. */
    public long lastRescue = -1;
    /** 붙잡힐 때 전장에 남아 있던 병사 수. 구출 확률에 쓴다. */
    public int guards;
    /** 몸값(금). */
    public int ransom;
    /** 일으켜 줄 병사가 붙어 있던 틱. */
    public int aid;
    /** 붙잡으려는 적이 붙어 있던 틱. */
    public int threat;
    /** 붙잡힌 뒤 접속해 있던 틱. 사흘이면 이웃이 풀어 준다. */
    public long served;
    /** 플레이어끼리의 싸움에서 쓰러진 기록이면 참. 이웃의 땅은 쓰지 않고 붙잡히지도 않는다(저장함). */
    public boolean rival;
    /** 가둬 둔 자리. */
    public int x;
    public int y;
    public int z;

    public Jail(UUID land, long since) {
        this.land = land;
        this.since = since;
    }

    CompoundTag write(UUID player) {
        CompoundTag t = new CompoundTag();
        t.putUUID("player", player);
        if (land != null) {
            t.putUUID("land", land);
        }
        t.putBoolean("rival", rival);
        t.putLong("since", since);
        t.putBoolean("captured", captured);
        t.putLong("lastTry", lastTry);
        t.putLong("lastRescue", lastRescue);
        t.putInt("guards", guards);
        t.putInt("ransom", ransom);
        t.putInt("aid", aid);
        t.putInt("threat", threat);
        t.putLong("served", served);
        t.putInt("x", x);
        t.putInt("y", y);
        t.putInt("z", z);
        return t;
    }

    static Jail read(CompoundTag t) {
        Jail jail = new Jail(t.hasUUID("land") ? t.getUUID("land") : null, t.getLong("since"));
        jail.rival = t.getBoolean("rival");
        jail.captured = t.getBoolean("captured");
        jail.lastTry = t.getLong("lastTry");
        jail.lastRescue = t.getLong("lastRescue");
        jail.guards = t.getInt("guards");
        jail.ransom = t.getInt("ransom");
        jail.aid = t.getInt("aid");
        jail.threat = t.getInt("threat");
        jail.served = t.getLong("served");
        jail.x = t.getInt("x");
        jail.y = t.getInt("y");
        jail.z = t.getInt("z");
        return jail;
    }
}
