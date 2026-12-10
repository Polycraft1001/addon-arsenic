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
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Le traîneau du Père Noël et ses rennes traversent le ciel de temps en temps, avec une traînée dorée. */
@ModuleInfo(name = "SantaSleigh", description = "Le traîneau du Père Noël traverse le ciel de temps en temps",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class SantaSleigh extends Module {

    // état (déclaré avant les réglages, utilisé par le bouton)
    private boolean launchRequested;
    private boolean active;
    private double progress, prevProgress, startAz;
    private int dir = 1, cooldown = 100;
    private double legPhase, prevLegPhase;
    private final List<double[]> trail = new ArrayList<>(); // {az, el, age, du, dv}

    public final DoubleProperty interval = new DoubleProperty("Intervalle (s)", new DoubleValue(15, 600, 120, 5));
    public final DoubleProperty duration = new DoubleProperty("Durée du passage (s)", new DoubleValue(5, 30, 12, 1));
    public final DoubleProperty elevation = new DoubleProperty("Hauteur", new DoubleValue(10, 60, 28, 1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 3, 1, 0.1));
    public final BooleanProperty showTrail = new BooleanProperty("Traînée dorée", true);
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", false);
    public final ButtonProperty launch = new ButtonProperty("Lancer maintenant", () -> this.launchRequested = true);

    private static final double R = 70;
    private static final int TRAIL_LIFE = 50;

    @Override
    protected void onEnable() {
        active = false;
        cooldown = 100;
        trail.clear();
    }

    private void start() {
        active = true;
        progress = prevProgress = 0;
        startAz = NoelLib.RNG.nextDouble() * 360;
        dir = NoelLib.RNG.nextBoolean() ? 1 : -1;
    }

    private double azAt(double p) {
        return startAz + dir * (p - 0.5) * 160;
    }

    private double elAt(double p) {
        return elevation.getValue().getInput() + Math.sin(p * Math.PI) * 8;
    }

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        if (mc.theWorld == null) return;
        prevLegPhase = legPhase;
        legPhase += 0.45;
        if (launchRequested) {
            launchRequested = false;
            start();
        }
        if (!active) {
            if (--cooldown <= 0) {
                if (!nightOnly.getValue() || NoelLib.nightFactor(1f) > 0.5f) start();
                else cooldown = 100;
            }
        } else {
            prevProgress = progress;
            progress += 1.0 / (duration.getValue().getInput() * 20.0);
            if (showTrail.getValue()) {
                for (int i = 0; i < 2; i++)
                    trail.add(new double[]{azAt(progress), elAt(progress) - 0.6, 0, NoelLib.rand(-0.6, 0.6), NoelLib.rand(-0.6, 0.6)});
            }
            if (progress >= 1) {
                active = false;
                double base = interval.getValue().getInput() * 20;
                cooldown = (int) (base * (0.8 + NoelLib.RNG.nextDouble() * 0.4));
            }
        }
        Iterator<double[]> it = trail.iterator();
        while (it.hasNext()) {
            double[] tp = it.next();
            tp[2]++;
            tp[4] -= 0.02; // les paillettes retombent doucement
            if (tp[2] >= TRAIL_LIFE) it.remove();
        }
    };

    // ---- dessin dans un plan face à la caméra : P + a*u*s + b*v*s ----
    private double[] P, A, B;
    private double S;

    private void pv(double u, double v) {
        NoelLib.v(P[0] + (A[0] * u + B[0] * v) * S, P[1] + (A[1] * u + B[1] * v) * S, P[2] + (A[2] * u + B[2] * v) * S);
    }

    private void quad(int c, double u1, double v1, double u2, double v2, double u3, double v3, double u4, double v4) {
        NoelLib.color(c);
        GL11.glBegin(GL11.GL_QUADS);
        pv(u1, v1); pv(u2, v2); pv(u3, v3); pv(u4, v4);
        GL11.glEnd();
    }

    private void lines(int c, double... uv) {
        NoelLib.color(c);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i + 1 < uv.length; i += 2) pv(uv[i], uv[i + 1]);
        GL11.glEnd();
    }

    private void diamond(int c, double u, double v, double r) {
        quad(c, u, v + r, u + r, v, u, v - r, u - r, v);
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !NoelLib.isOverworld()) return;
        if (!active && trail.isEmpty()) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? NoelLib.clamp01(NoelLib.nightFactor(pt) * 2f) : 1f;
        if (vis <= 0.01f) return;
        NoelLib.beginSky();
        try {
            GL11.glLineWidth(2f);
            drawTrail(vis);
            if (active) drawSleigh(pt, vis);
        } finally {
            NoelLib.end();
        }
    };

    private void drawTrail(float vis) {
        for (double[] tp : trail) {
            double[] d = NoelLib.skyDir(tp[0], tp[1]);
            P = new double[]{d[0] * R, d[1] * R, d[2] * R};
            A = NoelLib.normalize(NoelLib.cross(d, new double[]{0, 1, 0}));
            B = NoelLib.cross(A, d);
            if (B[1] < 0) B = new double[]{-B[0], -B[1], -B[2]};
            S = R * 0.012 * size.getValue().getInput();
            float life = 1f - (float) (tp[2] / TRAIL_LIFE);
            int c = NoelLib.alpha(NoelLib.mix(NoelLib.GOLD, NoelLib.WHITE, (float) (tp[2] % 7) / 14f), life * vis);
            diamond(c, tp[3], tp[4], 0.18 * life + 0.05);
        }
    }

    private void drawSleigh(float pt, float vis) {
        double p = NoelLib.lerp(prevProgress, progress, pt);
        float fade = Math.min(1f, Math.min((float) p * 10f, (float) (1 - p) * 10f)) * vis;
        if (fade <= 0.01f) return;
        double[] d = NoelLib.skyDir(azAt(p), elAt(p));
        double[] d2 = NoelLib.skyDir(azAt(p + 0.002), elAt(p + 0.002));
        P = new double[]{d[0] * R, d[1] * R, d[2] * R};
        A = NoelLib.normalize(new double[]{d2[0] - d[0], d2[1] - d[1], d2[2] - d[2]}); // sens du mouvement
        B = NoelLib.normalize(NoelLib.cross(d, A));
        if (B[1] < 0) B = new double[]{-B[0], -B[1], -B[2]};
        S = R * 0.012 * size.getValue().getInput();
        double legs = NoelLib.lerp(prevLegPhase, legPhase, pt);

        int red = NoelLib.alpha(NoelLib.RED, fade), darkRed = NoelLib.alpha(NoelLib.DARK_RED, fade);
        int gold = NoelLib.alpha(NoelLib.GOLD, fade), white = NoelLib.alpha(NoelLib.WHITE, fade);
        int brown = NoelLib.alpha(NoelLib.BROWN, fade), tan = NoelLib.alpha(NoelLib.TAN, fade);

        // harnais
        lines(gold, 0.9, 0.45, 2.2, 0.5, 8.6, 0.5);
        // patins
        lines(gold, -1.6, -0.3, 1.0, -0.3, 1.3, -0.1, 1.2, 0.15);
        lines(gold, -1.0, -0.3, -1.0, 0.0);
        lines(gold, 0.4, -0.3, 0.4, 0.0);
        // caisse du traîneau
        quad(red, -1.5, 0.0, 0.8, 0.0, 1.0, 0.6, -1.5, 0.6);
        quad(darkRed, -1.7, 0.0, -1.1, 0.0, -1.1, 1.3, -1.75, 1.25);
        lines(gold, -1.75, 1.25, -1.1, 1.3, -1.1, 0.6, 1.0, 0.6);
        // hotte
        quad(brown, -1.0, 0.6, -0.3, 0.6, -0.45, 1.2, -0.9, 1.15);
        // Père Noël
        quad(red, -0.1, 0.6, 0.5, 0.6, 0.45, 1.3, 0.0, 1.3);
        quad(NoelLib.alpha(NoelLib.SKIN, fade), 0.08, 1.3, 0.38, 1.3, 0.38, 1.55, 0.08, 1.55);
        quad(white, 0.05, 1.12, 0.42, 1.12, 0.4, 1.4, 0.1, 1.4);
        quad(red, 0.05, 1.55, 0.42, 1.55, 0.12, 1.92, 0.1, 1.9);
        diamond(white, 0.08, 1.92, 0.08);

        // rennes (le dernier, devant, est Rudolph)
        for (int i = 0; i < 4; i++) {
            double u0 = 2.6 + i * 1.7;
            double ph = legs + i * 0.7;
            quad(brown, u0 - 0.55, 0.25, u0 + 0.45, 0.25, u0 + 0.5, 0.65, u0 - 0.55, 0.6);
            quad(brown, u0 + 0.3, 0.5, u0 + 0.5, 0.55, u0 + 0.78, 0.95, u0 + 0.58, 1.0);
            quad(brown, u0 + 0.6, 0.9, u0 + 0.98, 0.86, u0 + 0.98, 1.04, u0 + 0.66, 1.1);
            lines(brown, u0 + 0.35, 0.3, u0 + 0.35 + Math.sin(ph) * 0.25, -0.1);
            lines(brown, u0 + 0.2, 0.3, u0 + 0.2 + Math.sin(ph + 1.5) * 0.25, -0.1);
            lines(brown, u0 - 0.4, 0.3, u0 - 0.4 + Math.sin(ph + 3.1) * 0.25, -0.1);
            lines(brown, u0 - 0.25, 0.3, u0 - 0.25 + Math.sin(ph + 4.6) * 0.25, -0.1);
            lines(tan, u0 + 0.7, 1.08, u0 + 0.55, 1.45, u0 + 0.4, 1.55);
            lines(tan, u0 + 0.6, 1.3, u0 + 0.75, 1.45);
            diamond(white, u0 - 0.58, 0.55, 0.07);
            if (i == 3) {
                float glow = 0.75f + 0.25f * (float) Math.sin(legs * 0.6);
                diamond(NoelLib.alpha(NoelLib.RED, fade * glow), u0 + 1.0, 0.95, 0.09 + 0.03 * glow);
            } else {
                diamond(NoelLib.alpha(NoelLib.BLACK, fade), u0 + 1.0, 0.95, 0.05);
            }
        }
    }
}
