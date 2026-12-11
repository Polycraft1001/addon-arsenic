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
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * Un vrai ciel étoilé : jusqu'à 4000 étoiles de tailles et de couleurs variées qui scintillent,
 * quelques étoiles très brillantes avec des éclats en croix, et une Voie lactée (nuages doux + bandes de poussière).
 * Le tout tourne avec le ciel comme les étoiles vanilla. Transparence normale, derrière le relief.
 */
@ModuleInfo(name = "StarField", description = "Des milliers d'étoiles colorées qui scintillent et une Voie lactée",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class StarField extends Module {

    public final DoubleProperty count = new DoubleProperty("Étoiles", new DoubleValue(300, 4000, 2000, 100));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.3, 3, 1, 0.1));
    public final DoubleProperty brightness = new DoubleProperty("Luminosité", new DoubleValue(0.2, 1, 0.9, 0.05));
    public final BooleanProperty twinkle = new BooleanProperty("Scintillement", true);
    public final BooleanProperty colours = new BooleanProperty("Étoiles colorées", true);
    public final BooleanProperty sparkles = new BooleanProperty("Éclats", true);
    public final BooleanProperty milkyWay = new BooleanProperty("Voie lactée", true);
    @ShowWhen(property = "Voie lactée", is = "true")
    public final DoubleProperty milkyIntensity = new DoubleProperty("Intensité voie lactée", new DoubleValue(0.05, 0.6, 0.3, 0.05));
    public final BooleanProperty followSky = new BooleanProperty("Tourne avec le ciel", true);
    public final DoubleProperty seed = new DoubleProperty("Graine", new DoubleValue(1, 100, 42, 1));

    private static final int[] PALETTE = {0xFFFFFFFF, 0xFFD6E4FF, 0xFFA9C6FF, 0xFFFFF3D1, 0xFFFFD6A3, 0xFFFFB39C};
    private static final float[] PALETTE_WEIGHT = {0.40f, 0.22f, 0.10f, 0.14f, 0.09f, 0.05f};
    private static final int MW_VIOLET = 0xFF8C7BD8;
    private static final int MW_BLUE = 0xFF6F98E6;
    private static final int MW_CORE = 0xFFEBCDA9;
    private static final int MW_DUST = 0xFF04050A;

    private double[][] starDir = new double[0][];
    private float[] starSize = new float[0];
    private float[] starBright = new float[0];
    private float[] starPhase = new float[0];
    private float[] starSpeed = new float[0];
    private int[] starColour = new int[0];

    private double[][] blobDir = new double[0][];
    private float[] blobSize = new float[0];
    private float[] blobAlpha = new float[0];
    private int[] blobColour = new int[0];

    private int builtSeed = -1, builtCount = -1;
    private double time, prevTime;

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        prevTime = time;
        time += 1;
        int s = (int) seed.getValue().getInput(), n = (int) count.getValue().getInput();
        if (s != builtSeed || n != builtCount) rebuild(s, n);
    };

    private static int pick(Random r) {
        float x = r.nextFloat(), acc = 0f;
        for (int i = 0; i < PALETTE.length; i++) {
            acc += PALETTE_WEIGHT[i];
            if (x <= acc) return PALETTE[i];
        }
        return PALETTE[0];
    }

    /** Tout est tiré d'une graine fixe : le même ciel d'une session à l'autre. */
    private void rebuild(int s, int n) {
        Random r = new Random(s * 104729L);
        // plan de la Voie lactée (dans le repère des étoiles)
        double[] nrm = SkyLib.normalize(new double[]{0.35, 0.62, 0.70});
        double[] ax = SkyLib.normalize(SkyLib.cross(nrm, new double[]{0, 1, 0}));
        double[] bx = SkyLib.cross(nrm, ax);

        double[][] dirs = new double[n][];
        float[] sizes = new float[n], brights = new float[n], phases = new float[n], speeds = new float[n];
        int[] cols = new int[n];
        for (int i = 0; i < n; i++) {
            double[] d;
            if (i < n * 0.4) {
                double u = r.nextDouble() * Math.PI * 2, off = r.nextGaussian() * 0.11;
                d = SkyLib.normalize(new double[]{
                        ax[0] * Math.cos(u) + bx[0] * Math.sin(u) + nrm[0] * off,
                        ax[1] * Math.cos(u) + bx[1] * Math.sin(u) + nrm[1] * off,
                        ax[2] * Math.cos(u) + bx[2] * Math.sin(u) + nrm[2] * off});
            } else {
                d = SkyLib.randomDir(r);
            }
            dirs[i] = d;
            double m = r.nextDouble();
            sizes[i] = (float) (0.12 + 0.32 * Math.pow(m, 5));        // diamètre apparent en degrés
            brights[i] = (float) (0.35 + 0.65 * Math.pow(m, 1.5));
            phases[i] = r.nextFloat() * 6.283f;
            speeds[i] = 0.04f + r.nextFloat() * 0.14f;
            cols[i] = pick(r);
        }

        final int glow = 110, dust = 28;
        double[][] bd = new double[glow + dust][];
        float[] bs = new float[glow + dust], ba = new float[glow + dust];
        int[] bc = new int[glow + dust];
        for (int i = 0; i < glow + dust; i++) {
            boolean isDust = i >= glow;
            double u = r.nextDouble() * Math.PI * 2;
            double off = r.nextGaussian() * (isDust ? 0.025 : 0.07);
            bd[i] = SkyLib.normalize(new double[]{
                    ax[0] * Math.cos(u) + bx[0] * Math.sin(u) + nrm[0] * off,
                    ax[1] * Math.cos(u) + bx[1] * Math.sin(u) + nrm[1] * off,
                    ax[2] * Math.cos(u) + bx[2] * Math.sin(u) + nrm[2] * off});
            // distance au « cœur » de la galaxie (u = 0) : plus chaud et plus épais près du cœur
            double core = Math.max(0, Math.cos(u));
            core = core * core * core;
            if (isDust) {
                bs[i] = (float) (3 + r.nextDouble() * 6);
                ba[i] = (float) (0.5 + 0.5 * r.nextDouble());
                bc[i] = MW_DUST;
            } else {
                bs[i] = (float) (7 + r.nextDouble() * 11 + core * 8);
                ba[i] = (float) (0.35 + 0.45 * r.nextDouble() + core * 0.4);
                bc[i] = SkyLib.mix(SkyLib.mix(MW_BLUE, MW_VIOLET, r.nextFloat()), MW_CORE, (float) core);
            }
        }

        starDir = dirs;
        starSize = sizes;
        starBright = brights;
        starPhase = phases;
        starSpeed = speeds;
        starColour = cols;
        blobDir = bd;
        blobSize = bs;
        blobAlpha = ba;
        blobColour = bc;
        builtSeed = s;
        builtCount = n;
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (mc.theWorld == null || !SkyLib.isOverworld() || starDir.length == 0) return;
        float pt = event.partialTicks;
        float vis = SkyLib.nightFactor(pt) * SkyLib.clearSky(pt);
        if (vis <= 0.01f) return;
        float angle = followSky.getValue() ? SkyLib.celestialAngle(pt) : 0f;
        double t = SkyLib.lerp(prevTime, time, pt);
        float bright = (float) brightness.getValue().getInput();
        double sz = size.getValue().getInput();
        boolean doTwinkle = twinkle.getValue(), doColour = colours.getValue(), doSparkle = sparkles.getValue();

        SkyLib.begin();
        try {
            if (milkyWay.getValue()) {
                float mi = vis * (float) milkyIntensity.getValue().getInput() * 0.4f; // plafond : 0,6 * 0,4 = 0,24
                for (int i = 0; i < blobDir.length; i++) {
                    double[] d = SkyLib.celestial(blobDir[i], angle);
                    float h = SkyLib.horizonFade(d[1]);
                    if (h <= 0f) continue;
                    double[][] b = SkyLib.basis(d);
                    SkyLib.softDisc(SkyLib.scale(d, SkyLib.R), b[0], b[1], SkyLib.radiusFor(blobSize[i]),
                            blobColour[i], Math.min(0.3f, mi * blobAlpha[i] * h));
                }
            }

            GL11.glBegin(GL11.GL_QUADS);
            for (int i = 0; i < starDir.length; i++) {
                double[] d = SkyLib.celestial(starDir[i], angle);
                float h = SkyLib.horizonFade(d[1]);
                if (h <= 0f) continue;
                float tw = doTwinkle ? 0.6f + 0.4f * (float) Math.sin(t * starSpeed[i] + starPhase[i]) : 1f;
                float a = vis * bright * starBright[i] * tw * h;
                if (a <= 0.02f) continue;
                double[][] b = SkyLib.basis(d);
                double[] c = SkyLib.scale(d, SkyLib.R);
                double hs = SkyLib.radiusFor(starSize[i] * sz);
                int colour = doColour ? starColour[i] : 0xFFFFFFFF;
                SkyLib.color(SkyLib.alpha(colour, a));
                SkyLib.quad(c, b[0], b[1], hs, hs);
                if (doSparkle && starSize[i] > 0.36f) {
                    SkyLib.color(SkyLib.alpha(colour, a * 0.45f));
                    double len = hs * 4.5, th = hs * 0.22;
                    SkyLib.quad(c, b[0], b[1], len, th);
                    SkyLib.quad(c, b[0], b[1], th, len);
                }
            }
            GL11.glEnd();
        } finally {
            SkyLib.end();
        }
    };
}
