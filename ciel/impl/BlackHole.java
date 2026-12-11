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

/**
 * Un trou noir façon « Interstellar » : ombre noire, fin anneau de photons, disque d'accrétion qui tourne
 * (plus brillant du côté qui vient vers nous) et image déformée du disque qui l'entoure par-dessus et par-dessous.
 * Purement décoratif : transparence normale, derrière le relief, n'éclaire rien.
 */
@ModuleInfo(name = "BlackHole", description = "Un trou noir avec disque d'accrétion tournant, façon Interstellar",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class BlackHole extends Module {

    public final DoubleProperty azimuth = new DoubleProperty("Azimut", new DoubleValue(0, 360, 75, 5));
    public final DoubleProperty elevation = new DoubleProperty("Hauteur", new DoubleValue(10, 80, 38, 1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(4, 50, 18, 1));
    public final DoubleProperty incline = new DoubleProperty("Inclinaison", new DoubleValue(0, 88, 78, 1));
    public final DoubleProperty roll = new DoubleProperty("Rotation", new DoubleValue(-60, 60, -12, 1));
    public final ColourProperty hotColour = new ColourProperty("Couleur intérieure", 0xFFFFF2D9);
    public final ColourProperty warmColour = new ColourProperty("Couleur extérieure", 0xFFFFA347);
    public final DoubleProperty diskSpeed = new DoubleProperty("Vitesse du disque", new DoubleValue(0, 3, 1, 0.1));
    public final BooleanProperty lensing = new BooleanProperty("Anneau de lumière", true);
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.3, 1, 0.9, 0.05));
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

    private static final int RED_EDGE = 0xFFB0301A;
    private double phase, prevPhase;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevPhase = phase;
        phase += 0.03 * diskSpeed.getValue().getInput();
    };

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !SkyLib.isOverworld()) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? SkyLib.nightFactor(pt) : 1f;
        vis *= SkyLib.clearSky(pt) * (float) opacity.getValue().getInput();
        if (vis <= 0.01f) return;

        double ph = SkyLib.lerp(prevPhase, phase, pt);
        double az = azimuth.getValue().getInput(), el = elevation.getValue().getInput();
        double[] d = SkyLib.skyDir(az, el);
        double[] c = SkyLib.at(az, el);
        double[][] b = SkyLib.basis(d);
        double rs = SkyLib.radiusFor(size.getValue().getInput()) / 4.2; // rayon de l'ombre
        double rl = Math.toRadians(roll.getValue().getInput()), inc = Math.toRadians(incline.getValue().getInput());
        double cr = Math.cos(rl), sr = Math.sin(rl);
        double[] e1 = {b[0][0] * cr + b[1][0] * sr, b[0][1] * cr + b[1][1] * sr, b[0][2] * cr + b[1][2] * sr};
        double[] e2 = {-b[0][0] * sr + b[1][0] * cr, -b[0][1] * sr + b[1][1] * cr, -b[0][2] * sr + b[1][2] * cr};
        double ci = Math.cos(inc), si = Math.sin(inc);
        double[] w = {e2[0] * ci - d[0] * si, e2[1] * ci - d[1] * si, e2[2] * ci - d[2] * si};
        int hot = SkyLib.opaque(hotColour.getValue());
        int warm = SkyLib.opaque(warmColour.getValue());

        SkyLib.begin();
        try {
            disk(c, e1, w, rs, hot, warm, vis, ph, false);
            if (lensing.getValue()) lensRing(c, e1, e2, rs, hot, warm, vis, ph);
            shadow(c, e1, e2, rs, vis);
            photonRing(c, e1, e2, rs, hot, warm, vis);
            disk(c, e1, w, rs, hot, warm, vis, ph, true);
        } finally {
            SkyLib.end();
        }
    };

    /** Moitié avant (front) ou arrière du disque d'accrétion, en bandes du bord intérieur (chaud) vers l'extérieur. */
    private void disk(double[] c, double[] e1, double[] w, double rs, int hot, int warm, float a, double ph,
                      boolean front) {
        final int steps = 64, bands = 7;
        final double in = 1.6, out = 4.2;
        double t0 = front ? 0 : Math.PI;
        for (int k = 0; k < bands; k++) {
            double f0 = k / (double) bands, f1 = (k + 1) / (double) bands;
            double r0 = SkyLib.lerp(in, out, f0) * rs, r1 = SkyLib.lerp(in, out, f1) * rs;
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= steps; j++) {
                double ang = t0 + Math.PI * j / steps;
                diskVertex(c, e1, w, ang, r1, f1, hot, warm, a, ph, front);
                diskVertex(c, e1, w, ang, r0, f0, hot, warm, a, ph, front);
            }
            GL11.glEnd();
        }
    }

    private void diskVertex(double[] c, double[] e1, double[] w, double ang, double r, double f, int hot, int warm,
                            float a, double ph, boolean front) {
        int col = SkyLib.mix(hot, warm, (float) Math.min(1.0, f * 1.4));
        if (f > 0.6) col = SkyLib.mix(col, RED_EDGE, (float) ((f - 0.6) / 0.4) * 0.7f);
        double doppler = 1.0 + 0.45 * Math.cos(ang);
        double streak = 0.78 + 0.22 * Math.sin(ang * 9 - ph * (2.2 - f) + f * 17);
        col = SkyLib.shade(col, (float) Math.min(1.35, doppler * streak));
        if (!front) col = SkyLib.shade(col, 0.85f);
        float al = a * (float) Math.pow(1 - f, 1.1);
        SkyLib.color(SkyLib.alpha(col, al));
        SkyLib.emit(c, e1, w, Math.cos(ang) * r, Math.sin(ang) * r);
    }

    /** Image du disque déviée par la gravité : un halo autour de l'ombre, plus épais en haut et en bas. */
    private void lensRing(double[] c, double[] e1, double[] e2, double rs, int hot, int warm, float a, double ph) {
        final int steps = 72;
        int base = SkyLib.mix(hot, warm, 0.35f);
        for (int part = 0; part < 2; part++) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= steps; j++) {
                double ang = 2 * Math.PI * j / steps;
                double thick = 0.25 + 0.55 * Math.pow(Math.abs(Math.sin(ang)), 1.5);
                double rIn = rs * 1.08, rMid = rs * (1.1 + thick * 0.35), rOut = rs * (1.12 + thick);
                double streak = 0.8 + 0.2 * Math.sin(ang * 7 + ph * 1.5);
                int col = SkyLib.shade(base, (float) ((1.0 + 0.3 * Math.cos(ang)) * streak));
                float peak = a * 0.75f;
                double ca = Math.cos(ang), sa = Math.sin(ang);
                if (part == 0) {
                    SkyLib.color(SkyLib.alpha(col, a * 0.3f));
                    SkyLib.emit(c, e1, e2, ca * rIn, sa * rIn);
                    SkyLib.color(SkyLib.alpha(col, peak));
                    SkyLib.emit(c, e1, e2, ca * rMid, sa * rMid);
                } else {
                    SkyLib.color(SkyLib.alpha(col, peak));
                    SkyLib.emit(c, e1, e2, ca * rMid, sa * rMid);
                    SkyLib.color(SkyLib.alpha(col, 0f));
                    SkyLib.emit(c, e1, e2, ca * rOut, sa * rOut);
                }
            }
            GL11.glEnd();
        }
    }

    /** L'ombre : un disque noir (assombrit seulement, n'éclaire jamais). */
    private void shadow(double[] c, double[] e1, double[] e2, double rs, float a) {
        final int seg = 48;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        SkyLib.color(SkyLib.alpha(0xFF000000, a));
        SkyLib.emit(c, e1, e2, 0, 0);
        for (int j = 0; j <= seg; j++) {
            double ang = 2 * Math.PI * j / seg;
            SkyLib.emit(c, e1, e2, Math.cos(ang) * rs, Math.sin(ang) * rs);
        }
        GL11.glEnd();
    }

    /** Fin anneau lumineux juste au bord de l'ombre, avec un léger halo. */
    private void photonRing(double[] c, double[] e1, double[] e2, double rs, int hot, int warm, float a) {
        final int seg = 72;
        int ring = SkyLib.mix(hot, 0xFFFFFFFF, 0.3f);
        int glow = SkyLib.mix(hot, warm, 0.5f);
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int j = 0; j <= seg; j++) {
            double ang = 2 * Math.PI * j / seg, ca = Math.cos(ang), sa = Math.sin(ang);
            SkyLib.color(SkyLib.alpha(ring, a * 0.95f));
            SkyLib.emit(c, e1, e2, ca * rs, sa * rs);
            SkyLib.color(SkyLib.alpha(ring, a * 0.95f));
            SkyLib.emit(c, e1, e2, ca * rs * 1.06, sa * rs * 1.06);
        }
        GL11.glEnd();
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int j = 0; j <= seg; j++) {
            double ang = 2 * Math.PI * j / seg, ca = Math.cos(ang), sa = Math.sin(ang);
            SkyLib.color(SkyLib.alpha(glow, a * 0.35f));
            SkyLib.emit(c, e1, e2, ca * rs * 1.06, sa * rs * 1.06);
            SkyLib.color(SkyLib.alpha(glow, 0f));
            SkyLib.emit(c, e1, e2, ca * rs * 1.35, sa * rs * 1.35);
        }
        GL11.glEnd();
    }
}
