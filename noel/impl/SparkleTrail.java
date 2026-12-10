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
import arsenic.utils.java.ColorUtils;

import java.util.ArrayList;
import java.util.List;

/** Paillettes derrière NOTRE joueur quand il court. */
@ModuleInfo(name = "SparkleTrail", description = "Des paillettes derrière vous quand vous sprintez",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class SparkleTrail extends Module {

    public enum Palette { Or, Neige, Festif, ArcEnCiel }

    public final DoubleProperty amount = new DoubleProperty("Quantité", new DoubleValue(1, 8, 3, 1));
    public final DoubleProperty size = new DoubleProperty("Taille", new DoubleValue(0.3, 3, 1, 0.1));
    public final DoubleProperty life = new DoubleProperty("Durée (ticks)", new DoubleValue(5, 60, 25, 1));
    public final EnumProperty<Palette> palette = new EnumProperty<>("Couleurs", Palette.Or);
    public final BooleanProperty sprintOnly = new BooleanProperty("Seulement en sprint", true);

    private final List<NoelLib.Particle> sparkles = new ArrayList<>();
    private long counter;

    @Override
    protected void onDisable() {
        sparkles.clear();
    }

    private int pickColor() {
        switch (palette.getValue()) {
            case Neige:
                return NoelLib.RNG.nextBoolean() ? NoelLib.WHITE : NoelLib.SNOW;
            case Festif:
                return NoelLib.FESTIVE[NoelLib.RNG.nextInt(NoelLib.FESTIVE.length)];
            case ArcEnCiel:
                return 0xFF000000 | (ColorUtils.getRainbow(4f, (counter * 60L) % 10000L) & 0xFFFFFF);
            default:
                return NoelLib.mix(NoelLib.GOLD, NoelLib.WHITE, NoelLib.RNG.nextFloat() * 0.4f);
        }
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        NoelLib.tickParticles(sparkles);
        if (mc.thePlayer == null) return;
        counter++;
        double dx = mc.thePlayer.posX - mc.thePlayer.prevPosX, dz = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        boolean moving = dx * dx + dz * dz > 0.01;
        boolean running = sprintOnly.getValue() ? mc.thePlayer.isSprinting() && moving : moving;
        if (!running || sparkles.size() > 600) return;
        int n = (int) amount.getValue().getInput();
        for (int i = 0; i < n; i++) {
            double x = mc.thePlayer.posX - dx + NoelLib.rand(-0.3, 0.3);
            double y = mc.thePlayer.posY + NoelLib.rand(0.1, 1.3);
            double z = mc.thePlayer.posZ - dz + NoelLib.rand(-0.3, 0.3);
            float s = (float) ((0.03 + NoelLib.RNG.nextDouble() * 0.04) * size.getValue().getInput());
            NoelLib.Particle p = new NoelLib.Particle(x, y, z, NoelLib.rand(-0.02, 0.02), NoelLib.rand(0, 0.02),
                    NoelLib.rand(-0.02, 0.02), s, pickColor(), (int) (life.getValue().getInput() * (0.7 + NoelLib.RNG.nextDouble() * 0.6)));
            p.gravity = 0.0015;
            p.drag = 0.92;
            p.spin = (float) NoelLib.rand(-0.3, 0.3);
            p.fadeIn = 2;
            p.fadeOut = 10;
            sparkles.add(p);
        }
    };

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.theWorld == null || sparkles.isEmpty()) return;
        NoelLib.begin(false);
        try {
            NoelLib.drawParticles(sparkles, event.partialTicks, true);
        } finally {
            NoelLib.end();
        }
    };
}
