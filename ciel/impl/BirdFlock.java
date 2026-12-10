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

import java.util.Random;

/**
 * De temps en temps, une volée d'oiseaux en V traverse le ciel (silhouettes sombres qui battent des ailes).
 * Ce sont des dessins dans le ciel, pas des entités : derrière le relief, aucun lien avec le monde ou le serveur.
 */
@ModuleInfo(name = "BirdFlock", description = "Une volée d'oiseaux en V traverse le ciel de temps en temps",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class BirdFlock extends Module {

    private final Random random = new Random();
    private boolean requestLaunch;
    private boolean active;
    private int cooldown;
    private double progress, prevProgress, flap, prevFlap;
    private double startAz, baseEl;
    private int dirSign = 1, birds;
    private float[] birdPhase = new float[0];

    public final DoubleProperty interval = new DoubleProperty("Intervalle (min)", new DoubleValue(0.5, 10, 2, 0.5));
    public final DoubleProperty count = new DoubleProperty("Oiseaux", new DoubleValue(3, 15, 7, 1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 3, 1, 0.1));
    public final DoubleProperty speed = new DoubleProperty("Vitesse", new DoubleValue(0.3, 3, 1, 0.1));
    public final BooleanProperty dayOnly = new BooleanProperty("Jour seulement", true);
    public final ButtonProperty launchNow = new ButtonProperty("Lancer une volée", () -> this.requestLaunch = true);

    private static final int BIRD_COLOUR = 0xFF22232A;
    private static final double SWEEP = 150.0;     // degrés parcourus pendant la traversée
    private static final double DURATION = 500.0;  // ticks à vitesse 1 (25 s)

    @Override
    protected void onEnable() {
        active = false;
        cooldown = 100 + random.nextInt(200);
    }

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        if (requestLaunch) {
            requestLaunch = false;
            start();
        }
        if (!active) {
            if (--cooldown <= 0) {
                if (visibility(1f) > 0.05f) start();
                else cooldown = 600; // réessaie dans 30 s
            }
            return;
        }
        prevProgress = progress;
        prevFlap = flap;
        progress += speed.getValue().getInput() / DURATION;
        flap += 0.45;
        if (prevProgress >= 1.0) {
            active = false;
            resetCooldown();
        }
    };

    private void start() {
        active = true;
        progress = prevProgress = 0;
        flap = prevFlap = 0;
        startAz = random.nextDouble() * 360;
        dirSign = random.nextBoolean() ? 1 : -1;
        baseEl = 18 + random.nextDouble() * 22;
        birds = (int) count.getValue().getInput();
        birdPhase = new float[birds];
        for (int i = 0; i < birds; i++) birdPhase[i] = random.nextFloat() * 1.5f;
    }

    private void resetCooldown() {
        cooldown = (int) (interval.getValue().getInput() * 1200 * (0.6 + random.nextDouble() * 0.8));
    }

    private float visibility(float pt) {
        if (mc.theWorld == null || !SkyLib.isOverworld()) return 0f;
        float v = dayOnly.getValue() ? 1f - SkyLib.nightFactor(pt) : 1f;
        return v * SkyLib.clearSky(pt);
    }

    @EventLink
    public final Listener<EventRenderSky.Post> onSky = event -> {
        if (!active || birdPhase.length == 0) return;
        float pt = event.partialTicks;
        double p = Math.min(1.0, SkyLib.lerp(prevProgress, progress, pt));
        float edge = (float) Math.min(1.0, Math.min(p * 8, (1 - p) * 8));
        float a = visibility(pt) * edge * 0.9f;
        if (a <= 0.01f) return;
        double fl = SkyLib.lerp(prevFlap, flap, pt);
        double spacing = 1.6 * size.getValue().getInput();
        double s = SkyLib.radiusFor(0.9 * size.getValue().getInput());

        SkyLib.begin();
        try {
            SkyLib.color(SkyLib.alpha(BIRD_COLOUR, a));
            GL11.glBegin(GL11.GL_TRIANGLES);
            for (int i = 0; i < birdPhase.length; i++) {
                int rank = (i + 1) / 2;
                int side = i == 0 ? 0 : (i % 2 == 1 ? 1 : -1);
                double az = startAz + dirSign * (SWEEP * p - rank * spacing);
                double el = baseEl + Math.sin(Math.PI * p) * 8 + side * rank * spacing * 0.6
                        + Math.sin(fl * 0.15 + birdPhase[i] * 3) * 0.3;
                double[] d = SkyLib.skyDir(az, el);
                double[][] b = SkyLib.basis(d);
                bird(SkyLib.at(az, el), b[0], b[1], s, Math.sin(fl + birdPhase[i]));
            }
            GL11.glEnd();
        } finally {
            SkyLib.end();
        }
    };

    /** Silhouette en « V » qui bat des ailes : f entre -1 (ailes basses) et 1 (ailes hautes). */
    private void bird(double[] c, double[] r, double[] u, double s, double f) {
        double th = 0.07 * s;
        double y1 = 0.15 * s + f * 0.2 * s;   // coude
        double y2 = 0.05 * s + f * 0.45 * s;  // bout de l'aile
        for (int m = -1; m <= 1; m += 2) {
            double ex = m * 0.45 * s, tx = m * s;
            // épaule -> coude (deux triangles)
            SkyLib.emit(c, r, u, 0, th);
            SkyLib.emit(c, r, u, 0, -th);
            SkyLib.emit(c, r, u, ex, y1 - th * 0.7);
            SkyLib.emit(c, r, u, 0, th);
            SkyLib.emit(c, r, u, ex, y1 - th * 0.7);
            SkyLib.emit(c, r, u, ex, y1 + th * 0.7);
            // coude -> bout
            SkyLib.emit(c, r, u, ex, y1 + th * 0.7);
            SkyLib.emit(c, r, u, ex, y1 - th * 0.7);
            SkyLib.emit(c, r, u, tx, y2);
        }
    }
}
