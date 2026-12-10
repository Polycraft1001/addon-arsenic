import arsenic.asm.RequiresPlayer;
import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderWorldLast;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/**
 * Sucre d'orge rayé accroché dans le dos de NOTRE joueur (3e personne).
 * Les addons ne peuvent pas remplacer l'objet tenu en main (pas d'event de rendu de la main ni de mixins),
 * d'où cette version « dans le dos ».
 */
@ModuleInfo(name = "CandyCane", description = "Un sucre d'orge accroché dans votre dos (3e personne)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class CandyCane extends Module {

    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 1.6, 1, 0.05));
    public final DoubleProperty tilt = new DoubleProperty("Inclinaison", new DoubleValue(-45, 45, 25, 1));
    public final DoubleProperty thickness = new DoubleProperty("Épaisseur", new DoubleValue(0.02, 0.08, 0.04, 0.005));

    private static final int[] STRIPES = {NoelLib.RED, NoelLib.WHITE};
    private static final double[][] SHAPE = buildShape();

    private static double[][] buildShape() {
        int straight = 8, arc = 8;
        double[][] pts = new double[straight + arc + 2][];
        int k = 0;
        for (int i = 0; i <= straight; i++) pts[k++] = new double[]{0, 0.6 * i / straight, 0};
        for (int i = 1; i <= arc; i++) {
            double a = Math.PI - Math.PI * i / arc;
            pts[k++] = new double[]{0.09 + 0.09 * Math.cos(a), 0.6 + 0.09 * Math.sin(a), 0};
        }
        pts[k] = new double[]{0.18, 0.54, 0};
        return pts;
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (!NoelLib.canDrawOnSelf(false)) return;
        float pt = event.partialTicks;
        double s = size.getValue().getInput();
        NoelLib.begin(true);
        try {
            NoelLib.applyBodyFrame(mc.thePlayer, pt);
            GL11.glTranslated(0, 0.78, -0.19);
            GL11.glRotatef((float) tilt.getValue().getInput(), 0f, 0f, 1f);
            GL11.glScaled(s, s, s);
            GL11.glTranslated(0, -0.05, 0);
            double r = thickness.getValue().getInput();
            NoelLib.tube(SHAPE, r, 8, STRIPES);
            NoelLib.sphere(0, 0, 0, r, NoelLib.RED, 8, 6);
            double[] end = SHAPE[SHAPE.length - 1];
            NoelLib.sphere(end[0], end[1], end[2], r, NoelLib.WHITE, 8, 6);
        } finally {
            NoelLib.end();
        }
    };
}
