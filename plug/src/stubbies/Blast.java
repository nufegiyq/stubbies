package stubbies;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.*;
import org.joml.*;
import java.lang.Math;

/** What is left of him after the bang: his own six pieces tumble, bits of his biome fly out, sparks shoot off. Only for show: the game has already done the damage and the hole. */
final class Blast {
    private static final int LAST = 50, SHRINK = 39; private static final double G = .024, AIR = .93;          // blocks a tick
    private static final Color[] SPARK = {Color.fromRGB(0xFF7A1A), Color.fromRGB(0xFFA024), Color.fromRGB(0xFFC83A), Color.fromRGB(0xFFE66A)};
    /** Blocks the small cubes are made of, and what floats down afterwards. */
    private record Theme(List<Material> cubes, Particle drift, Object data, int much) {}
    private static Theme t(Particle p, Object d, int much, Material... m) { return new Theme(List.of(m), p, d, much); }
    private static Object leaf(int rgb) { return Color.fromRGB(rgb); }
    private static Theme theme(String k) {
        return switch (k) {
            case "plains" -> t(Particle.TINTED_LEAVES, leaf(0x8DB84A), 1, Material.MOSS_BLOCK, Material.HAY_BLOCK, Material.COARSE_DIRT);
            case "forest" -> t(Particle.TINTED_LEAVES, leaf(0x5C9A3A), 2, Material.OAK_LEAVES, Material.OAK_LOG, Material.MOSS_BLOCK);
            case "birch" -> t(Particle.TINTED_LEAVES, leaf(0x86A85A), 2, Material.BIRCH_LOG, Material.BIRCH_LEAVES, Material.BIRCH_LOG);
            case "dark_forest" -> t(Particle.TINTED_LEAVES, leaf(0x3F6E2A), 2, Material.DARK_OAK_LOG, Material.DARK_OAK_LEAVES, Material.RED_MUSHROOM_BLOCK);
            case "pale_garden" -> t(Particle.PALE_OAK_LEAVES, null, 2, Material.PALE_MOSS_BLOCK, Material.PALE_OAK_LOG, Material.PALE_OAK_LEAVES);
            case "cherry" -> t(Particle.CHERRY_LEAVES, null, 3, Material.CHERRY_LEAVES, Material.CHERRY_LOG, Material.CHERRY_LEAVES);
            case "taiga" -> t(Particle.TINTED_LEAVES, leaf(0x3E6B4C), 2, Material.SPRUCE_LEAVES, Material.SPRUCE_LOG, Material.COARSE_DIRT);
            case "jungle" -> t(Particle.TINTED_LEAVES, leaf(0x55A028), 2, Material.JUNGLE_LEAVES, Material.JUNGLE_LOG, Material.MELON);
            case "swamp" -> t(Particle.FALLING_WATER, null, 1, Material.MUD, Material.MOSS_BLOCK, Material.MUD);
            case "savanna" -> t(Particle.TINTED_LEAVES, leaf(0xA89A48), 1, Material.ACACIA_LEAVES, Material.STRIPPED_ACACIA_LOG, Material.HAY_BLOCK);
            case "desert" -> t(Particle.FALLING_DUST, Material.SAND.createBlockData(), 2, Material.SAND, Material.SANDSTONE, Material.SAND);
            case "badlands" -> t(Particle.FALLING_DUST, Material.RED_SAND.createBlockData(), 2, Material.RED_SAND, Material.TERRACOTTA, Material.ORANGE_TERRACOTTA);
            case "snowy" -> t(Particle.SNOWFLAKE, null, 3, Material.SNOW_BLOCK, Material.PACKED_ICE, Material.SNOW_BLOCK);
            case "ocean" -> t(Particle.FALLING_WATER, null, 3, Material.PRISMARINE, Material.DARK_PRISMARINE, Material.BRAIN_CORAL_BLOCK);
            case "lush_caves" -> t(Particle.FALLING_SPORE_BLOSSOM, null, 2, Material.MOSS_BLOCK, Material.FLOWERING_AZALEA_LEAVES, Material.CLAY);
            case "dripstone" -> t(Particle.FALLING_DUST, Material.DRIPSTONE_BLOCK.createBlockData(), 1, Material.DRIPSTONE_BLOCK, Material.STONE, Material.GRANITE);
            case "yellow" -> t(null, null, 0, Material.YELLOW_WOOL); case "orange" -> t(null, null, 0, Material.ORANGE_WOOL); case "blue" -> t(null, null, 0, Material.BLUE_WOOL);
            default -> t(null, null, 0, Material.LIME_WOOL, Material.GREEN_WOOL);
        };
    }
    private static final class Bit { String name; ItemDisplay d; Vector3f mid, half; Quaternionf rot, flat; Vector3f axis; float spin, size, sent = -1; double x, y, z, vx, vy, vz, ground; int shrink; boolean rest; Vector3f lastPos; Quaternionf lastRot; }

    private final Plugin plugin; private final World world; private final Location at; private final Entity anchor; private final List<Player> near, phone; private final Theme theme; private final java.util.Random r = new java.util.Random(); private final List<Bit> bits = new ArrayList<>(); private final boolean light; private final java.io.PrintStream trace; private int age;

    /** at: where his pieces are counted from. light: many are going off at once, so leave the cubes out. */
    Blast(Plugin plugin, Location at, Entity anchor, Map<String, ItemDisplay> parts, Map<String, Rig.Pose> pose, Vector3f size, Rig rig, String look, List<Player> near, List<Player> phone, boolean light, java.io.PrintStream trace) {
        this.plugin = plugin; this.at = at; world = at.getWorld(); this.anchor = anchor; this.near = near; this.phone = phone; this.light = light; this.trace = trace; theme = theme(look);
        double turn = r.nextDouble() * 360;
        parts.forEach((n, d) -> {
            Rig.Mid m = rig.mids.get(n.startsWith("leg") ? "leg" : n); Rig.Pose p = pose.get(n); Bit b = new Bit(); b.name = n; b.d = d; b.mid = m.mid(); b.half = m.half(); b.rot = new Quaternionf(p.rot()); b.size = 1; b.shrink = SHRINK;
            Vector3f c = p.rot().transform(new Vector3f(b.mid).mul(size)).add(p.pos()); b.x = c.x; b.y = Math.max(c.y, .13); b.z = c.z;
            double a, out, up;
            if (n.startsWith("leg")) { a = Math.atan2(c.z, c.x) + rnd(-.25, .25); out = rnd(.12, .16); up = rnd(.13, .19); }
            else if (n.equals("head")) { a = Math.toRadians(turn); out = rnd(.05, .09); up = rnd(.23, .27); }
            else { a = Math.toRadians(turn + 180 + rnd(-50, 50)); out = rnd(.05, .08); up = rnd(.13, .17); }
            push(b, a, out, up, (float) rnd(9, 15)); bits.add(b);
        });
    }
    private double rnd(double a, double b) { return a + r.nextDouble() * (b - a); }
    private void push(Bit b, double a, double out, double up, float spin) { b.vx = Math.cos(a) * out; b.vz = Math.sin(a) * out; b.vy = up; b.axis = new Vector3f((float) Math.sin(a), (float) rnd(-.4, .4), (float) -Math.cos(a)).normalize(); b.spin = (float) Math.toRadians(-spin); }
    private void cubes() {
        for (int i = 0; i < 14; i++) {
            Bit b = new Bit(); b.name = "cube" + i; b.size = (float) rnd(.09, .17); b.mid = new Vector3f(); b.half = new Vector3f(.5f * b.size); b.rot = new Quaternionf().rotationYXZ((float) rnd(0, 6), (float) rnd(0, 6), 0); b.shrink = 18 + r.nextInt(16);
            double a = i * 2.4 + rnd(-.3, .3); b.x = Math.cos(a) * .2; b.y = rnd(.4, 1); b.z = Math.sin(a) * .2; push(b, a, rnd(.05, .18), rnd(.1, .27), (float) rnd(12, 25)); Material m = theme.cubes.get(i % theme.cubes.size());
            b.d = world.spawn(at, ItemDisplay.class, d -> { Body.base(d); d.setItemStack(new ItemStack(m)); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); d.setInterpolationDuration(0); d.setTransformation(form(b, b.size)); });
            if (trace != null) trace.println("0 " + b.name + "=" + m + " 0 " + b.x + " " + b.y + " " + b.z + " 0 0 0 1 " + b.size);
            for (Player p : near) p.showEntity(plugin, b.d); bits.add(b);
        }
    }
    /** Sparks at once, then whatever belongs to his biome floating down. */
    private void sparks() {
        List<Player> all = new ArrayList<>(near); all.addAll(phone); Location c = at.clone().add(0, .7, 0);
        for (int i = 0; i < (light ? 12 : 36); i++) {
            double a = r.nextDouble() * Math.PI * 2, up = rnd(-.15, 1), flat = Math.sqrt(Math.max(0, 1 - up * up)), far = rnd(1.3, 3.2); Color k = SPARK[r.nextInt(SPARK.length)]; int time = 5 + r.nextInt(6);
            Location from = c.clone().add(Math.cos(a) * flat * .4, up * .4, Math.sin(a) * flat * .4), to = c.clone().add(Math.cos(a) * flat * far, up * far, Math.sin(a) * flat * far);
            for (Player p : all) p.spawnParticle(Particle.TRAIL, from, 1, 0, 0, 0, 0, new Particle.Trail(to, k, time));
        }
        for (Player p : all) p.spawnParticle(Particle.LAVA, c, 5, .3, .2, .3, 0);          // the few that fly in an arc
        for (Player p : phone) for (Material m : theme.cubes) p.spawnParticle(Particle.BLOCK, c, 14, .4, .4, .4, .15, m.createBlockData());
    }
    private void drift() {
        if (theme.drift == null || age < 2 || age > 14) return;
        for (int i = 0; i < theme.much; i++) { double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * 1.8; Location l = at.clone().add(Math.cos(a) * d, rnd(.8, 2.1), Math.sin(a) * d); for (var who : List.of(near, phone)) for (Player p : who) p.spawnParticle(theme.drift, l, 1, 0, 0, 0, 0, theme.data); }
    }
    private Transformation form(Bit b, float s) { Vector3f p = new Vector3f((float) b.x, (float) b.y, (float) b.z).sub(b.rot.transform(new Vector3f(b.mid).mul(s))); return new Transformation(p, new Quaternionf(b.rot), new Vector3f(s), new Quaternionf()); }

    /** The top of whatever is solid at this spot, or NaN. Never loads a chunk. */
    private double top(double x, double y, double z) {
        double X = at.getX() + x, Y = at.getY() + y, Z = at.getZ() + z; int bx = (int) Math.floor(X), by = (int) Math.floor(Y), bz = (int) Math.floor(Z); if (!world.isChunkLoaded(bx >> 4, bz >> 4)) return Double.NaN;
        Block k = world.getBlockAt(bx, by, bz); if (k.isPassable()) return Double.NaN;
        for (BoundingBox q : k.getCollisionShape().getBoundingBoxes()) if (q.contains(X - bx, Y - by, Z - bz) || X - bx >= q.getMinX() && X - bx <= q.getMaxX() && Z - bz >= q.getMinZ() && Z - bz <= q.getMaxZ() && Y - by >= q.getMinY() && Y - by <= q.getMaxY()) return by + q.getMaxY() - at.getY();
        return Double.NaN;
    }
    /** Turned the least it takes to lie on one of its sides. */
    private static Quaternionf settle(Quaternionf q) {
        Vector3f best = null; for (Vector3f a : List.of(new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1))) { Vector3f v = q.transform(a); if (best == null || Math.abs(v.y) > Math.abs(best.y)) best = v; }
        return new Quaternionf().rotationTo(best, new Vector3f(0, Math.signum(best.y), 0)).mul(q);
    }
    /** How far his middle is above his underside, the way he is turned now. */
    private static double under(Quaternionf q, Vector3f h) { return Math.abs(q.transform(new Vector3f(h.x, 0, 0)).y) + Math.abs(q.transform(new Vector3f(0, h.y, 0)).y) + Math.abs(q.transform(new Vector3f(0, 0, h.z)).y); }

    boolean tick() {
        if (++age > LAST) { remove(); return false; }
        near.removeIf(p -> !p.isOnline() || p.getWorld() != world); phone.removeIf(p -> !p.isOnline() || p.getWorld() != world);
        if (age == 1) { if (!light && !near.isEmpty()) cubes(); sparks(); } drift();
        for (Bit b : bits) {
            if (b.d == null) continue;
            float s = b.size * Math.max(0, Math.min(1, 1 - (age - b.shrink) / 10f)); if (s <= 0) { b.d.remove(); b.d = null; continue; }
            if (b.rest) b.rot = b.rot.equals(b.flat, 1e-3f) ? new Quaternionf(b.flat) : b.rot.slerp(b.flat, .5f);
            else {
                b.vy -= G; b.vx *= AIR; b.vz *= AIR; double nx = b.x + b.vx, nz = b.z + b.vz;
                if (!Double.isNaN(top(nx, b.y, nz))) { b.vx *= -.3; b.vz *= -.3; nx = b.x; nz = b.z; } b.x = nx; b.z = nz;
                b.rot.premul(new Quaternionf().rotationAxis(b.spin, b.axis)); double h = under(b.rot, b.half), ny = b.y + b.vy, floor = b.vy < 0 ? top(b.x, ny - h, b.z) : Double.NaN;
                if (b.vy > 0 && !Double.isNaN(top(b.x, ny + h, b.z))) { b.vy = 0; ny = b.y; }
                if (!Double.isNaN(floor)) { if (b.vy < -.13) { b.vy *= -.3; b.vx *= .5; b.vz *= .5; b.spin *= .5f; } else { b.rest = true; if (b.size == 1) b.shrink = Math.min(b.shrink, age + 9); b.flat = settle(b.rot); } b.ground = floor; ny = floor + h; }
                b.y = ny;
            }
            if (b.rest) b.y = b.ground + under(b.rot, b.half) * s / b.size;
            send(b, s);
        }
        return true;
    }
    /** Never the same pose twice: the game would play the last move again. */
    private void send(Bit b, float s) {
        Transformation f = form(b, s); if (f.getTranslation().equals(b.lastPos) && f.getLeftRotation().equals(b.lastRot) && s == b.sent) return;
        b.lastPos = f.getTranslation(); b.lastRot = f.getLeftRotation(); b.sent = s; b.d.setInterpolationDuration(2); b.d.setInterpolationDelay(0); b.d.setTransformation(f);
        if (trace != null) trace.println(age + " " + b.name + " 2 " + b.lastPos.x + " " + b.lastPos.y + " " + b.lastPos.z + " " + b.lastRot.x + " " + b.lastRot.y + " " + b.lastRot.z + " " + b.lastRot.w + " " + s);
    }
    void remove() { for (Bit b : bits) if (b.d != null) b.d.remove(); bits.clear(); anchor.remove(); }
}
