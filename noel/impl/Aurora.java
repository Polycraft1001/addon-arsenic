import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderSky;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.BooleanProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/**
 * Rubans d'aurore boréale dans le ciel, dessinés après le ciel vanilla et donc derrière le relief.
 * Transparence normale (jamais additive), alpha limité : le monde n'est pas éclairé.
 */
@ModuleInfo(name = "Aurora", description = "Aurore boréale dans le ciel de nuit, sans éclaircir le monde",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Aurora extends Module {

    public final DoubleProperty intensity = new DoubleProperty("Intensité", new DoubleValue(0.1, 1, 0.6, 0.05));
    public final DoubleProperty speed = new DoubleProperty("Vitesse", new DoubleValue(0.1, 3, 1, 0.1));
    public final DoubleProperty ribbons = new DoubleProperty("Rubans", new DoubleValue(1, 5, 3, 1));
    public final DoubleProperty direction = new DoubleProperty("Direction", new DoubleValue(0, 360, 0, 5));
    public final BooleanProperty nightOnly = new BooleanProperty("Nuit seulement", true);

    private static final double R = 90;
    private static final int STEPS = 64;
    private double time, prevTime;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 0.04 * speed.getValue().getInput();
    };

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !NoelLib.isOverworld()) return;
        float pt = event.partialTicks;
        float vis = nightOnly.getValue() ? NoelLib.nightFactor(pt) : 1f;
        vis *= 1f - mc.theWorld.getRainStrength(pt);
        float a = vis * (float) intensity.getValue().getInput() * 0.55f; // plafonné : lueur douce
        if (a <= 0.01f) return;
        double t = NoelLib.lerp(prevTime, time, pt);
        int n = (int) ribbons.getValue().getInput();
        NoelLib.beginSky();
        try {
            for (int k = 0; k < n; k++) drawRibbon(k, n, t, a);
        } finally {
            NoelLib.end();
        }
    };

    private void drawRibbon(int k, int n, double t, float a) {
        double center = direction.getValue().getInput() + (k - (n - 1) / 2.0) * 18;
        double baseEl = 16 + k * 5;
        // 4 rangées : fondu bas, base verte, milieu violet, haut transparent
        double[][][] rows = new double[4][STEPS + 1][];
        float[] alphas = new float[STEPS + 1];
        int[] lowColors = new int[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double f = i / (double) STEPS;
            double az = center + (f - 0.5) * 150 + Math.sin(f * 7 + t * 0.8 + k) * 4;
            double el = baseEl + Math.sin(f * 5 + t + k * 1.7) * 3.5;
            double h = 10 + Math.sin(f * 9 - t * 1.3 + k) * 4;
            double drift = Math.sin(f * 4 + t) * 2;
            rows[0][i] = NoelLib.skyDir(az, el - 2.5);
            rows[1][i] = NoelLib.skyDir(az, el);
            rows[2][i] = NoelLib.skyDir(az + drift * 0.5, el + h * 0.45);
            rows[3][i] = NoelLib.skyDir(az + drift, el + h);
            float edge = (float) Math.sin(f * Math.PI);
            float flicker = 0.75f + 0.25f * (float) Math.sin(f * 23 + t * 2.1 + k);
            alphas[i] = a * edge * flicker;
            lowColors[i] = NoelLib.mix(NoelLib.AURORA_GREEN, NoelLib.AURORA_VIOLET,
                    (float) (0.5 + 0.5 * Math.sin(f * 3 + t * 0.5 + k)) * 0.35f);
        }
        for (int band = 0; band < 3; band++) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= STEPS; i++) {
                int cLow, cHigh;
                float aLow, aHigh;
                if (band == 0) {
                    cLow = lowColors[i]; aLow = 0f;
                    cHigh = lowColors[i]; aHigh = alphas[i];
                } else if (band == 1) {
                    cLow = lowColors[i]; aLow = alphas[i];
                    cHigh = NoelLib.AURORA_VIOLET; aHigh = alphas[i] * 0.6f;
                } else {
                    cLow = NoelLib.AURORA_VIOLET; aLow = alphas[i] * 0.6f;
                    cHigh = NoelLib.AURORA_VIOLET; aHigh = 0f;
                }
                double[] lo = rows[band][i], hi = rows[band + 1][i];
                NoelLib.color(NoelLib.alpha(cLow, aLow));
                NoelLib.v(lo[0] * R, lo[1] * R, lo[2] * R);
                NoelLib.color(NoelLib.alpha(cHigh, aHigh));
                NoelLib.v(hi[0] * R, hi[1] * R, hi[2] * R);
            }
            GL11.glEnd();
        }
    }
}
