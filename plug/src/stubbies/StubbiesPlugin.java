package stubbies;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import io.papermc.paper.event.player.*;
import net.kyori.adventure.util.TriState;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.*;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.command.*;
import org.bukkit.craftbukkit.entity.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.*;
import org.bukkit.util.Vector;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.type.*;

/** Stubbies: short creepers, four plain colors and one coat for each of 16 kinds of biome. Underneath is always a real creeper, made invisible and a quarter smaller; the game decides how it walks, hisses, blows up and dies. */
public class StubbiesPlugin extends JavaPlugin implements Listener {
    private static final UUID PACK = UUID.fromString("5b1d8c34-6f27-4ea9-93c0-e27a41d86b95");
    private static final int PORT = Integer.getInteger("stubbies.port", 8795);          // only reachable from this computer
    private static final String TAG = "stubby";
    private static final class One { Creeper mob; Body body; String look; boolean wild; byte flags; int state = -1; final Map<UUID, Integer> plain = new HashMap<>(); }
    private final Map<UUID, One> all = new LinkedHashMap<>(); private final List<Body> dead = new ArrayList<>(); private final List<Blast> blasts = new ArrayList<>(); private final Map<UUID, String> ids = new ConcurrentHashMap<>();      // the Geyser extension reads this
    private final Set<UUID> hasPack = new HashSet<>(); private final Random r = new Random(); private Rig rig; private NamespacedKey key; private HttpServer web; private byte[] pack, hash; private volatile String packUrl; private EntityDataAccessor<Byte> flagSlot; private boolean natural; private double chance; private NamespacedKey small;

    @Override public void onEnable() {
        saveDefaultConfig(); key = new NamespacedKey(this, "color"); small = new NamespacedKey(this, "short"); settings();
        try (var in = new BufferedReader(new InputStreamReader(getResource("rig.txt"))); var z = getResource("stubbies-java.zip")) {
            rig = Rig.read(in.lines().toList()); pack = z.readAllBytes(); hash = MessageDigest.getInstance("SHA-1").digest(pack);
            var f = net.minecraft.world.entity.Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID"); f.setAccessible(true);
            @SuppressWarnings("unchecked") var slot = (EntityDataAccessor<Byte>) f.get(null); flagSlot = slot;
        } catch (Exception e) { throw new IllegalStateException(e); }
        System.getProperties().put("stubbies.ids", ids); getServer().getPluginManager().registerEvents(this, this);
        for (World w : getServer().getWorlds()) back(w.getEntities());
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1); checkPack();
    }
    private void settings() { natural = getConfig().getBoolean("natural", true); chance = Math.clamp(getConfig().getDouble("chance", .25), 0, 1); }
    /** Wild ones stay in the world and are ordinary creepers again without this plugin. */
    @Override public void onDisable() { if (web != null) web.stop(0); for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); if (g.wild) bare(g.mob); else g.mob.remove(); } all.clear(); ids.clear(); dead.forEach(Body::remove); blasts.forEach(Blast::remove); System.getProperties().remove("stubbies.ids"); }

    /** Invisible only for now: the game does not save this, so without the plugin he is an ordinary creeper again, wherever he was saved. */
    private void hide(Creeper z) { z.setInvisible(false); ((CraftCreeper) z).getHandle().setInvisible(true); }
    private void bare(Creeper z) { size(z, false); ((CraftCreeper) z).getHandle().setInvisible(false); z.setInvisible(false); }
    /** Three quarters of a creeper, all round, so what you can hit matches what you see. Not saved with him. */
    private void size(Creeper z, boolean on) { var a = z.getAttribute(Attribute.SCALE); if (a == null) return; a.removeModifier(small); if (on) a.addTransientModifier(new AttributeModifier(small, -.25, AttributeModifier.Operation.ADD_SCALAR)); }
    private One dress(Creeper z, String look, boolean wild) { One g = new One(); g.look = look; g.mob = z; g.wild = wild; hide(z); size(z, true); ids.put(z.getUniqueId(), look); all.put(z.getUniqueId(), g); return g; }
    private void body(One g) { g.body = new Body(this, g.mob, rig, g.look); for (Player p : g.mob.getWorld().getPlayers()) if (pieces(p)) g.body.show(p); }
    private One make(Location at, String look) {
        One[] o = new One[1];
        Creeper z = at.getWorld().spawn(at, Creeper.class, s -> { s.setPersistent(false); s.addScoreboardTag(TAG); s.setDespawnInPeacefulOverride(TriState.FALSE); s.setRemoveWhenFarAway(false); o[0] = dress(s, look != null ? look : any(), false); });
        if (!z.isValid()) { forget(o[0]); return null; }
        body(o[0]); return o[0];
    }
    private String any() { return rig.looks.get(r.nextInt(rig.looks.size())); }
    private void forget(One g) { all.remove(g.mob.getUniqueId()); ids.remove(g.mob.getUniqueId()); }

    // ---- the game's own creepers, when that is switched on
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onSpawn(CreatureSpawnEvent e) {
        if (!natural || e.getEntityType() != EntityType.CREEPER || e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL || !(e.getEntity() instanceof Creeper z) || z.hasPotionEffect(PotionEffectType.INVISIBILITY) || r.nextDouble() >= chance) return;
        String k = Where.look(z.getLocation()); z.getPersistentDataContainer().set(key, PersistentDataType.STRING, k); dress(z, k, true);          // his body comes in the next tick, when he is in the world
    }
    private void back(Collection<? extends Entity> l) {
        for (Entity e : l) {
            if (e.getScoreboardTags().contains(Body.TAG) || e.getScoreboardTags().contains(TAG)) { if (!all.containsKey(e.getUniqueId())) e.remove(); }
            else if (e instanceof Creeper z && !all.containsKey(z.getUniqueId()) && z.getPersistentDataContainer().get(key, PersistentDataType.STRING) instanceof String k) { if (rig.looks.contains(k)) dress(z, k, true); else z.setInvisible(false); }
        }
    }
    @EventHandler public void onLoad(EntitiesLoadEvent e) { back(e.getEntities()); }

    private void tick() {
        dead.removeIf(b -> !b.tick()); blasts.removeIf(b -> !b.tick());
        for (One g : List.copyOf(all.values())) {
            if (!g.mob.isValid()) { if (all.containsKey(g.mob.getUniqueId()) && (g.body != null || !g.mob.isInWorld())) { if (g.body != null) g.body.remove(); forget(g); } continue; }
            if (g.body == null) body(g);
            if (!g.mob.isInvisible()) hide(g.mob);
            g.body.tick();
            byte f = flags(g.mob); int s = Body.fuse(g.mob); boolean news = f != g.flags || s != g.state; g.flags = f; g.state = s;
            for (var it = g.plain.entrySet().iterator(); it.hasNext(); ) {                      // players without the pieces are told he is not invisible
                var e = it.next(); Player p = Bukkit.getPlayer(e.getKey()); if (p == null) { it.remove(); continue; }
                int wait = e.getValue(); if (wait > 0) e.setValue(wait - 1);
                if (news || wait == 9 || wait == 5 || wait == 1) tell(g, p);
            }
        }
    }
    private byte flags(Entity e) { return ((CraftEntity) e).getHandle().getEntityData().get(flagSlot); }
    private void flag(One g, Player p, byte b) { ((CraftPlayer) p).getHandle().connection.send(new ClientboundSetEntityDataPacket(g.mob.getEntityId(), List.of(SynchedEntityData.DataValue.create(flagSlot, b)))); }
    private void tell(One g, Player p) { flag(g, p, (byte) (g.flags & ~0x20)); if (bedrock(p)) Phone.tell(p, g); }
    private static boolean bedrock(Player p) { return Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot") && Phone.uses(p); }
    private static final class Phone {
        static boolean uses(Player p) { return GeyserApi.api().connectionByUuid(p.getUniqueId()) != null; }
        static void tell(Player p, One g) {
            var c = GeyserApi.api().connectionByUuid(p.getUniqueId()); if (c == null) return; var z = c.entities().byJavaId(g.mob.getEntityId()); if (z == null) return; var q = System.getProperties(); int s = Math.max(0, g.state);
            if (q.get("stubbies." + g.look + ".swell") instanceof GeyserIntEntityProperty k) z.updatePropertiesBatched(u -> u.update(k, s));
            z.override(GeyserEntityDataTypes.SCALE, 1f); z.override(GeyserEntityDataTypes.HEIGHT, 1.275f); z.override(GeyserEntityDataTypes.WIDTH, .5f);
        }
    }
    private boolean pieces(Player p) { return hasPack.contains(p.getUniqueId()) && !bedrock(p); }
    @EventHandler public void onTrack(PlayerTrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && !pieces(e.getPlayer())) g.plain.put(e.getPlayer().getUniqueId(), 10); }
    @EventHandler public void onUntrack(PlayerUntrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) g.plain.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void onJoin(PlayerJoinEvent e) { Player p = e.getPlayer(); hasPack.remove(p.getUniqueId()); offerPack(p); }
    private void offerPack(Player p) { String url = packUrl; if (url != null && !bedrock(p)) p.addResourcePack(PACK, url, hash, "This lets you see the stubby creepers properly.", false); }
    /** Only offers the address in config.yml if it really holds the pack this plugin was built with. */
    private void checkPack() {
        String set = getConfig().getString("java-pack-url"), url = set == null ? "" : set.trim(); packUrl = null;
        if (web != null) { web.stop(0); web = null; }
        if (url.isEmpty()) { getLogger().info("No java-pack-url, so Java players see ordinary creepers"); return; }
        if (url.equals("local")) try {
            web = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
            web.createContext("/stubbies.zip", x -> { x.getResponseHeaders().set("Content-Type", "application/zip"); x.sendResponseHeaders(200, pack.length); try (OutputStream o = x.getResponseBody()) { o.write(pack); } }); web.start();
            url = "http://127.0.0.1:" + PORT + "/stubbies.zip";
        } catch (IOException e) { getLogger().warning("Could not serve the Java pack: " + e.getMessage()); return; }
        String at = url;
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            String wrong;
            try (var http = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NORMAL).connectTimeout(java.time.Duration.ofSeconds(15)).build()) {
                var got = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(at)).timeout(java.time.Duration.ofSeconds(30)).build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                wrong = got.statusCode() != 200 ? "it answered " + got.statusCode() : Arrays.equals(got.body(), pack) ? null : "it holds a different file";
            } catch (Exception e) { wrong = e.getClass().getSimpleName() + " " + e.getMessage(); }
            String why = wrong; if (!isEnabled()) return;
            getServer().getScheduler().runTask(this, () -> {
                if (why == null) { packUrl = at; getLogger().info("Java pack checked and ready"); Bukkit.getOnlinePlayers().stream().filter(p -> !hasPack.contains(p.getUniqueId())).forEach(this::offerPack); }
                else getLogger().warning("Java pack not used: " + why + ". Java players see ordinary creepers. Fix it, then type: stubbies pack");
            });
        });
    }
    @EventHandler public void onPack(PlayerResourcePackStatusEvent e) {
        if (!PACK.equals(e.getID())) return;
        Player p = e.getPlayer(); getLogger().info("Java pack: " + e.getStatus());
        if (e.getStatus() != PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) return;
        hasPack.add(p.getUniqueId()); for (One g : all.values()) { if (g.plain.remove(p.getUniqueId()) != null) flag(g, p, flags(g.mob)); if (g.body != null) g.body.show(p); }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); hasPack.remove(u); for (One g : all.values()) { g.plain.remove(u); if (g.body != null) g.body.hide(e.getPlayer()); } }

    // ---- fighting: the game itself decides hits and damage
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onHurt(EntityDamageEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null && g.body != null) g.body.hurt(); }
    @EventHandler(priority = EventPriority.MONITOR) public void onDeath(EntityDeathEvent e) {
        One g = all.get(e.getEntity().getUniqueId()); if (g == null || e.isCancelled()) return;
        forget(g); if (g.body != null) { g.body.die(); dead.add(g.body); }
        for (UUID u : g.plain.keySet()) if (Bukkit.getPlayer(u) instanceof Player p) { g.flags = flags(g.mob); tell(g, p); }
    }

    /** The game has just blown him up: blocks, damage and noise are done. All that is added is what flies about. */
    @EventHandler(priority = EventPriority.MONITOR) public void onBang(EntityRemoveEvent e) {
        if (e.getCause() != EntityRemoveEvent.Cause.EXPLODE) return; One g = all.get(e.getEntity().getUniqueId()); if (g == null || g.body == null) return;
        forget(g); List<Player> phone = new ArrayList<>(); for (Player p : g.mob.getWorld().getPlayers()) if (p.getLocation().distanceSquared(g.mob.getLocation()) < 48 * 48 && bedrock(p)) phone.add(p);
        blasts.add(g.body.burst(phone, blasts.size() >= 6));
    }

    // ---- for operators
    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String w = a.length == 0 ? "come" : a[0].toLowerCase(Locale.ROOT), look = null; int n = 1; Player p = s instanceof Player q ? q : null;
        if (w.equals("natural")) { if (a.length > 1) { natural = a[1].equalsIgnoreCase("on"); getConfig().set("natural", natural); saveConfig(); } s.sendMessage(natural ? "About " + Math.round(chance * 100) + " in 100 new creepers are now stubby." : "Ordinary creepers stay ordinary."); return true; }
        if (w.equals("pack")) { reloadConfig(); settings(); checkPack(); s.sendMessage("Checking the Java pack. The answer is in the console."); return true; }
        for (int i = 1; i < a.length; i++) { String x = a[i].toLowerCase(Locale.ROOT); if (rig.looks.contains(x)) look = x; else if (x.matches("\\d{1,2}")) n = Integer.parseInt(x); else if (Bukkit.getPlayerExact(a[i]) instanceof Player q) p = q; else { s.sendMessage("I don't know \"" + a[i] + "\". There is: " + String.join(", ", rig.looks) + "."); return true; } }
        switch (w) {
            case "come", "crowd", "show" -> {
                if (p == null) { s.sendMessage("Say who for: stubbies crowd 1 NAME"); return true; }
                boolean show = w.equals("show"); List<String> kinds = rig.looks; n = w.equals("come") ? 1 : show ? kinds.size() : Math.clamp(n, 1, 30); int made = 0; Location l = p.getLocation(); double yaw = Math.toRadians(l.getYaw()); One one = null;
                for (int i = 0; i < n && all.size() < 60; i++) {
                    double side = n == 1 ? 0 : show ? (i % 7 - 3) * 2.0 : (i % 7 - 3) * 2.2, far = show ? 5 + i / 7 * 3 : 8 + (n == 1 ? 0 : i / 7 * 2.2); Location ok = ground(l.clone().add(-Math.sin(yaw) * far - Math.cos(yaw) * side, 0, Math.cos(yaw) * far - Math.sin(yaw) * side));
                    if (ok == null) continue; ok.setYaw(l.getYaw() + 180); ok.setPitch(0); One g = make(ok, show ? kinds.get(i) : look); if (g != null) { made++; one = g; if (show) g.mob.setAware(false); }
                }
                s.sendMessage(made == 0 ? "No room here. Try somewhere more open." : show ? "One of each, standing still. /stubbies walk lets them go." : made == 1 ? "One " + one.look + " stubby." : made + " of them.");
                if (made > 0 && p.getWorld().getDifficulty() == Difficulty.PEACEFUL) s.sendMessage("It is peaceful, so they can't hurt anyone.");
                else if (made > 0 && p.getGameMode() == GameMode.CREATIVE) s.sendMessage("They ignore you in creative. To be chased: /gamemode survival");
            }
            case "stay", "walk" -> { boolean go = w.equals("walk"); for (One g : all.values()) if (!g.wild) { g.mob.setAware(go); if (!go) { g.mob.getPathfinder().stopPathfinding(); var h = ((CraftCreeper) g.mob).getHandle(); h.xxa = 0; h.zza = 0; } } s.sendMessage(go ? "Off they go." : "Standing still."); }
            case "remove" -> { int k = 0; for (One g : List.copyOf(all.values())) if (!g.wild) { if (g.body != null) g.body.remove(); g.mob.remove(); forget(g); k++; } s.sendMessage("Removed " + k + "."); }
            default -> { return false; }
        }
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> o = new ArrayList<>(a.length < 2 ? List.of("come", "crowd", "show", "stay", "walk", "remove", "natural", "pack") : a[0].equals("natural") ? List.of("on", "off") : rig.looks); o.removeIf(x -> !x.startsWith(a[a.length - 1].toLowerCase(Locale.ROOT))); return o;
    }
    private static Location ground(Location at) {
        for (int d : new int[]{0, 1, -1, 2, -2, 3, -3}) { Location q = at.clone().add(0, d, 0); if (q.getBlock().isPassable() && !q.getBlock().isLiquid() && q.clone().add(0, 1, 0).getBlock().isPassable() && q.clone().add(0, -1, 0).getBlock().isSolid()) { q.setY(q.getBlockY()); return q; } }
        return null;
    }
}
