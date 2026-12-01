package io.github.heatwaveqc.tyr.prefab;
import com.google.gson.Gson;
import java.util.*;
import java.util.regex.Pattern;
/** Plain data contract, independent of Minecraft. */
public final class CatalogManifest {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+:[a-z0-9_/-]+");
    private static final Pattern FILE = Pattern.compile("[a-zA-Z0-9_-]+\\.gz");
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern IMAGE = Pattern.compile("[a-z0-9_-]+:textures/[a-z0-9_/-]+\\.png");
    public record House(String id, String name, String file, String sha256, String picture, boolean preserveOmitted, MineShaft mineShaft) {}
    /** Signed offsets relative to the authored catalog anchor, not absolute world coordinates. */
    public record MineShaft(int[] hatch, int[] bottomLadder, String ladderFacing, boolean includeChest) {
        public boolean valid() {
            return bounded(hatch) && bounded(bottomLadder)
                && hatch[0]==bottomLadder[0] && hatch[2]==bottomLadder[2]
                && hatch[1]>bottomLadder[1] && hatch[1]-bottomLadder[1]<=32
                && Set.of("north","east","south","west").contains(ladderFacing);
        }
        private static boolean bounded(int[] pos) {
            return pos!=null && pos.length==3 && Arrays.stream(pos).allMatch(x->x>=-256 && x<=256);
        }
    }
    private record Manifest(int schema, List<House> houses) {}
    public static List<House> parse(String json) {
        Manifest m = new Gson().fromJson(json, Manifest.class);
        if (m == null || m.schema != 1 || m.houses == null || m.houses.size() > 256)
            throw new IllegalArgumentException("Expected schema 1 and at most 256 houses");
        Set<String> ids = new HashSet<>();
        for (House h : m.houses) {
            if (h == null || h.id == null || !ID.matcher(h.id).matches() || h.id.length() > 128
                || !ids.add(h.id) || h.name == null || h.name.isBlank() || h.name.length() > 80
                || h.file == null || !FILE.matcher(h.file).matches()
                || h.sha256 == null || !HASH.matcher(h.sha256).matches()
                || h.picture == null || !IMAGE.matcher(h.picture).matches()
                || (h.mineShaft != null && !h.mineShaft.valid()))
                throw new IllegalArgumentException("Invalid or duplicate house entry: " + h);
        }
        return List.copyOf(m.houses);
    }
    private CatalogManifest() {}
}
