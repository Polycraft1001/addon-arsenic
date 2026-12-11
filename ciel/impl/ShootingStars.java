import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderSky;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.BooleanProperty;
import arsenic.module.property.impl.ButtonProperty;
import arsenic.module.property.impl.ColourProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Étoiles filantes avec traînée dégradée, étincelles, bolides colorés (rares) et pluies de météores
 * qui partent toutes d'un même point du ciel. Dessins dans le ciel uniquement, derrière le relief.
 */
@ModuleInfo(name = "ShootingStars", description = "Étoiles filantes, bolides et pluies de météores dans le ciel",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class ShootingStars extends Module {

    private static final class Meteor {
        double[] a, b, n;      // départ, tangente, normale du grand cercle parcouru
        double s, prevS, v, len;
        float w, seed;
        int tint;              // 0 = couleurs des réglages, sinon couleur du bolide
    }

    private final List<Meteor> meteors = new ArrayList<>();
    private final Random random = new Random();
    private boolean requestOne, requestShower;
    private int showerTicks;
    private double[] radiant = SkyLib.skyDir(70, 55);
    private double time, prevTime;

    public final DoubleProperty frequency = new DoubleProperty("Par minute", new DoubleValue(0.5, 30, 6, 0.5));
    public final DoubleProperty trail = new DoubleProperty("Longueur traînée", new DoubleValue(4, 40, 16, 1));
    public final DoubleProperty speed = new DoubleProperty("Vitesse", new DoubleValue(0.3, 3, 1, 0.1));
    public final DoubleProperty width = new DoubleProperty("Épaisseur", new DoubleValue(0.5, 3, 1, 0.1));
    public final ColourProperty headColour = new ColourProperty("Couleur tête", 0xFFFFFFFF);
    public final ColourProperty trailColour = new ColourProperty("Couleur traînée", 0xFF8FD3FF);
    public final BooleanProperty fireballs = new BooleanProperty("Bolides", true);
    public final BooleanProperty sparks = new BooleanProperty("Étincelles", true);
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);
    public final ButtonProperty launchOne = new ButtonProperty("Lancer une étoile filante", () -> this.requestOne = true);
    public final ButtonProperty launchShower = new ButtonProperty("Pluie de météores (20 s)", () -> this.requestShower = true);

    private static final int[] FIREBALL_TINTS = {0xFF7CFF9E, 0xFFFFA24A, 0xFFC08CFF};

    @Override
    protected void onEnable() {
        meteors.clear();
        showerTicks = 0;
    }

    private float visibility(float pt) {
        if (mc.theWorld == null || !SkyLib.isOverworld()) return 0f;
        float v = nightOnly.getValue() ? SkyLib.nightFactor(pt) : 1f;
        return v * SkyLib.clearSky(pt);
    }

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 1;
        if (requestOne) {
            requestOne = false;
            spawn(false);
        }
        if (requestShower) {
            requestShower = false;
            showerTicks = 400;
            radiant = SkyLib.skyDir(random.nextDouble() * 360, 40 + random.nextDouble() * 35);
        }
        if (showerTicks > 0) {
            showerTicks--;
            if (random.nextFloat() < 0.35f) spawn(true);
        }
        if (visibility(1f) > 0.05f && random.nextDouble() < frequency.getValue().getInput() / 1200.0) spawn(false);

        for (Meteor m : meteors) {
            m.prevS = m.s;
            m.s += m.v;
        }
        meteors.removeIf(m -> m.prevS >= m.len);
    };

    private void spawn(boolean shower) {
        if (meteors.size() > 64) return;
        double[] a = null, b = null;
        for (int tries = 0; tries < 6 && a == null; tries++) {
            double[] start;
            double[] tangent;
            if (shower) {
                start = SkyLib.normalize(new double[]{
                        radiant[0] + random.nextGaussian() * 0.35,
                        radiant[1] + random.nextGaussian() * 0.35,
                        radiant[2] + random.nextGaussian() * 0.35});
                tangent = new double[]{start[0] - radiant[0], start[1] - radiant[1], start[2] - radiant[2]};
            } else {
                double az = random.nextDouble() * 360, el = 20 + random.nextDouble() * 60;
                start = SkyLib.skyDir(az, el);
                double[] target = SkyLib.skyDir(az + (random.nextBoolean() ? 1 : -1) * (50 + random.nextDouble() * 80),
                        el - (10 + random.nextDouble() * 40));
                tangent = new double[]{target[0], target[1], target[2]};
            }
            if (start[1] < 0.15) continue;
            double k = SkyLib.dot(tangent, start);
            double[] t = {tangent[0] - k * start[0], tangent[1] - k * start[1], tangent[2] - k * start[2]};
            if (Math.sqrt(SkyLib.dot(t, t)) < 1e-3) continue;
            a = start;
            b = SkyLib.normalize(t);
        }
        if (a == null) return;

        Meteor m = new Meteor();
        m.a = a;
        m.b = b;
        m.n = SkyLib.normalize(SkyLib.cross(a, b));
        m.v = (0.010 + random.nextDouble() * 0.012) * speed.getValue().getInput();
        m.len = 0.25 + random.nextDouble() * 0.45;
        m.w = 0.7f + 0.6f * random.nextFloat();
        m.seed = random.nextFloat() * 100f;
        if (!shower && fireballs.getValue() && random.nextFloat() < 0.08f) {
            m.tint = FIREBALL_TINTS[random.nextInt(FIREBALL_TINTS.length)];
            m.v *= 0.6;
            m.len *= 1.4;
            m.w *= 2.2f;
        }
        meteors.add(m);
    }

    /** Point de la trajectoire (déjà multiplié par R). */
    private static double[] point(Meteor m, double s) {
        double c = Math.cos(s), si = Math.sin(s);
        return new double[]{(m.a[0] * c + m.b[0] * si) * SkyLib.R, (m.a[1] * c + m.b[1] * si) * SkyLib.R,
                (m.a[2] * c + m.b[2] * si) * SkyLib.R};
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (meteors.isEmpty()) return;
        float pt = event.partialTicks;
        float vis = visibility(pt);
        if (showerTicks > 0) vis = Math.max(vis, 0.6f * SkyLib.clearSky(pt));
        if (vis <= 0.01f) return;
        double t = SkyLib.lerp(prevTime, time, pt);
        double trailRad = Math.toRadians(trail.getValue().getInput());
        double wBase = SkyLib.radiusFor(0.35 * width.getValue().getInput());
        int userHead = SkyLib.opaque(headColour.getValue());
        int userTrail = SkyLib.opaque(trailColour.getValue());
        boolean doSparks = sparks.getValue();

        SkyLib.begin();
        try {
            for (Meteor m : meteors) {
                double s = Math.min(m.len, SkyLib.lerp(m.prevS, m.s, pt));
                double life = s / m.len;
                float env = (float) Math.min(1.0, Math.sin(Math.PI * life) * 2.0);
                float a = vis * env;
                if (a <= 0.01f) continue;
                int hc = m.tint != 0 ? 0xFFFFFFF0 : userHead;
                int tc = m.tint != 0 ? m.tint : userTrail;
                double tl = Math.min(trailRad * (m.tint != 0 ? 1.5 : 1.0), s);
                double hw = wBase * m.w;

                // traînée : deux demi-rubans, opaques au centre et transparents sur les bords
                final int seg = 20;
                for (int side = -1; side <= 1; side += 2) {
                    GL11.glBegin(GL11.GL_QUAD_STRIP);
                    for (int j = 0; j <= seg; j++) {
                        double f = j / (double) seg;
                        double[] p = point(m, s - tl * f);
                        float fa = a * (float) Math.pow(1 - f, 1.6);
                        int cc = SkyLib.mix(hc, tc, (float) Math.min(1.0, f * 2.5));
                        double w = hw * (1 - f * 0.85);
                        SkyLib.color(SkyLib.alpha(cc, fa));
                        GL11.glVertex3d(p[0], p[1], p[2]);
                        SkyLib.color(SkyLib.alpha(cc, 0f));
                        GL11.glVertex3d(p[0] + m.n[0] * w * side, p[1] + m.n[1] * w * side, p[2] + m.n[2] * w * side);
                    }
                    GL11.glEnd();
                }

                // tête : halo doux + noyau
                double[] hp = point(m, s);
                double[][] hb = SkyLib.basis(SkyLib.normalize(hp));
                SkyLib.softDisc(hp, hb[0], hb[1], hw * 3.5, tc, a * 0.5f);
                GL11.glBegin(GL11.GL_QUADS);
                SkyLib.color(SkyLib.alpha(hc, a));
                SkyLib.quad(hp, hb[0], hb[1], hw * 1.1, hw * 1.1);
                if (doSparks) {
                    for (int k = 0; k < 7; k++) {
                        double f = (k * 0.137 + m.seed + t * 0.035) % 1.0;
                        double[] p = point(m, s - tl * 0.7 * f);
                        double jitter = Math.sin(k * 12.9898 + m.seed * 3 + f * 9) * hw * 2.2;
                        p = SkyLib.add(p, m.n, jitter);
                        double[][] sb = SkyLib.basis(SkyLib.normalize(p));
                        SkyLib.color(SkyLib.alpha(SkyLib.mix(hc, tc, (float) f), a * (float) (1 - f) * 0.8f));
                        SkyLib.quad(p, sb[0], sb[1], hw * 0.45, hw * 0.45);
                    }
                }
                GL11.glEnd();
            }
        } finally {
            SkyLib.end();
        }
    };
}
