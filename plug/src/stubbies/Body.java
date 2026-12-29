package stubbies;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.*;
import java.lang.Math;

/** What Java players see: six pieces riding one invisible anchor that follows the real, invisible creeper. */
public final class Body {
    static final String TAG = "stubby_part", NS = "stubbies";
    /** For testing (-Dstubbies.trace=FILE): writes down every pose sent to players, for the one tagged "trace". */
    private static final String FILE = System.getProperty("stubbies.trace"); private static java.io.PrintStream file;
    private java.io.PrintStream trace() { if (FILE == null || !mob.getScoreboardTags().contains("trace")) return null; try { if (file == null) file = new java.io.PrintStream(new java.io.FileOutputStream(FILE), true); } catch (java.io.IOException e) { return null; } return file; }
    private record Sent(Rig.Pose pose, Vector3f size) {}
    private final Plugin plugin; private final Rig rig; private final Creeper mob; private final String look; private final ItemDisplay anchor;
    private final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); private final Map<String, String> items = new HashMap<>(); private final Map<String, Sent> sent = new HashMap<>(); private final Set<UUID> viewers = new HashSet<>();
    private Location last, shown; private double step = Math.random(), go, body, headYaw, headPitch, swell, vx, vz, pace; private int red, dead = -1; private boolean walking, flash;

    public Body(Plugin plugin, Creeper mob, Rig rig, String look) {
        this.plugin = plugin; this.mob = mob; this.rig = rig; this.look = look; last = mob.getLocation(); body = mob.getBodyYaw(); Location at = flat(last); shown = at.clone();
        anchor = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setShadowRadius(.4f); d.setShadowStrength(1); });
        for (Rig.Bone b : rig.bones) if (b.item() != null) {
            items.put(b.name(), b.item()); ItemDisplay part = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setItemStack(item(b.name())); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); });
            parts.put(b.name(), part); anchor.addPassenger(part);
        }
        pose(0);
    }
    private ItemStack item(String n) {
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> { m.setItemModel(new NamespacedKey(NS, look + "_" + items.get(n) + (flash ? "_flash" : ""))); if (red > 0) { var c = m.getCustomModelDataComponent(); c.setColors(List.of(Color.fromRGB(255, 110, 100))); m.setCustomModelDataComponent(c); } });
        return i;
    }
    private void repaint() { parts.forEach((n, d) -> d.setItemStack(item(n))); }
    static void base(ItemDisplay d) { d.setVisibleByDefault(false); d.setPersistent(false); d.setTeleportDuration(2); d.setInterpolationDuration(2); d.setViewRange(.9f); d.addScoreboardTag(TAG); }
    private static Location flat(Location l) { l = l.clone(); l.setYaw(0); l.setPitch(0); return l; }
    private static double wrap(double d) { return ((d % 360) + 540) % 360 - 180; }

    public void show(Player p) { if (viewers.add(p.getUniqueId())) { p.showEntity(plugin, anchor); parts.values().forEach(d -> p.showEntity(plugin, d)); } }
    public void hide(Player p) { if (viewers.remove(p.getUniqueId())) { parts.values().forEach(d -> p.hideEntity(plugin, d)); p.hideEntity(plugin, anchor); } }
    public void remove() { parts.values().forEach(Entity::remove); parts.clear(); anchor.remove(); }
    public void hurt() { boolean was = red > 0; red = 10; if (!was) repaint(); }
    public void die() { dead = 0; }
    /** He went off. His pieces belong to the blast from here on. */
    Blast burst(List<Player> phone, boolean light) {
        var s = new Rig.State(step, go, body, headYaw, headPitch, 1, 0); red = 0; flash = false; repaint(); List<Player> near = new ArrayList<>(); for (UUID u : viewers) if (Bukkit.getPlayer(u) instanceof Player p && p.getWorld().equals(shown.getWorld()) && p.getLocation().distanceSquared(shown) < 48 * 48) near.add(p);
        java.io.PrintStream t = null; if (FILE != null && mob.getScoreboardTags().contains("trace")) try { t = new java.io.PrintStream(new java.io.FileOutputStream(FILE + ".blast"), true); } catch (java.io.IOException e) { }
        Blast b = new Blast(plugin, shown.clone(), anchor, new LinkedHashMap<>(parts), rig.pose(s), Rig.size(s), rig, look, near, phone, light, t); parts.clear(); return b;
    }
    /** Out of ten, how close he is to the bang. The game flashes him on the odd numbers. */
    public static int fuse(Creeper c) { return (int) (Math.clamp(c.getFuseTicks() / Math.max(1.0, c.getMaxFuseTicks() - 2), 0, 1) * 10); }

    /** Returns false once he is gone. */
    public boolean tick() {
        boolean paint = red > 0 && --red == 0;
        if (dead >= 0) { if (++dead > 20) { remove(); return false; } go *= .6; swell *= .6; boolean f = flash; flash = false; if (paint || f) repaint(); pose(2); return true; }
        boolean lit = fuse(mob) % 2 == 1; if (lit != flash) { flash = lit; paint = true; } if (paint) repaint();
        double full = Math.clamp(mob.getFuseTicks() / Math.max(1.0, mob.getMaxFuseTicks() - 2), 0, 1); swell += (full - swell) * .6; if (Math.abs(full - swell) < .01) swell = full;
        Location now = mob.getLocation(); double dx = now.getX() - last.getX(), dz = now.getZ() - last.getZ();
        // Only movement that gets somewhere counts as walking, or his legs would tremble.
        vx += (dx - vx) * .3; vz += (dz - vz) * .3; double speed = Math.hypot(vx, vz); walking = speed > (walking ? .018 : .03);
        double was = body; body = wrap(body + Math.clamp(wrap(mob.getBodyYaw() - body) * .5, -25, 25)); if (Math.abs(wrap(mob.getBodyYaw() - body)) < .1) body = wrap(mob.getBodyYaw());
        double ox = now.getX() - shown.getX(), oz = now.getZ() - shown.getZ(), far = Math.hypot(ox, oz), gone = 0; boolean moved = false;
        if (far > 2 || !now.getWorld().equals(shown.getWorld())) { shown = flat(now); moved = true; }
        else if (far > .001 && (walking || far > .15)) { shown.add(ox * .5, 0, oz * .5); gone = far * .5 * 16; moved = true; }
        if (now.getY() != shown.getY()) { shown.setY(now.getY()); moved = true; }
        if (moved) anchor.teleport(shown);
        if (!mob.isOnGround() && !mob.isInWater()) gone = 0;
        gone += Math.min(1, Math.abs(Math.toRadians(wrap(body - was))) * 4); pace += (gone - pace) * .4; if (pace < .02) pace = 0;
        go += (Math.min(1, pace / 1.2) - go) * .35; if (go < .02) go = 0; if (go > 0) { step += Math.min(.14, pace / Rig.STRIDE); step -= Math.floor(step); }
        headYaw += (Math.clamp(wrap(now.getYaw() - body), -70, 70) - headYaw) * .5; headPitch += (Math.clamp(now.getPitch(), -40, 40) - headPitch) * .5;
        last = now; if (trace() != null) trace().println(Bukkit.getCurrentTick() + " anchor 2 " + shown.getX() + " " + shown.getY() + " " + shown.getZ() + " " + go + " " + pace + " " + body + " " + swell + " " + step);
        if (!viewers.isEmpty()) pose(2);
        return true;
    }
    /** The game replays a piece's last move if it is sent the same pose twice, so still legs would jiggle. */
    private void pose(int ticks) {
        double d = dead < 0 ? 0 : Math.min(1, Math.sqrt(dead / 12.0)); var s = new Rig.State(step, go, body, round(headYaw), round(headPitch), swell, d); Vector3f size = Rig.size(s); var p = rig.pose(s);
        for (var e : parts.entrySet()) {
            Rig.Pose q = p.get(e.getKey()); Sent n = new Sent(q, size); if (n.equals(sent.put(e.getKey(), n))) continue;
            ItemDisplay i = e.getValue(); i.setInterpolationDuration(ticks); i.setInterpolationDelay(0); i.setTransformation(new Transformation(q.pos(), q.rot(), size, new Quaternionf()));
            if (trace() != null) trace().println(Bukkit.getCurrentTick() + " " + e.getKey() + " " + ticks + " " + q.pos().x + " " + q.pos().y + " " + q.pos().z + " " + q.rot().x + " " + q.rot().y + " " + q.rot().z + " " + q.rot().w);
        }
    }
    private static double round(double a) { return Math.round(a * 4) / 4.0; }
}
