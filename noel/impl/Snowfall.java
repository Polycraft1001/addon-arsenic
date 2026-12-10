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
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Flocons de neige autour de la caméra. Purement visuel. */
@ModuleInfo(name = "Snowfall", description = "Des flocons tombent autour de la caméra",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class Snowfall extends Module {

    public final DoubleProperty density = new DoubleProperty("Densité", new DoubleValue(50, 1500, 400, 10));
    public final DoubleProperty speed = new DoubleProperty("Vitesse", new DoubleValue(0.2, 3, 1, 0.1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.3, 3, 1, 0.1));
    public final DoubleProperty wind = new DoubleProperty("Vent", new DoubleValue(0, 1, 0.2, 0.05));
    public final DoubleProperty windDir = new DoubleProperty("Direction du vent", new DoubleValue(0, 360, 90, 5));
    public final DoubleProperty radius = new DoubleProperty("Rayon", new DoubleValue(8, 40, 18, 1));
    public final BooleanProperty outdoorOnly = new BooleanProperty("Seulement dehors", true);

    private final List<NoelLib.Particle> flakes = new ArrayList<>();

    @Override
    protected void onDisable() {
        flakes.clear();
    }

    private int groundY(double x, double z) {
        return mc.theWorld.getPrecipitationHeight(new BlockPos(x, 0, z)).getY();
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        Entity cam = mc.getRenderViewEntity();
        if (mc.theWorld == null || cam == null) {
            flakes.clear();
            return;
        }
        double r = radius.getValue().getInput();
        double sp = speed.getValue().getInput();
        double w = wind.getValue().getInput() * 0.08;
        double wr = Math.toRadians(windDir.getValue().getInput());
        double wx = -Math.sin(wr) * w, wz = Math.cos(wr) * w;
        boolean outdoor = outdoorOnly.getValue();

        // 1. mise à jour et nettoyage
        Iterator<NoelLib.Particle> it = flakes.iterator();
        while (it.hasNext()) {
            NoelLib.Particle p = it.next();
            p.tick();
            double dx = p.x - cam.posX, dz = p.z - cam.posZ;
            boolean gone = p.dead() || p.y < cam.posY - 12 || dx * dx + dz * dz > r * r * 2.25;
            if (!gone && outdoor && (p.age & 3) == 0 && p.y < groundY(p.x, p.z)) gone = true;
            if (gone) it.remove();
        }

        // 2. apparition (au-dessus de la caméra, ou partout au début pour remplir vite)
        int target = (int) density.getValue().getInput();
        int budget = Math.max(2, target / 20);
        boolean filling = flakes.size() < target / 2;
        while (flakes.size() < target && budget-- > 0) {
            double x = cam.posX + NoelLib.rand(-r, r);
            double z = cam.posZ + NoelLib.rand(-r, r);
            double y = filling ? cam.posY + NoelLib.rand(-8, 18) : cam.posY + NoelLib.rand(8, 18);
            if (outdoor && y < groundY(x, z)) continue;
            float s = (float) ((0.025 + NoelLib.RNG.nextDouble() * 0.03) * size.getValue().getInput());
            NoelLib.Particle p = new NoelLib.Particle(x, y, z, wx, -(0.04 + NoelLib.RNG.nextDouble() * 0.04) * sp, wz,
                    s, NoelLib.alpha(NoelLib.WHITE, 0.8f + NoelLib.RNG.nextFloat() * 0.15f), 400);
            p.sway = 0.004 + NoelLib.RNG.nextDouble() * 0.008;
            p.spin = (float) NoelLib.rand(-0.05, 0.05);
            p.fadeIn = 10;
            p.fadeOut = 10;
            flakes.add(p);
        }
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.theWorld == null || flakes.isEmpty()) return;
        NoelLib.begin(false);
        try {
            NoelLib.drawParticles(flakes, event.partialTicks, false);
        } finally {
            NoelLib.end();
        }
    };
}
