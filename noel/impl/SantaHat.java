import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.asm.RequiresPlayer;
import arsenic.event.impl.EventRenderWorldLast;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import org.lwjgl.opengl.GL11;

/** Bonnet de Père Noël sur NOTRE joueur uniquement, visible en 3e personne, avec un léger balancement. */
@ModuleInfo(name = "SantaHat", description = "Un bonnet de Père Noël sur votre tête (3e personne)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class SantaHat extends Module {

    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.6, 1.6, 1, 0.05));
    public final DoubleProperty swing = new DoubleProperty("Balancement", new DoubleValue(0, 2, 1, 0.1));

    private double back, backVel, side, sideVel, prevBack, prevSide, idle;
    private float lastYaw;

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        if (mc.thePlayer == null) return;
        prevBack = back;
        prevSide = side;
        double k = swing.getValue().getInput();
        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX, dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        double speed = Math.min(0.4, Math.sqrt(dx * dx + dz * dz));
        float yaw = mc.thePlayer.rotationYawHead;
        float dYaw = yaw - lastYaw;
        while (dYaw < -180f) dYaw += 360f;
        while (dYaw >= 180f) dYaw -= 360f;
        lastYaw = yaw;
        idle += 0.08;
        double targetBack = 0.1 + speed * 0.8 * k + Math.sin(idle) * 0.015 * k;
        double targetSide = Math.max(-0.15, Math.min(0.15, dYaw * 0.006 * k)) + Math.cos(idle * 0.7) * 0.01 * k;
        backVel = (backVel + (targetBack - back) * 0.25) * 0.75;
        sideVel = (sideVel + (targetSide - side) * 0.25) * 0.75;
        back += backVel;
        side += sideVel;
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (!NoelLib.canDrawOnSelf(false)) return;
        float pt = event.partialTicks;
        double b = NoelLib.lerp(prevBack, back, pt), sd = NoelLib.lerp(prevSide, side, pt);
        double s = size.getValue().getInput();
        NoelLib.begin(true);
        try {
            NoelLib.applyHeadFrame(mc.thePlayer, pt);
            GL11.glTranslated(0, 0.40, 0);
            GL11.glScaled(s, s, s);
            // bord en fourrure blanche (carré, comme la tête)
            NoelLib.box(-0.27, 0, -0.27, 0.27, 0.1, 0.27, NoelLib.WHITE);
            // pyramide rouge penchée vers l'arrière (-Z)
            double tx = sd, ty = 0.52, tz = -0.12 - b;
            NoelLib.cone(0, 0.09, 0, 0.25 * Math.sqrt(2), tx, ty, tz, 4, Math.PI / 4, NoelLib.RED, NoelLib.DARK_RED, true);
            // pompon
            NoelLib.sphere(tx, ty, tz, 0.075, NoelLib.WHITE, 10, 8);
        } finally {
            NoelLib.end();
        }
    };
}
