package com.neighborsbear.colonydynasty.core;

import com.neighborsbear.colonydynasty.world.KoreanNames;
import java.util.Random;

/** 이웃 사람과 마을의 이름. 같은 시드면 언제나 같은 이름이다. 한국어를 켜면 같은 자리의 한글 표기가 나온다. */
public final class Names {
    /** 이름 언어 설정. AUTO는 싱글플레이면 게임의 언어를, 전용 서버면 영어를 따른다. */
    public enum Tongue { AUTO, ENGLISH, KOREAN }

    private static final String[] MEN = ("Alaric Bertram Cedric Dorian Edmund Fabian Gareth Hadrian Ivor Jasper Kendrick Leofric Magnus Nigel Osric Percival Quentin Roland Stefan Tristan "
            + "Ulric Vincent Walter Yorick Aldous Baldwin Conrad Desmond Everard Florian Gideon Hugo Ingram Joscelin Lambert Mortimer Norbert Orson Rufus Silas").split(" ");
    private static final String[] WOMEN = ("Adela Beatrix Cecily Dorothea Eleanor Felicia Gwendolyn Helena Isolde Juliana Katherine Lucinda Matilda Nicolette Ottilie Philippa Rosamund Sybil Thea "
            + "Ursula Viola Winifred Yvette Agnes Blanche Clarice Delphine Emmeline Flora Genevieve Hester Imogen Joan Lavinia Marianne Odette Petra Rowena Sabine Tabitha").split(" ");
    private static final String[] FAMILIES = ("Ashdown Blackwood Carrow Dunmore Elderfield Fairbourne Greystone Harrowgate Ironwood Kestrel Langley Merriweather Northcote Oakhurst Pemberton "
            + "Ravenscroft Silverton Thornbury Underhill Vance Whitlock Yarrow Ambrose Brightwater Coldwell Drake Evergreen Foxglove Goldwin Hawthorne Larkspur Marlowe Nightingale Penrose "
            + "Redfern Stormwell Tidewater Wolfram Winterbourne Briarwood").split(" ");
    private static final String[] HEADS = ("Alder Amber Birch Black Bright Cold Deep Eagle East Elder Fair Frost Gold Green Grey High Iron King Long Lone Mill North Oak Raven Red River Salt Silver "
            + "South Spring Stone Storm Summer Sun Swan Thorn West White Wind Winter").split(" ");
    private static final String[] TAILS = ("bridge brook bury dale fall field ford gate glen haven hill hold holm keep marsh mere moor mouth port reach ridge shore stead ton vale wall watch well wick wood").split(" ");

    /** 한국어 이름을 쓰는지. 서버가 켜질 때와 설정이 바뀔 때 맞춘다. */
    private static volatile boolean korean;

    private Names() {
    }

    public static boolean korean() {
        return korean;
    }

    public static void korean(boolean on) {
        korean = on;
    }

    private static String pick(String[] from, Random random) {
        return from[random.nextInt(from.length)];
    }

    /** 한국어면 표에서 찾은 한글을, 아니면 영어를 그대로 돌려준다. 뽑는 차례는 언어와 상관없이 같다. */
    private static String word(String form, String english) {
        return korean ? KoreanNames.word(form, english) : english;
    }

    public static String family(long seed) {
        return word("dynasty-families", pick(FAMILIES, new Random(seed * 31 + 7)));
    }

    public static String person(long seed, boolean female, String family) {
        return word(female ? "dynasty-women" : "dynasty-men", pick(female ? WOMEN : MEN, new Random(seed * 17 + 3))) + " " + word("dynasty-families", family);
    }

    /** 마을 이름은 앞말과 뒷말을 붙여 쓴다. */
    public static String place(long seed) {
        Random random = new Random(seed * 13 + 5);
        return word("dynasty-heads", pick(HEADS, random)) + word("dynasty-tails", pick(TAILS, random));
    }

    /** 마을 이름의 영어 원문. 저장된 이름이 생성된 이름인지 알아볼 때 쓴다. */
    public static String placeEnglish(long seed) {
        Random random = new Random(seed * 13 + 5);
        return pick(HEADS, random) + pick(TAILS, random);
    }
}
