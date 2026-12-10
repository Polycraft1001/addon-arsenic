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
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Traces de pas au sol, calculées uniquement à partir de NOS positions, qui s'estompent. */
@ModuleInfo(name = "Footprints", description = "Vos traces de pas au sol, qui s'estompent",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Footprints extends Module {

    public final DoubleProperty duration = new DoubleProperty("Durée (s)", new DoubleValue(3, 60, 15, 1));
    public final DoubleProperty opacity = new DoubleProperty("Opacité", new DoubleValue(0.1, 1, 0.6, 0.05));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.5, 2, 1, 0.1));
    public final BooleanProperty snowOnly = new BooleanProperty("Seulement sur la neige", false);

    private static final int PRINT_COLOR = 0xFF7F95AD;
    private final List<double[]> prints = new ArrayList<>(); // {x, y, z, yaw(rad), age, life}
    private double accum, lastX, lastZ;
    private boolean leftNext, hasLast;

    @Override
    protected void onDisable() {
        prints.clear();
        hasLast = false;
    }

    private boolean onSnow() {
        BlockPos feet = new BlockPos(mc.thePlayer.posX, mc.thePlayer.getEntityBoundingBox().minY + 0.01, mc.thePlayer.posZ);
        Block a = mc.theWorld.getBlockState(feet).getBlock();
        Block b = mc.theWorld.getBlockState(feet.down()).getBlock();
        return a == Blocks.snow_layer || a == Blocks.snow || b == Blocks.snow_layer || b == Blocks.snow;
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        Iterator<double[]> it = prints.iterator();
        while (it.hasNext()) {
            double[] p = it.next();
            if (++p[4] >= p[5]) it.remove();
        }
        if (mc.thePlayer == null || mc.theWorld == null) return;
        double x = mc.thePlayer.posX, z = mc.thePlayer.posZ;
        if (!hasLast) {
            lastX = x;
            lastZ = z;
            hasLast = true;
            return;
        }
        double dx = x - lastX, dz = z - lastZ;
        lastX = x;
        lastZ = z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 2) return; // téléportation
        if (!mc.thePlayer.onGround || mc.thePlayer.isInWater() || d < 0.001) return;
        if (snowOnly.getValue() && !onSnow()) return;
        accum += d;
        double stride = 0.55 * size.getValue().getInput();
        if (accum < stride) return;
        accum = 0;
        double yaw = Math.atan2(-dx, dz); // direction de marche, convention Minecraft
        double side = (leftNext ? 1 : -1) * 0.12 * size.getValue().getInput();
        leftNext = !leftNext;
        double px = x + Math.cos(yaw) * side, pz = z + Math.sin(yaw) * side;
        double py = mc.thePlayer.getEntityBoundingBox().minY + 0.01;
        prints.add(new double[]{px, py, pz, yaw, 0, duration.getValue().getInput() * 20});
        if (prints.size() > 300) prints.remove(0);
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.theWorld == null || prints.isEmpty()) return;
        float pt = event.partialTicks;
        double cx = NoelLib.camX(), cy = NoelLib.camY(), cz = NoelLib.camZ();
        double s = size.getValue().getInput();
        float op = (float) opacity.getValue().getInput();
        NoelLib.begin(false);
        try {
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(-1f, -10f);
            GL11.glBegin(GL11.GL_QUADS);
            for (double[] p : prints) {
                float left = (float) (p[5] - p[4] - pt);
                float a = NoelLib.clamp01(left / (float) (p[5] * 0.4)) * op;
                if (a <= 0.01f) continue;
                NoelLib.color(NoelLib.alpha(PRINT_COLOR, a));
                double fx = -Math.sin(p[3]), fz = Math.cos(p[3]); // avant
                double lx = Math.cos(p[3]), lz = Math.sin(p[3]);  // côté
                double x = p[0] - cx, y = p[1] - cy, z = p[2] - cz;
                rect(x + fx * 0.05 * s, y, z + fz * 0.05 * s, fx, fz, lx, lz, 0.11 * s, 0.055 * s); // semelle
                rect(x - fx * 0.13 * s, y, z - fz * 0.13 * s, fx, fz, lx, lz, 0.05 * s, 0.045 * s); // talon
            }
            GL11.glEnd();
        } finally {
            NoelLib.end();
        }
    };

    private static void rect(double x, double y, double z, double fx, double fz, double lx, double lz, double hl, double hw) {
        NoelLib.v(x + fx * hl + lx * hw, y, z + fz * hl + lz * hw);
        NoelLib.v(x + fx * hl - lx * hw, y, z + fz * hl - lz * hw);
        NoelLib.v(x - fx * hl - lx * hw, y, z - fz * hl - lz * hw);
        NoelLib.v(x - fx * hl + lx * hw, y, z - fz * hl + lz * hw);
    }
}
