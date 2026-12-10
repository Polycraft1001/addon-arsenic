import arsenic.asm.RequiresPlayer;
import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventAttack;
import arsenic.event.impl.EventRenderWorldLast;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.impl.EnumProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Petite gerbe de flocons ou de confettis devant NOTRE caméra quand on frappe.
 * EventAttack sert uniquement à savoir QUAND on frappe : on ne lit pas la cible, on ne dessine rien dessus,
 * on n'annule rien et on ne change rien au combat.
 */
@ModuleInfo(name = "SnowBurst", description = "Une gerbe de flocons ou de confettis quand vous frappez (aucun effet sur le combat)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class SnowBurst extends Module {

    public enum Style { Flocons, Confettis }

    private int pending;
    private final List<NoelLib.Particle> particles = new ArrayList<>();

    public final EnumProperty<Style> style = new EnumProperty<>("Style", Style.Flocons);
    public final DoubleProperty amount = new DoubleProperty("Quantité", new DoubleValue(4, 40, 14, 1));
    public final DoubleProperty distance = new DoubleProperty("Distance", new DoubleValue(0.8, 3, 1.6, 0.1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.3, 2, 1, 0.1));

    @Override
    protected void onDisable() {
        particles.clear();
        pending = 0;
    }

    @EventLink
    public final Listener<EventAttack> onAttack = event -> pending++;

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        NoelLib.tickParticles(particles);
        if (mc.thePlayer == null) {
            pending = 0;
            return;
        }
        int bursts = Math.min(pending, 3);
        pending = 0;
        boolean flakes = style.getValue() == Style.Flocons;
        for (int b = 0; b < bursts && particles.size() < 400; b++) {
            Vec3 eyes = mc.thePlayer.getPositionEyes(1f);
            Vec3 look = mc.thePlayer.getLook(1f);
            double d = distance.getValue().getInput();
            double ox = eyes.xCoord + look.xCoord * d, oy = eyes.yCoord + look.yCoord * d - 0.15, oz = eyes.zCoord + look.zCoord * d;
            int n = (int) amount.getValue().getInput();
            for (int i = 0; i < n; i++) {
                double[] dir = NoelLib.normalize(new double[]{NoelLib.rand(-1, 1), NoelLib.rand(-0.6, 1), NoelLib.rand(-1, 1)});
                double sp = NoelLib.rand(0.05, 0.13);
                int color = flakes ? (NoelLib.RNG.nextBoolean() ? NoelLib.WHITE : NoelLib.SNOW)
                        : NoelLib.FESTIVE[NoelLib.RNG.nextInt(NoelLib.FESTIVE.length)];
                float s = (float) ((0.025 + NoelLib.RNG.nextDouble() * 0.03) * size.getValue().getInput());
                NoelLib.Particle p = new NoelLib.Particle(ox, oy, oz, dir[0] * sp, dir[1] * sp, dir[2] * sp, s, color,
                        14 + NoelLib.RNG.nextInt(10));
                p.gravity = flakes ? 0.002 : 0.006;
                p.drag = 0.88;
                p.spin = (float) NoelLib.rand(-0.4, 0.4);
                p.fadeIn = 1;
                p.fadeOut = 8;
                particles.add(p);
            }
        }
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.theWorld == null || particles.isEmpty()) return;
        NoelLib.begin(false);
        try {
            NoelLib.drawParticles(particles, event.partialTicks, style.getValue() == Style.Flocons);
        } finally {
            NoelLib.end();
        }
    };
}
