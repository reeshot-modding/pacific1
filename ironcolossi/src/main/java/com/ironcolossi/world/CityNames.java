package com.ironcolossi.world;

/** Deterministic city names from a structure seed. */
public final class CityNames {
    private static final String[] PRE = {"New ", "Port ", "East ", "West ", "North ", "South ", "Upper ", "Fort ", "Lake ", "", "", "", ""};
    private static final String[] ROOT = {"Halvard", "Ostrel", "Brannock", "Caldera", "Meridian", "Vesk", "Ardent", "Corran", "Thessaly",
            "Wexford", "Kalloway", "Dunmere", "Sorrento", "Elmshade", "Graywater", "Ironvale", "Harrowgate", "Lindqvist", "Marrow",
            "Pelham", "Redcliff", "Saltmarsh", "Tamsin", "Varrow", "Whitlock", "Ystad", "Zellen", "Ashford", "Bellmont", "Cobalt"};
    private static final String[] POST = {"", "", "", " City", " Bay", " Heights", " Harbor", "ton", "burg", " Point"};

    private CityNames() {}

    public static String name(long seed) {
        long h = CityPiece.mix(seed ^ 0x9e3779b97f4a7c15L);
        String pre = PRE[(int) Math.floorMod(h, (long) PRE.length)];
        String root = ROOT[(int) Math.floorMod(h >>> 8, (long) ROOT.length)];
        String post = POST[(int) Math.floorMod(h >>> 20, (long) POST.length)];
        if (post.equals("ton") || post.equals("burg")) pre = "";
        return pre + root + post;
    }
}
