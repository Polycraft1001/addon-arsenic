import arsenic.asm.RequiresPlayer;
import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderWorldLast;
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
import java.util.List;
import java.util.Random;

/** Sapin décoratif côté client (aucun bloc posé), avec boules et guirlande clignotantes. */
@ModuleInfo(name = "GhostTree", description = "Un sapin décoratif côté client, à la position choisie",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class GhostTree extends Module {

    public final DoubleProperty posX = new DoubleProperty("X", new DoubleValue(-100000, 100000, 0, 0.5));
    public final DoubleProperty posY = new DoubleProperty("Y", new DoubleValue(0, 256, 64, 0.5));
    public final DoubleProperty posZ = new DoubleProperty("Z", new DoubleValue(-100000, 100000, 0, 0.5));
    public final ButtonProperty here = new ButtonProperty("Position actuelle", () -> this.placeHere());
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 4, 1.5, 0.1));
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.2, 1, 0.85, 0.05));
    public final DoubleProperty blink = new DoubleProperty("Clignotement", new DoubleValue(0, 3, 1, 0.1));
    public final BooleanProperty garland = new BooleanProperty("Guirlande", true);

    // couches du sapin : {base Y, rayon, pointe Y}
    private static final double[][] LAYERS = {{0.5, 1.4, 2.0}, {1.3, 1.1, 2.6}, {2.0, 0.8, 3.2}};
    private static final int GARLAND = 48;
    private final List<double[]> baubles = buildBaubles(); // {x, y, z, couleur}
    private final boolean[] lit = new boolean[64];
    private int chase;
    private double starPhase, prevStarPhase;

    private static List<double[]> buildBaubles() {
        List<double[]> out = new ArrayList<>();
        Random r = new Random(1225);
        for (double[] l : LAYERS) {
            int n = (int) (l[1] * 9);
            for (int i = 0; i < n; i++) {
                double f = 0.1 + r.nextDouble() * 0.6;
                double ang = r.nextDouble() * Math.PI * 2;
                double rad = l[1] * (1 - f) + 0.02;
                out.add(new double[]{Math.cos(ang) * rad, l[0] + (l[2] - l[0]) * f - 0.06, Math.sin(ang) * rad,
                        r.nextInt(NoelLib.BAUBLES.length)});
            }
        }
        return out;
    }

    private static double radiusAt(double y) {
        double best = 0;
        for (double[] l : LAYERS) {
            if (y < l[0] || y > l[2]) continue;
            best = Math.max(best, l[1] * (1 - (y - l[0]) / (l[2] - l[0])));
        }
        return best;
    }

    private void placeHere() {
        if (mc.thePlayer == null) return;
        posX.getValue().setInput(Math.floor(mc.thePlayer.posX));
        posY.getValue().setInput(Math.floor(mc.thePlayer.posY));
        posZ.getValue().setInput(Math.floor(mc.thePlayer.posZ));
    }

    @Override
    protected void onEnable() {
        boolean unset = posX.getValue().getInput() == 0 && posZ.getValue().getInput() == 0;
        if (unset) placeHere();
    }

    @EventLink
    public final Listener<EventTick> onTick = event -> {
        double speed = blink.getValue().getInput();
        for (int i = 0; i < lit.length; i++)
            if (NoelLib.RNG.nextDouble() < 0.05 * speed) lit[i] = !lit[i];
        if (speed > 0 && NoelLib.RNG.nextDouble() < 0.3 * speed) chase++;
        prevStarPhase = starPhase;
        starPhase += 0.08;
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.theWorld == null) return;
        double x = posX.getValue().getInput() + 0.5, y = posY.getValue().getInput(), z = posZ.getValue().getInput() + 0.5;
        double dx = x - NoelLib.camX(), dy = y - NoelLib.camY(), dz = z - NoelLib.camZ();
        if (dx * dx + dy * dy + dz * dz > 200 * 200) return;
        float pt = event.partialTicks;
        float op = (float) opacity.getValue().getInput();
        double s = size.getValue().getInput();
        NoelLib.begin(op >= 0.99f);
        try {
            GL11.glTranslated(dx, dy, dz);
            GL11.glScaled(s, s, s);
            // tronc
            NoelLib.box(-0.18, 0, -0.18, 0.18, 0.55, 0.18, NoelLib.alpha(NoelLib.BROWN, op));
            // feuillage
            for (double[] l : LAYERS)
                NoelLib.cone(0, l[0], 0, l[1], 0, l[2], 0, 8, 0, NoelLib.alpha(NoelLib.DARK_GREEN, op),
                        NoelLib.alpha(NoelLib.GREEN, op), true);
            // boules
            for (int i = 0; i < baubles.size(); i++) {
                double[] b = baubles.get(i);
                int c = NoelLib.BAUBLES[(int) b[3]];
                if (!lit[i % lit.length]) c = NoelLib.shade(c, 0.45f);
                NoelLib.sphere(b[0], b[1], b[2], 0.09, NoelLib.alpha(c, op), 8, 6);
            }
            // étoile
            float tw = 0.85f + 0.15f * (float) Math.sin(NoelLib.lerp(prevStarPhase, starPhase, pt) * 2);
            GL11.glPushMatrix();
            GL11.glTranslated(0, 3.42, 0);
            GL11.glScalef(tw, tw, tw);
            for (int k = 0; k < 2; k++) {
                NoelLib.flatStar(0.3, 0.12, 5, NoelLib.alpha(NoelLib.WHITE, op), NoelLib.alpha(NoelLib.GOLD, op));
                GL11.glRotatef(90f, 0f, 1f, 0f);
            }
            GL11.glPopMatrix();
            // guirlande (petites lumières en spirale)
            if (garland.getValue()) {
                double[] ax = NoelLib.cameraAxes();
                GL11.glBegin(GL11.GL_QUADS);
                for (int i = 0; i < GARLAND; i++) {
                    double t = i / (double) GARLAND;
                    double gy = 0.6 + t * 2.4;
                    double gr = radiusAt(gy) + 0.04;
                    double ang = t * Math.PI * 2 * 4;
                    boolean on = ((i + chase) % 4) != 0;
                    int c = NoelLib.FESTIVE[i % NoelLib.FESTIVE.length];
                    NoelLib.color(NoelLib.alpha(on ? c : NoelLib.shade(c, 0.35f), op));
                    NoelLib.spriteQuads(Math.cos(ang) * gr, gy, Math.sin(ang) * gr, on ? 0.06 : 0.045, 0, ax, on);
                }
                GL11.glEnd();
            }
        } finally {
            NoelLib.end();
        }
    };
}
