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
import arsenic.module.property.impl.EnumProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/** Petit compagnon (bonhomme de neige ou renne au nez rouge) qui flotte à côté de NOTRE joueur. */
@ModuleInfo(name = "Companion", description = "Un petit bonhomme de neige ou un renne qui flotte à côté de vous",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Companion extends Module {

    public enum Kind { Bonhomme, Renne }
    public enum Side { Droite, Gauche }

    public final EnumProperty<Kind> kind = new EnumProperty<>("Compagnon", Kind.Bonhomme);
    public final EnumProperty<Side> side = new EnumProperty<>("Côté", Side.Droite);
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 2, 1, 0.05));
    public final DoubleProperty distance = new DoubleProperty("Distance", new DoubleValue(0.6, 2.5, 1.1, 0.05));
    public final BooleanProperty firstPerson = new BooleanProperty("Visible en 1re personne", true);

    private double x, y, z, px, py, pz, t, pt0;
    private float yaw, prevYaw;
    private boolean placed;

    @Override
    protected void onEnable() {
        placed = false;
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        if (mc.thePlayer == null) return;
        px = x;
        py = y;
        pz = z;
        pt0 = t;
        prevYaw = yaw;
        t += 1;
        float body = mc.thePlayer.renderYawOffset;
        double r = Math.toRadians(body);
        double sgn = side.getValue() == Side.Droite ? 1 : -1;
        double rightX = -Math.cos(r) * sgn, rightZ = -Math.sin(r) * sgn; // droite du joueur (ou gauche)
        double backX = Math.sin(r), backZ = -Math.cos(r);
        double d = distance.getValue().getInput();
        double tx = mc.thePlayer.posX + rightX * d + backX * 0.3;
        double ty = mc.thePlayer.posY + 1.0 + Math.sin(t * 0.1) * 0.08;
        double tz = mc.thePlayer.posZ + rightZ * d + backZ * 0.3;
        double dx = tx - x, dy = ty - y, dz = tz - z;
        if (!placed || dx * dx + dy * dy + dz * dz > 64) {
            x = px = tx;
            y = py = ty;
            z = pz = tz;
            yaw = prevYaw = body;
            placed = true;
            return;
        }
        x += dx * 0.15;
        y += dy * 0.15;
        z += dz * 0.15;
        yaw = NoelLib.lerpAngle(yaw, body, 0.12f);
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (!placed || !NoelLib.canDrawOnSelf(firstPerson.getValue())) return;
        float pt = event.partialTicks;
        double s = size.getValue().getInput();
        double time = NoelLib.lerp(pt0, t, pt);
        NoelLib.begin(true);
        try {
            GL11.glTranslated(NoelLib.lerp(px, x, pt) - NoelLib.camX(), NoelLib.lerp(py, y, pt) - NoelLib.camY(),
                    NoelLib.lerp(pz, z, pt) - NoelLib.camZ());
            GL11.glRotatef(-NoelLib.lerpAngle(prevYaw, yaw, pt), 0f, 1f, 0f);
            GL11.glRotatef((float) Math.sin(time * 0.07) * 6f, 0f, 0f, 1f);
            GL11.glScaled(s, s, s);
            GL11.glLineWidth(2f);
            if (kind.getValue() == Kind.Bonhomme) drawSnowman();
            else drawReindeer(time);
        } finally {
            NoelLib.end();
        }
    };

    private void drawSnowman() {
        NoelLib.sphere(0, 0.2, 0, 0.2, NoelLib.WHITE, 12, 8);
        NoelLib.sphere(0, 0.48, 0, 0.15, NoelLib.WHITE, 12, 8);
        NoelLib.sphere(0, 0.72, 0, 0.11, NoelLib.WHITE, 12, 8);
        // yeux, boutons
        NoelLib.box(-0.05, 0.74, 0.09, -0.025, 0.765, 0.115, NoelLib.BLACK);
        NoelLib.box(0.025, 0.74, 0.09, 0.05, 0.765, 0.115, NoelLib.BLACK);
        NoelLib.box(-0.013, 0.44, 0.14, 0.013, 0.466, 0.16, NoelLib.BLACK);
        NoelLib.box(-0.013, 0.52, 0.135, 0.013, 0.546, 0.155, NoelLib.BLACK);
        // nez carotte
        NoelLib.cone(0, 0.715, 0.1, 0.025, 0, 0.71, 0.22, 6, 0, NoelLib.ORANGE, NoelLib.ORANGE, false);
        // écharpe
        NoelLib.cylinder(0, 0.6, 0.64, 0, 0.12, 12, NoelLib.RED, false);
        NoelLib.box(0.03, 0.47, 0.1, 0.09, 0.62, 0.13, NoelLib.RED);
        // chapeau
        NoelLib.cylinder(0, 0.8, 0.815, 0, 0.13, 12, NoelLib.BLACK, true);
        NoelLib.cylinder(0, 0.815, 0.95, 0, 0.08, 12, NoelLib.BLACK, true);
        NoelLib.cylinder(0, 0.815, 0.84, 0, 0.082, 12, NoelLib.RED, false);
        // bras
        NoelLib.line(0.13, 0.5, 0, 0.32, 0.62, 0, NoelLib.BROWN);
        NoelLib.line(0.28, 0.6, 0, 0.32, 0.68, 0, NoelLib.BROWN);
        NoelLib.line(-0.13, 0.5, 0, -0.32, 0.62, 0, NoelLib.BROWN);
        NoelLib.line(-0.28, 0.6, 0, -0.32, 0.68, 0, NoelLib.BROWN);
    }

    private void drawReindeer(double time) {
        double kick = Math.sin(time * 0.15) * 0.03;
        NoelLib.box(-0.12, 0.3, -0.25, 0.12, 0.5, 0.2, NoelLib.BROWN);
        NoelLib.box(-0.1, 0.0 + kick, 0.12, -0.05, 0.3, 0.17, NoelLib.BROWN);
        NoelLib.box(0.05, 0.0 - kick, 0.12, 0.1, 0.3, 0.17, NoelLib.BROWN);
        NoelLib.box(-0.1, 0.0 - kick, -0.22, -0.05, 0.3, -0.17, NoelLib.BROWN);
        NoelLib.box(0.05, 0.0 + kick, -0.22, 0.1, 0.3, -0.17, NoelLib.BROWN);
        NoelLib.box(-0.06, 0.45, 0.12, 0.06, 0.65, 0.22, NoelLib.BROWN);
        NoelLib.box(-0.08, 0.6, 0.18, 0.08, 0.72, 0.36, NoelLib.shade(NoelLib.BROWN, 1.1f));
        NoelLib.box(-0.07, 0.66, 0.3, -0.045, 0.685, 0.325, NoelLib.BLACK);
        NoelLib.box(0.045, 0.66, 0.3, 0.07, 0.685, 0.325, NoelLib.BLACK);
        NoelLib.box(-0.03, 0.42, -0.29, 0.03, 0.48, -0.25, NoelLib.WHITE);
        float glow = 0.8f + 0.2f * (float) Math.sin(time * 0.3);
        NoelLib.sphere(0, 0.66, 0.37, 0.035 + 0.008 * glow, NoelLib.shade(NoelLib.RED, glow + 0.2f), 10, 8);
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            NoelLib.line(sgn * 0.05, 0.72, 0.24, sgn * 0.12, 0.9, 0.2, NoelLib.TAN);
            NoelLib.line(sgn * 0.12, 0.9, 0.2, sgn * 0.2, 0.98, 0.16, NoelLib.TAN);
            NoelLib.line(sgn * 0.1, 0.84, 0.21, sgn * 0.08, 0.96, 0.26, NoelLib.TAN);
        }
    }
}
