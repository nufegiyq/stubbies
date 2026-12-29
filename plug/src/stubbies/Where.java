package stubbies;
import java.util.*;
import org.bukkit.Location;

/** Which coat a wild one wears: the one of the biome he appears in, plain green where there is none. Yellow, orange and blue only come when called. */
final class Where {
    private static final Map<String, String> COAT = new HashMap<>();
    private static void put(String look, String... biomes) { for (String b : biomes) COAT.put(b, look); }
    static {
        put("plains", "plains", "sunflower_plains", "meadow"); put("forest", "forest", "flower_forest", "windswept_forest"); put("birch", "birch_forest", "old_growth_birch_forest"); put("dark_forest", "dark_forest");
        put("pale_garden", "pale_garden"); put("cherry", "cherry_grove"); put("taiga", "taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga"); put("jungle", "jungle", "sparse_jungle", "bamboo_jungle");
        put("swamp", "swamp", "mangrove_swamp"); put("savanna", "savanna", "savanna_plateau", "windswept_savanna"); put("desert", "desert"); put("badlands", "badlands", "eroded_badlands", "wooded_badlands");
        put("snowy", "snowy_plains", "snowy_taiga", "ice_spikes", "snowy_slopes", "frozen_peaks", "jagged_peaks", "grove", "snowy_beach", "frozen_river");
        put("ocean", "ocean", "deep_ocean", "warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "cold_ocean", "deep_cold_ocean", "frozen_ocean", "deep_frozen_ocean", "beach", "stony_shore"); put("lush_caves", "lush_caves"); put("dripstone", "dripstone_caves");
    }
    static String look(String biome) { return COAT.getOrDefault(biome, "green"); }
    static String look(Location l) { return look(l.getBlock().getBiome().getKey().getKey()); }
}
