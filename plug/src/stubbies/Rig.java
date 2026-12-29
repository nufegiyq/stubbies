package stubbies;
import java.util.*;
import org.joml.*;
import java.lang.Math;

/** Works out where each piece goes. Angles are written the way the model was drawn (front is -z, right is +x) and turned round once. The same formulas are in bedrock.py. */
public final class Rig {
    public record Bone(String name, String parent, Vector3f pivot, String item) {}
    /** From a piece's hinge to its middle, and half its size, in blocks. */
    public record Mid(Vector3f mid, Vector3f half) {}
    public record Pose(Vector3f pos, Quaternionf rot) {}
    /** step: how far through one stride, 0 to 1. go: how much he is walking. swell: how close to the bang. dead: 0 to 1, falling over. */
    public record State(double step, double go, double bodyYaw, double headYaw, double headPitch, double swell, double dead) {}
    public static final double SWING = 30, STRIDE = 18, WADDLE = 2.5;
    public final List<String> looks = new ArrayList<>(); public final List<Bone> bones = new ArrayList<>(); public final Map<String, Mid> mids = new HashMap<>(); private final Map<String, Bone> by = new HashMap<>();

    public static Rig read(List<String> lines) {
        Rig r = new Rig();
        for (String s : lines) {
            String[] a = s.trim().split(" ");
            if (a[0].equals("look")) r.looks.add(a[1]);
            else if (a[0].equals("mid")) { float[] f = new float[6]; for (int i = 0; i < 6; i++) f[i] = Float.parseFloat(a[i + 2]); r.mids.put(a[1], new Mid(new Vector3f(f[0], f[1], f[2]), new Vector3f(f[3], f[4], f[5]))); }
            else if (a[0].equals("bone")) { Bone b = new Bone(a[1], a[2], new Vector3f(Float.parseFloat(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5])), a[6].equals("-") ? null : a[6]); r.bones.add(b); r.by.put(b.name, b); }
        }
        return r;
    }
    private static double sin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double cos(double d) { return Math.cos(Math.toRadians(d)); }
    /** He swells the way the game's creeper does: slowly at first, wide more than tall. */
    public static Vector3f size(State s) { float g = (float) Math.pow(s.swell, 4); return new Vector3f(1 + .4f * g, 1 + .1f * g, 1 + .4f * g); }

    public Map<String, Pose> pose(State s) {
        Map<String, Pose> out = new LinkedHashMap<>(); Vector3f size = size(s);
        for (Bone b : bones) {
            double[] a = angles(b.name, s);
            Quaternionf q = new Quaternionf().rotationZYX((float) -Math.toRadians(a[2]), (float) Math.toRadians(a[1]), (float) -Math.toRadians(a[0]));
            Vector3f off = new Vector3f(b.pivot); Pose p = out.get(b.parent); if (p != null) off.sub(by.get(b.parent).pivot);
            off.add(0, (float) a[3], 0).mul(-1 / 16f, 1 / 16f, -1 / 16f);
            out.put(b.name, p == null ? new Pose(off, q) : new Pose(p.rot.transform(off).add(p.pos), new Quaternionf(p.rot).mul(q)));
        }
        out.values().forEach(p -> p.pos.mul(size)); return out;
    }
    /** Both right legs step together, then both left ones: with legs this short the front and back foot would run into each other otherwise. */
    static double[] leg(State s, boolean left) {
        double t = (s.step + (left ? .5 : 0)) * 360, a = SWING * s.go * cos(t);
        return new double[]{a, 4 * cos(a) + (a > 0 ? 2 : 3.3) * Math.abs(sin(a)) - 4 + .8 * s.go * Math.max(0, -sin(t))};          // lifted just enough that no toe or heel goes into the ground
    }
    /** Tilt, turn, lean, and how far up. */
    double[] angles(String b, State s) {
        double roll = WADDLE * s.go * sin(s.step * 360);
        if (b.startsWith("leg")) { double[] l = leg(s, b.charAt(4) == 'l'); return new double[]{l[0], 0, 0, l[1]}; }
        return switch (b) {
            case "root" -> new double[]{0, -s.bodyYaw, 0, 0};
            case "tip" -> new double[]{0, 0, 90 * s.dead, 4 * s.dead};
            case "body" -> new double[]{0, 0, roll, 0};
            case "head" -> new double[]{-s.headPitch, -s.headYaw, -.6 * roll, 0};
            default -> new double[4];
        };
    }
}
