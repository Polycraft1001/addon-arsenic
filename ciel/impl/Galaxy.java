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

import java.util.Random;

/**
 * Une immense galaxie spirale (style Andromède) : bulbe lumineux, bras spiraux faits de milliers d'étoiles,
 * halo diffus et petites nébuleuses roses. Inclinaison, orientation et nombre de bras réglables, rotation lente.
 */
@ModuleInfo(name = "Galaxy", description = "Une immense galaxie spirale qui tourne lentement dans le ciel de nuit",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Galaxy extends Module {

    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(10, 70, 32, 1));
    public final DoubleProperty azimuth = new DoubleProperty("Azimut", new DoubleValue(0, 360, 230, 5));
    public final DoubleProperty elevation = new DoubleProperty("Hauteur", new DoubleValue(10, 85, 48, 1));
    public final DoubleProperty incline = new DoubleProperty("Inclinaison", new DoubleValue(0, 80, 50, 1));
    public final DoubleProperty roll = new DoubleProperty("Orientation", new DoubleValue(0, 360, 25, 5));
    public final DoubleProperty arms = new DoubleProperty("Bras", new DoubleValue(2, 5, 2, 1));
    public final ColourProperty coreColour = new ColourProperty("Couleur cœur", 0xFFFFE3B3);
    public final ColourProperty armColour = new ColourProperty("Couleur bras", 0xFF86A9FF);
    public final ColourProperty knotColour = new ColourProperty("Couleur nébuleuses", 0xFFFF7FC8);
    public final BooleanProperty spin = new BooleanProperty("Rotation lente", true);
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.1, 1, 0.7, 0.05));
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

    private float[] pr = new float[0];
    private float[] pa = new float[0];
    private float[] psize = new float[0];
    private float[] palpha = new float[0];
    private float[] pmix = new float[0];
    private boolean[] pknot = new boolean[0];
    private float[] hr = new float[0];
    private float[] ha = new float[0];
    private float[] hsize = new float[0];
    private float[] halpha = new float[0];
    private int builtArms = -1;
    private double time, prevTime;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 1;
        int k = (int) arms.getValue().getInput();
        if (k != builtArms) rebuild(k);
    };

    private void rebuild(int k) {
        Random r = new Random(1337L + k);
        final int n = 1800, bulge = 380;
        float[] nr = new float[n], na = new float[n], ns = new float[n], nal = new float[n], nm = new float[n];
        boolean[] nk = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (i < bulge) {
                double rr = Math.abs(r.nextGaussian()) * 0.13;
                nr[i] = (float) rr;
                na[i] = (float) (r.nextDouble() * Math.PI * 2);
                ns[i] = (float) (0.6 + r.nextDouble() * 0.6);
                nal[i] = (float) (0.5 + r.nextDouble() * 0.5);
                nm[i] = (float) (rr * 2);
            } else {
                int arm = i % k;
                double rr = 0.08 + 0.92 * Math.pow(r.nextDouble(), 0.8);
                double ang = arm * Math.PI * 2 / k + rr * 4.2 + r.nextGaussian() * 0.28 * (1.1 - rr * 0.6);
                rr = Math.max(0.02, rr + r.nextGaussian() * 0.03);
                nr[i] = (float) rr;
                na[i] = (float) ang;
                ns[i] = (float) (0.4 + r.nextDouble() * 0.6);
                nal[i] = (float) ((0.35 + r.nextDouble() * 0.65) * (1 - rr * 0.5));
                nm[i] = (float) Math.min(1.0, rr * 1.6);
                nk[i] = rr > 0.3 && r.nextFloat() < 0.06f;
            }
        }
        final int hazeN = 90;
        float[] hr2 = new float[hazeN], ha2 = new float[hazeN], hs2 = new float[hazeN], hal2 = new float[hazeN];
        for (int i = 0; i < hazeN; i++) {
            int arm = i % k;
            double rr = 0.15 + 0.85 * r.nextDouble();
            hr2[i] = (float) rr;
            ha2[i] = (float) (arm * Math.PI * 2 / k + rr * 4.2 + r.nextGaussian() * 0.15);
            hs2[i] = (float) (0.12 + r.nextDouble() * 0.13);
            hal2[i] = (float) ((0.5 + r.nextDouble() * 0.5) * (1 - rr * 0.6));
        }
        pr = nr;
        pa = na;
        psize = ns;
        palpha = nal;
        pmix = nm;
        pknot = nk;
        hr = hr2;
        ha = ha2;
        hsize = hs2;
        halpha = hal2;
        builtArms = k;
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !SkyLib.isOverworld() || pr.length == 0) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? SkyLib.nightFactor(pt) : 1f;
        vis *= SkyLib.clearSky(pt) * (float) opacity.getValue().getInput();
        if (vis <= 0.01f) return;

        double t = SkyLib.lerp(prevTime, time, pt);
        double az = azimuth.getValue().getInput(), el = elevation.getValue().getInput();
        double[] d = SkyLib.skyDir(az, el);
        double[] c = SkyLib.at(az, el);
        double[][] b = SkyLib.basis(d);
        double rad = SkyLib.radiusFor(size.getValue().getInput());
        double rl = Math.toRadians(roll.getValue().getInput()), inc = Math.toRadians(incline.getValue().getInput());
        double cr = Math.cos(rl), sr = Math.sin(rl);
        double[] e1 = {b[0][0] * cr + b[1][0] * sr, b[0][1] * cr + b[1][1] * sr, b[0][2] * cr + b[1][2] * sr};
        double[] e2 = {-b[0][0] * sr + b[1][0] * cr, -b[0][1] * sr + b[1][1] * cr, -b[0][2] * sr + b[1][2] * cr};
        double ci = Math.cos(inc), si = Math.sin(inc);
        double[] w = {e2[0] * ci - d[0] * si, e2[1] * ci - d[1] * si, e2[2] * ci - d[2] * si};
        double spinA = spin.getValue() ? t * 0.0008 : 0;
        int core = SkyLib.opaque(coreColour.getValue());
        int arm = SkyLib.opaque(armColour.getValue());
        int knot = SkyLib.opaque(knotColour.getValue());
        double unit = rad * 0.012;

        SkyLib.begin();
        try {
            // halo du disque, dans le plan incliné
            SkyLib.softDisc(c, e1, w, rad * 0.95, SkyLib.mix(core, arm, 0.6f), vis * 0.14f);
            // brume le long des bras
            for (int i = 0; i < hr.length; i++) {
                double ang = ha[i] + spinA;
                double[] p = SkyLib.offset(c, e1, w, Math.cos(ang) * hr[i] * rad, Math.sin(ang) * hr[i] * rad);
                SkyLib.softDisc(p, b[0], b[1], hsize[i] * rad, SkyLib.mix(core, arm, hr[i]), vis * 0.16f * halpha[i]);
            }
            // bulbe
            SkyLib.softDisc(c, b[0], b[1], rad * 0.32, core, vis * 0.7f);
            SkyLib.softDisc(c, b[0], b[1], rad * 0.12, SkyLib.shade(core, 1.15f), vis * 0.8f);

            // étoiles
            GL11.glBegin(GL11.GL_QUADS);
            for (int i = 0; i < pr.length; i++) {
                double ang = pa[i] + spinA;
                double[] p = SkyLib.offset(c, e1, w, Math.cos(ang) * pr[i] * rad, Math.sin(ang) * pr[i] * rad);
                int col = pknot[i] ? knot : SkyLib.mix(core, arm, pmix[i]);
                float tw = 0.8f + 0.2f * (float) Math.sin(t * 0.07 + i * 1.7);
                double s = psize[i] * unit * (pknot[i] ? 1.8 : 1.0);
                SkyLib.color(SkyLib.alpha(col, Math.min(1f, vis * palpha[i] * tw)));
                SkyLib.quad(p, b[0], b[1], s, s);
            }
            GL11.glEnd();
        } finally {
            SkyLib.end();
        }
    };
}
