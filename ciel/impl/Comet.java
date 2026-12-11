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
 * Une grande comète : noyau brillant, chevelure (coma), queue d'ions bleue bien droite avec des filaments,
 * et queue de poussière dorée, large et courbée. Les queues pointent toujours à l'opposé du soleil, comme en vrai.
 */
@ModuleInfo(name = "Comet", description = "Une grande comète à double queue, toujours tournée à l'opposé du soleil",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Comet extends Module {

    public final DoubleProperty azimuth = new DoubleProperty("Azimut", new DoubleValue(0, 360, 300, 5));
    public final DoubleProperty elevation = new DoubleProperty("Hauteur", new DoubleValue(8, 80, 28, 1));
    public final DoubleProperty headSize = new DoubleProperty("Taille tête", new DoubleValue(0.5, 5, 1.6, 0.1));
    public final DoubleProperty tailLength = new DoubleProperty("Longueur queue", new DoubleValue(8, 80, 38, 1));
    public final ColourProperty nucleusColour = new ColourProperty("Couleur noyau", 0xFFEFFBFF);
    public final ColourProperty ionColour = new ColourProperty("Couleur queue d'ions", 0xFF59B6FF);
    public final BooleanProperty doubleTail = new BooleanProperty("Queue de poussière", true);
    @ShowWhen(property = "Queue de poussière", is = "true")
    public final ColourProperty dustColour = new ColourProperty("Couleur poussière", 0xFFFFE2B0);
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.2, 1, 0.8, 0.05));
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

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
        vis *= SkyLib.clearSky(pt) * (float) opacity.getValue().getInput();
        if (vis <= 0.01f) return;

        double t = SkyLib.lerp(prevTime, time, pt);
        double az = azimuth.getValue().getInput(), el = elevation.getValue().getInput();
        double[] d = SkyLib.skyDir(az, el);
        double[] c = SkyLib.at(az, el);
        double[][] b = SkyLib.basis(d);

        // direction de la queue : à l'opposé du soleil, projetée sur le ciel autour de la comète
        double[] sun = SkyLib.sunDir(pt);
        double[] anti = {-sun[0], -sun[1], -sun[2]};
        double k = SkyLib.dot(anti, d);
        double[] tdir = {anti[0] - k * d[0], anti[1] - k * d[1], anti[2] - k * d[2]};
        tdir = Math.sqrt(SkyLib.dot(tdir, tdir)) < 0.05 ? b[1] : SkyLib.normalize(tdir);
        double[] side = SkyLib.normalize(SkyLib.cross(d, tdir));

        double len = Math.toRadians(tailLength.getValue().getInput());
        double lenDeg = tailLength.getValue().getInput();
        double hr = SkyLib.radiusFor(headSize.getValue().getInput());
        int nucleus = SkyLib.opaque(nucleusColour.getValue());
        int ion = SkyLib.opaque(ionColour.getValue());
        int dust = SkyLib.opaque(dustColour.getValue());
        float flick = 0.85f + 0.15f * (float) Math.sin(t * 0.05);

        SkyLib.begin();
        try {
            if (doubleTail.getValue()) {
                tail(d, tdir, side, len * 0.75, 0.35, hr * 1.2, SkyLib.radiusFor(lenDeg * 0.22), dust, vis * 0.38f);
            }
            tail(d, tdir, side, len, 0, hr * 0.8, SkyLib.radiusFor(lenDeg * 0.07), ion, vis * 0.5f * flick);
            // filaments de la queue d'ions
            for (int f = -1; f <= 1; f++) {
                double[] td = SkyLib.normalize(SkyLib.add(tdir, side, f * 0.04));
                double[] sd = SkyLib.normalize(SkyLib.cross(d, td));
                float fa = vis * 0.3f * (0.7f + 0.3f * (float) Math.sin(t * 0.08 + f * 2.1));
                tail(d, td, sd, len * (0.85 + 0.05 * (f + 1)), 0, hr * 0.15, SkyLib.radiusFor(lenDeg * 0.012),
                        SkyLib.mix(ion, 0xFFFFFFFF, 0.3f), fa);
            }
            // chevelure et noyau
            SkyLib.softDisc(c, b[0], b[1], hr * 3.2, SkyLib.mix(ion, nucleus, 0.5f), vis * 0.4f);
            SkyLib.softDisc(c, b[0], b[1], hr * 1.4, nucleus, vis * 0.8f);
            GL11.glBegin(GL11.GL_QUADS);
            SkyLib.color(SkyLib.alpha(nucleus, vis));
            SkyLib.quad(c, b[0], b[1], hr * 0.35, hr * 0.35);
            GL11.glEnd();
        } finally {
            SkyLib.end();
        }
    };

    /** Queue en deux demi-rubans : opaque au centre, transparente sur les bords et au bout. */
    private void tail(double[] d, double[] tdir, double[] side, double len, double curve, double w0, double w1,
                      int col, float a) {
        if (a <= 0.005f) return;
        final int seg = 32;
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= seg; j++) {
                double f = j / (double) seg, ang = len * f;
                double bend = curve * f * f * len;
                double[] p = SkyLib.normalize(new double[]{
                        d[0] * Math.cos(ang) + tdir[0] * Math.sin(ang) + side[0] * bend,
                        d[1] * Math.cos(ang) + tdir[1] * Math.sin(ang) + side[1] * bend,
                        d[2] * Math.cos(ang) + tdir[2] * Math.sin(ang) + side[2] * bend});
                p = SkyLib.scale(p, SkyLib.R);
                double w = SkyLib.lerp(w0, w1, Math.sqrt(f));
                float fa = a * (float) Math.pow(1 - f, 1.3) * (float) Math.min(1.0, f * 12 + 0.25);
                SkyLib.color(SkyLib.alpha(col, fa));
                GL11.glVertex3d(p[0], p[1], p[2]);
                SkyLib.color(SkyLib.alpha(col, 0f));
                GL11.glVertex3d(p[0] + side[0] * w * sgn, p[1] + side[1] * w * sgn, p[2] + side[2] * w * sgn);
            }
            GL11.glEnd();
        }
    }
}
