package com.neighborsbear.colonydynasty.core;

import java.util.Random;

/** 이웃 사람과 마을의 이름. 같은 시드면 언제나 같은 이름이다. */
public final class Names {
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

    private Names() {
    }

    private static String pick(String[] from, Random random) {
        return from[random.nextInt(from.length)];
    }

    public static String family(long seed) {
        return pick(FAMILIES, new Random(seed * 31 + 7));
    }

    public static String person(long seed, boolean female, String family) {
        return pick(female ? WOMEN : MEN, new Random(seed * 17 + 3)) + " " + family;
    }

    public static String place(long seed) {
        Random random = new Random(seed * 13 + 5);
        return pick(HEADS, random) + pick(TAILS, random);
    }
}
