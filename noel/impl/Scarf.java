import arsenic.asm.RequiresPlayer;
import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderWorldLast;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/** Écharpe rayée rouge/blanche autour de NOTRE cou, qui flotte derrière nous selon la vitesse (3e personne). */
@ModuleInfo(name = "Scarf", description = "Une écharpe rayée qui flotte derrière vous (3e personne)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Scarf extends Module {

    public final DoubleProperty length = new DoubleProperty("Longueur", new DoubleValue(0.4, 1.5, 0.8, 0.05));
    public final DoubleProperty width = new DoubleProperty("Largeur", new DoubleValue(0.06, 0.25, 0.13, 0.01));
    public final DoubleProperty wave = new DoubleProperty("Ondulation", new DoubleValue(0, 2, 1, 0.1));

    private static final int SEGMENTS = 10;
    private double lift, prevLift, phase, prevPhase;

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        if (mc.thePlayer == null) return;
        prevLift = lift;
        prevPhase = phase;
        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX, dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        double speed = Math.sqrt(dx * dx + dz * dz);
        double target = Math.min(1.0, speed / 0.28);
        if (mc.thePlayer.motionY < -0.3) target = Math.max(target, 0.6);
        lift += (target - lift) * 0.2;
        phase += 0.25 + lift * 0.6;
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (!NoelLib.canDrawOnSelf(false)) return;
        float pt = event.partialTicks;
        double l = NoelLib.lerp(prevLift, lift, pt), ph = NoelLib.lerp(prevPhase, phase, pt);
        double neck = 1.406;
        NoelLib.begin(true);
        try {
            NoelLib.applyBodyFrame(mc.thePlayer, pt);
            // tour de cou
            double y1 = neck - 0.14, y2 = neck - 0.02;
            NoelLib.box(-0.27, y1, 0.12, 0.27, y2, 0.16, NoelLib.RED);
            NoelLib.box(-0.27, y1, -0.16, 0.27, y2, -0.12, NoelLib.RED);
            NoelLib.box(-0.27, y1, -0.16, -0.23, y2, 0.16, NoelLib.RED);
            NoelLib.box(0.23, y1, -0.16, 0.27, y2, 0.16, NoelLib.RED);
            NoelLib.box(-0.275, neck - 0.09, 0.11, 0.275, neck - 0.07, 0.165, NoelLib.WHITE);
            // deux pans qui flottent derrière
            drawTail(0.1, neck - 0.1, length.getValue().getInput(), l, ph);
            drawTail(-0.04, neck - 0.11, length.getValue().getInput() * 0.75, l, ph + 1.3);
        } finally {
            NoelLib.end();
        }
    };

    private void drawTail(double sx, double sy, double len, double l, double ph) {
        double w = width.getValue().getInput() / 2, amp = 0.06 * wave.getValue().getInput() * (0.3 + l);
        double ang = 0.15 + 1.15 * l; // 0.15 rad : pend ; ~1.3 rad : presque à l'horizontale
        double[][] pts = new double[SEGMENTS + 1][];
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            double x = sx + Math.sin(ph - t * 5) * amp * t;
            double y = sy - Math.cos(ang) * t * len + Math.cos(ph * 1.3 - t * 6) * amp * t * 0.5;
            double z = -0.16 - Math.sin(ang) * t * len;
            pts[i] = new double[]{x, y, z};
        }
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < SEGMENTS; i++) {
            double[] a = pts[i], b = pts[i + 1];
            NoelLib.color(NoelLib.shade(i % 2 == 0 ? NoelLib.RED : NoelLib.WHITE, 0.85f + 0.15f * (float) Math.cos(ph + i)));
            NoelLib.v(a[0] - w, a[1], a[2]);
            NoelLib.v(a[0] + w, a[1], a[2]);
            NoelLib.v(b[0] + w, b[1], b[2]);
            NoelLib.v(b[0] - w, b[1], b[2]);
        }
        GL11.glEnd();
        // franges
        double[] e = pts[SEGMENTS];
        GL11.glLineWidth(1.5f);
        for (int k = 0; k < 4; k++) {
            double fx = e[0] - w + (2 * w) * (k + 0.5) / 4;
            NoelLib.line(fx, e[1], e[2], fx, e[1] - 0.05 * Math.cos(ang), e[2] - 0.05 * Math.sin(ang), NoelLib.WHITE);
        }
    }
}
