import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderSky;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.BooleanProperty;
import arsenic.module.property.impl.ColourProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Nuages de nébuleuse dans le ciel de nuit. Opacité plafonnée (au plus ~20 % par nuage),
 * transparence normale, dessin derrière le relief : la nuit ne devient pas plus claire au sol.
 */
@ModuleInfo(name = "Nebula", description = "Des nuages de nébuleuse colorés et discrets dans le ciel de nuit",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Nebula extends Module {

    public final DoubleProperty intensity = new DoubleProperty("Intensité", new DoubleValue(0.05, 0.6, 0.3, 0.05));
    public final ColourProperty colour1 = new ColourProperty("Couleur 1", 0xFF8A3FFC);
    public final ColourProperty colour2 = new ColourProperty("Couleur 2", 0xFF2EC4D6);
    public final DoubleProperty clouds = new DoubleProperty("Nuages", new DoubleValue(1, 4, 2, 1));
    public final DoubleProperty seed = new DoubleProperty("Graine", new DoubleValue(1, 100, 7, 1));
    public final BooleanProperty drift = new BooleanProperty("Dérive lente", true);
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

    private static final class Blob {
        double az, el, size;
        float colourT, weight, phase;
    }

    private final List<Blob> blobs = new ArrayList<>();
    private int builtSeed = -1, builtCount = -1;
    private double time, prevTime;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 1;
        int s = (int) seed.getValue().getInput(), n = (int) clouds.getValue().getInput();
        if (s != builtSeed || n != builtCount) rebuild(s, n);
    };

    /** Positions des nuages tirées d'une graine fixe : le ciel reste le même d'une session à l'autre. */
    private void rebuild(int s, int n) {
        blobs.clear();
        Random r = new Random(s * 7919L);
        for (int c = 0; c < n; c++) {
            double caz = r.nextDouble() * 360, cel = 25 + r.nextDouble() * 50;
            double stretch = r.nextDouble() * Math.PI;
            for (int k = 0; k < 12; k++) {
                Blob b = new Blob();
                double along = r.nextGaussian() * 12, across = r.nextGaussian() * 4;
                double daz = along * Math.cos(stretch) - across * Math.sin(stretch);
                double del = along * Math.sin(stretch) + across * Math.cos(stretch);
                b.az = caz + daz / Math.max(0.3, Math.cos(Math.toRadians(cel)));
                b.el = Math.max(8, Math.min(85, cel + del * 0.6));
                b.size = 5 + r.nextDouble() * 10;
                b.colourT = r.nextFloat();
                b.weight = 0.4f + 0.6f * r.nextFloat();
                b.phase = r.nextFloat() * 6.28f;
                blobs.add(b);
            }
        }
        builtSeed = s;
        builtCount = n;
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !SkyLib.isOverworld() || blobs.isEmpty()) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? SkyLib.nightFactor(pt) : 1f;
        vis *= SkyLib.clearSky(pt);
        float a = vis * (float) intensity.getValue().getInput() * 0.35f; // plafond : 0,6 * 0,35 = 0,21
        if (a <= 0.005f) return;
        double t = SkyLib.lerp(prevTime, time, pt);
        double azShift = drift.getValue() ? t * 0.002 : 0;
        int c1 = SkyLib.opaque(colour1.getValue()), c2 = SkyLib.opaque(colour2.getValue());

        SkyLib.begin();
        try {
            for (Blob b : blobs) {
                double[] d = SkyLib.skyDir(b.az + azShift, b.el);
                double[] c = SkyLib.at(b.az + azShift, b.el);
                double[][] bs = SkyLib.basis(d);
                double rad = SkyLib.radiusFor(b.size);
                int col = SkyLib.mix(c1, c2, b.colourT);
                softBlob(c, bs[0], bs[1], rad, col, a * b.weight, b.phase, t);
            }
        } finally {
            SkyLib.end();
        }
    };

    /** Disque au bord irrégulier : opaque au centre (alpha a), totalement transparent au bord. */
    private void softBlob(double[] c, double[] r, double[] u, double rad, int col, float a, float ph, double t) {
        final int seg = 24;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        SkyLib.color(SkyLib.alpha(col, a));
        SkyLib.emit(c, r, u, 0, 0);
        SkyLib.color(SkyLib.alpha(col, 0f));
        for (int j = 0; j <= seg; j++) {
            double ang = 2 * Math.PI * j / seg;
            double rr = rad * (0.82 + 0.12 * Math.sin(3 * ang + ph) + 0.06 * Math.sin(5 * ang - ph + t * 0.02));
            SkyLib.emit(c, r, u, Math.cos(ang) * rr, Math.sin(ang) * rr);
        }
        GL11.glEnd();
    }
}
