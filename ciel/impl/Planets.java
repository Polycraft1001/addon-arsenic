import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderSky;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.ShowWhen;
import arsenic.module.property.impl.BooleanProperty;
import arsenic.module.property.impl.ColourProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/**
 * Une planète à anneaux (style Saturne) et deux petites lunes dans le ciel.
 * Dessin dans EventRenderSky.Post : derrière le relief, transparence normale, rien n'éclaire le monde.
 */
@ModuleInfo(name = "Planets", description = "Une planète à anneaux et deux lunes dans le ciel de nuit",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Planets extends Module {

    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(2, 20, 8, 0.5));
    public final DoubleProperty azimuth = new DoubleProperty("Azimut", new DoubleValue(0, 360, 140, 5));
    public final DoubleProperty elevation = new DoubleProperty("Hauteur", new DoubleValue(8, 80, 35, 1));
    public final ColourProperty planetColour = new ColourProperty("Couleur planète", 0xFFD9A066);
    public final BooleanProperty rings = new BooleanProperty("Anneaux", true);
    @ShowWhen(property = "Anneaux", is = "true")
    public final DoubleProperty ringTilt = new DoubleProperty("Ouverture anneaux", new DoubleValue(5, 80, 22, 1));
    @ShowWhen(property = "Anneaux", is = "true")
    public final DoubleProperty ringRoll = new DoubleProperty("Rotation anneaux", new DoubleValue(-60, 60, -15, 1));
    public final BooleanProperty moons = new BooleanProperty("Deux lunes", true);
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.2, 1, 0.85, 0.05));
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

    private static final int MOON_GREY = 0xFFBFC3C9;
    private static final int MOON_BLUE = 0xFFA9C4E0;
    private static final int RING_TINT = 0xFFF0E6D2;
    private static final double[] LIGHT = SkyLib.normalize(new double[]{-0.55, 0.45, 0.70}); // droite, haut, vers nous

    private double time, prevTime;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 1;
    };

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !SkyLib.isOverworld()) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? SkyLib.nightFactor(pt) : 1f;
        vis *= SkyLib.clearSky(pt);
        float a = vis * (float) opacity.getValue().getInput();
        if (a <= 0.01f) return;

        double t = SkyLib.lerp(prevTime, time, pt);
        double az = azimuth.getValue().getInput(), el = elevation.getValue().getInput();
        double sizeDeg = size.getValue().getInput();
        double[] d = SkyLib.skyDir(az, el);
        double[] c = SkyLib.at(az, el);
        double[][] b = SkyLib.basis(d);
        double roll = Math.toRadians(ringRoll.getValue().getInput());
        double tilt = Math.toRadians(ringTilt.getValue().getInput());
        double pr = SkyLib.radiusFor(sizeDeg);
        int base = SkyLib.opaque(planetColour.getValue());
        int ringColour = SkyLib.mix(base, RING_TINT, 0.55f);

        // axes des anneaux : e1 dans le plan de l'écran (tourné de roll), w incliné vers nous
        double cr = Math.cos(roll), sr = Math.sin(roll);
        double[] e1 = {b[0][0] * cr + b[1][0] * sr, b[0][1] * cr + b[1][1] * sr, b[0][2] * cr + b[1][2] * sr};
        double[] e2 = {-b[0][0] * sr + b[1][0] * cr, -b[0][1] * sr + b[1][1] * cr, -b[0][2] * sr + b[1][2] * cr};
        double st = Math.sin(tilt), ct = Math.cos(tilt);
        double[] w = {e2[0] * st - d[0] * ct, e2[1] * st - d[1] * ct, e2[2] * st - d[2] * ct};

        SkyLib.begin();
        try {
            if (moons.getValue()) drawMoons(t, az, el, sizeDeg, a, false);
            if (rings.getValue()) ring(c, e1, w, pr, ringColour, a, false);
            planetDisc(c, b[0], b[1], pr, base, a, roll);
            if (rings.getValue()) ring(c, e1, w, pr, ringColour, a, true);
            if (moons.getValue()) drawMoons(t, az, el, sizeDeg, a, true);
        } finally {
            SkyLib.end();
        }
    };

    /** Les lunes tournent lentement autour de la planète ; celles « derrière » sont dessinées avant elle. */
    private void drawMoons(double t, double az, double el, double sizeDeg, float a, boolean front) {
        for (int k = 0; k < 2; k++) {
            double ang = t * 0.0015 * (k == 0 ? 1.0 : -0.6) + k * 2.2;
            boolean isFront = Math.sin(ang) >= 0;
            if (isFront != front) continue;
            double dist = sizeDeg * (1.6 + k * 1.1);
            double mel = Math.min(88, Math.max(2, el + Math.sin(ang) * dist * 0.35));
            double maz = az + Math.cos(ang) * dist / Math.max(0.2, Math.cos(Math.toRadians(el)));
            double[] md = SkyLib.skyDir(maz, mel);
            double[][] mb = SkyLib.basis(md);
            double mr = SkyLib.radiusFor(sizeDeg * (k == 0 ? 0.2 : 0.13));
            planetDiscPlain(SkyLib.at(maz, mel), mb[0], mb[1], mr, k == 0 ? MOON_GREY : MOON_BLUE, a);
        }
    }

    /** Disque ombré comme une sphère, avec des bandes (planète gazeuse). */
    private void planetDisc(double[] c, double[] r, double[] u, double rad, int base, float a, double roll) {
        final int rings = 8, slices = 36;
        for (int k = 0; k < rings; k++) {
            double r0 = k / (double) rings, r1 = (k + 1) / (double) rings;
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= slices; j++) {
                double ang = 2 * Math.PI * j / slices, ca = Math.cos(ang), sa = Math.sin(ang);
                shadedVertex(c, r, u, rad, r1 * ca, r1 * sa, base, a, roll, true);
                shadedVertex(c, r, u, rad, r0 * ca, r0 * sa, base, a, roll, true);
            }
            GL11.glEnd();
        }
    }

    private void planetDiscPlain(double[] c, double[] r, double[] u, double rad, int base, float a) {
        final int rings = 4, slices = 20;
        for (int k = 0; k < rings; k++) {
            double r0 = k / (double) rings, r1 = (k + 1) / (double) rings;
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= slices; j++) {
                double ang = 2 * Math.PI * j / slices, ca = Math.cos(ang), sa = Math.sin(ang);
                shadedVertex(c, r, u, rad, r1 * ca, r1 * sa, base, a, 0, false);
                shadedVertex(c, r, u, rad, r0 * ca, r0 * sa, base, a, 0, false);
            }
            GL11.glEnd();
        }
    }

    private void shadedVertex(double[] c, double[] r, double[] u, double rad, double x, double y,
                              int base, float a, double roll, boolean bands) {
        double z = Math.sqrt(Math.max(0, 1 - x * x - y * y));
        double lit = Math.max(0, x * LIGHT[0] + y * LIGHT[1] + z * LIGHT[2]);
        float f = (float) (0.12 + 0.88 * lit) * (float) (0.75 + 0.25 * z);
        int col = base;
        if (bands) {
            double by = -x * Math.sin(roll) + y * Math.cos(roll);
            col = SkyLib.shade(col, 0.88f + 0.12f * (float) Math.sin(by * 13 + 0.7));
        }
        SkyLib.color(SkyLib.alpha(SkyLib.shade(col, f), a));
        SkyLib.emit(c, r, u, x * rad, y * rad);
    }

    /** Moitié avant (front) ou arrière des anneaux, en trois bandes avec des vides entre elles. */
    private void ring(double[] c, double[] e1, double[] w, double pr, int colour, float a, boolean front) {
        double[][] bands = {{1.30, 1.55, 0.45}, {1.60, 1.98, 0.70}, {2.04, 2.25, 0.35}};
        final int steps = 48;
        double t0 = front ? 0 : Math.PI;
        int col = SkyLib.shade(colour, front ? 1f : 0.72f);
        for (double[] band : bands) {
            SkyLib.color(SkyLib.alpha(col, a * (float) band[2]));
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= steps; j++) {
                double t = t0 + Math.PI * j / steps, ct = Math.cos(t), st = Math.sin(t);
                SkyLib.emit(c, e1, w, ct * pr * band[1], st * pr * band[1]);
                SkyLib.emit(c, e1, w, ct * pr * band[0], st * pr * band[0]);
            }
            GL11.glEnd();
        }
    }
}
