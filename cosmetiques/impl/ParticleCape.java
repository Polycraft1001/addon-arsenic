import arsenic.asm.RequiresPlayer;
import arsenic.event.bus.Listener;
import arsenic.event.bus.annotations.EventLink;
import arsenic.event.impl.EventRenderWorldLast;
import arsenic.event.impl.EventTick;
import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.module.property.ShowWhen;
import arsenic.module.property.impl.ColourProperty;
import arsenic.module.property.impl.EnumProperty;
import arsenic.module.property.impl.doubleproperty.DoubleProperty;
import arsenic.module.property.impl.doubleproperty.DoubleValue;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Une cape faite de particules, accrochée aux épaules de NOTRE joueur (3e personne uniquement).
 * Les particules naissent sur la forme d'une cape qui se soulève et ondule selon la vitesse,
 * puis restent un peu sur place et s'estompent : en courant, elles laissent une traîne.
 * Logique dans EventTick, dessin dans EventRenderWorldLast, test de profondeur activé, état GL restauré.
 */
@ModuleInfo(name = "ParticleCape", description = "Une cape faite de particules qui suit vos mouvements (3e personne)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL)
public class ParticleCape extends Module {

    public enum Palette { Degrade, Galaxie, Feu, Glace, ArcEnCiel }

    public enum Style { Etincelles, Losanges }

    private static final class P {
        double x, y, z, px, py, pz, vx, vy, vz;
        float size, spin;
        int colour, age, life;
    }

    private static final int MAX_PARTICLES = 3000;
    private final Random random = new Random();
    private final List<P> particles = new ArrayList<>();
    private double lift, phase;
    private long ticks;

    public final EnumProperty<Palette> palette = new EnumProperty<>("Palette", Palette.Galaxie);
    @ShowWhen(property = "Palette", is = "Degrade")
    public final ColourProperty topColour = new ColourProperty("Couleur haut", 0xFF7B2FF7);
    @ShowWhen(property = "Palette", is = "Degrade")
    public final ColourProperty bottomColour = new ColourProperty("Couleur bas", 0xFF00D4FF);
    public final EnumProperty<Style> style = new EnumProperty<>("Style", Style.Etincelles);
    public final DoubleProperty density = new DoubleProperty("Densité", new DoubleValue(5, 80, 30, 1));
    public final DoubleProperty length = new DoubleProperty("Longueur", new DoubleValue(0.6, 1.4, 1.0, 0.05));
    public final DoubleProperty width = new DoubleProperty("Largeur", new DoubleValue(0.4, 0.9, 0.6, 0.05));
    public final DoubleProperty particleSize = new DoubleProperty("Taille", new DoubleValue(0.02, 0.1, 0.045, 0.005));
    public final DoubleProperty persistence = new DoubleProperty("Persistance", new DoubleValue(3, 30, 10, 1));
    public final DoubleProperty flutter = new DoubleProperty("Ondulation", new DoubleValue(0, 2, 1, 0.1));

    @Override
    protected void onDisable() {
        particles.clear();
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventTick> onTick = event -> {
        EntityPlayerSP p = mc.thePlayer;
        if (p == null) return;
        ticks++;

        // la cape se soulève avec la vitesse horizontale (et un peu en chute)
        double dx = p.posX - p.prevPosX, dz = p.posZ - p.prevPosZ;
        double target = Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / 0.28);
        if (p.motionY < -0.3) target = Math.max(target, 0.6);
        lift += (target - lift) * 0.2;
        phase += 0.25 + lift * 0.6;

        // vie des particules
        Iterator<P> it = particles.iterator();
        while (it.hasNext()) {
            P q = it.next();
            q.px = q.x; q.py = q.y; q.pz = q.z;
            q.x += q.vx; q.y += q.vy; q.z += q.vz;
            q.vx *= 0.9; q.vy *= 0.9; q.vz *= 0.9;
            q.vy -= 0.0015;
            if (++q.age >= q.life) it.remove();
        }

        if (mc.gameSettings.thirdPersonView == 0 || p.isInvisible()) return; // rien à montrer en 1re personne
        int n = (int) density.getValue().getInput();
        for (int i = 0; i < n && particles.size() < MAX_PARTICLES; i++) spawn(p);
    };

    private void spawn(EntityPlayerSP p) {
        double u = random.nextDouble() * 2 - 1;     // -1 = côté droit, 1 = côté gauche
        double v = random.nextDouble();             // 0 = épaules, 1 = bas de la cape
        double len = length.getValue().getInput(), halfW = width.getValue().getInput() / 2;
        boolean sneak = p.isSneaking();
        double shoulder = sneak ? 1.2 : 1.42;
        double ang = 0.12 + 1.05 * lift + (sneak ? 0.35 : 0);
        double fl = Math.sin(phase - v * 5 + u * 1.5) * 0.07 * flutter.getValue().getInput() * v * (0.4 + lift);

        double lx = u * halfW * (0.85 + 0.3 * v);
        double ly = shoulder - Math.cos(ang) * v * len + fl * Math.sin(ang);
        double lz = -0.17 - Math.sin(ang) * v * len - fl * Math.cos(ang);

        // position répartie dans le tick pour éviter les « paquets » de particules en courant
        double s = random.nextDouble();
        double bx = p.prevPosX + (p.posX - p.prevPosX) * s;
        double by = p.prevPosY + (p.posY - p.prevPosY) * s;
        double bz = p.prevPosZ + (p.posZ - p.prevPosZ) * s;
        double yaw = Math.toRadians(p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * s);
        double cy = Math.cos(yaw), sy = Math.sin(yaw);

        P q = new P();
        q.x = q.px = bx + lx * cy - lz * sy;
        q.y = q.py = by + ly;
        q.z = q.pz = bz + lx * sy + lz * cy;
        q.vx = (random.nextDouble() - 0.5) * 0.006;
        q.vy = (random.nextDouble() - 0.5) * 0.006;
        q.vz = (random.nextDouble() - 0.5) * 0.006;
        q.size = (float) (particleSize.getValue().getInput() * (0.7 + random.nextDouble() * 0.6));
        q.spin = (float) ((random.nextDouble() - 0.5) * 0.3);
        q.life = (int) (persistence.getValue().getInput() * (0.7 + random.nextDouble() * 0.6)) + 1;
        q.colour = colourFor(u, v);
        particles.add(q);
    }

    private int colourFor(double u, double v) {
        float t = (float) v;
        int c;
        switch (palette.getValue()) {
            case Degrade:
                c = mix(opaque(topColour.getValue()), opaque(bottomColour.getValue()), t);
                break;
            case Feu:
                c = mix(0xFFFFE066, 0xFFFF3B1F, t);
                break;
            case Glace:
                c = mix(0xFFFFFFFF, 0xFF5AB8FF, t);
                break;
            case ArcEnCiel: {
                float hue = (float) ((ticks * 0.01 + v * 0.6 + u * 0.1) % 1.0);
                if (hue < 0) hue += 1f;
                c = java.awt.Color.HSBtoRGB(hue, 0.75f, 1f);
                break;
            }
            case Galaxie:
            default:
                c = random.nextFloat() < 0.15f ? 0xFFFFFFFF : mix(0xFF2B1055, 0xFFB44CFF, t);
                break;
        }
        return shade(c, 0.85f + random.nextFloat() * 0.15f);
    }

    @RequiresPlayer
    @EventLink
    public final Listener<EventRenderWorldLast> onRender = event -> {
        if (mc.thePlayer == null || mc.theWorld == null || particles.isEmpty()) return;
        if (mc.getRenderViewEntity() != mc.thePlayer || mc.gameSettings.thirdPersonView == 0) return;
        float pt = event.partialTicks;
        RenderManager rm = mc.getRenderManager();
        double camX = rm.viewerPosX, camY = rm.viewerPosY, camZ = rm.viewerPosZ;
        double[] ax = cameraAxes(rm);
        boolean star = style.getValue() == Style.Etincelles;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA); // transparence normale
            GL11.glEnable(GL11.GL_DEPTH_TEST);                                 // jamais à travers les murs
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(false);

            GL11.glBegin(GL11.GL_QUADS);
            for (P q : particles) {
                float age = q.age + pt;
                float a = Math.min(Math.min(1f, age / 2f), Math.max(0f, (q.life - age) / (q.life * 0.6f)));
                if (a <= 0.01f) continue;
                double sz = q.size * (1.0 - 0.5 * Math.min(1f, age / q.life));
                color(alpha(q.colour, a));
                sprite(q.px + (q.x - q.px) * pt - camX, q.py + (q.y - q.py) * pt - camY, q.pz + (q.z - q.pz) * pt - camZ,
                        sz, q.spin * age, ax, star);
            }
            GL11.glEnd();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    };

    // ---------- aides de dessin ----------
    /** Axes droite/haut de l'écran en coordonnées monde : {Rx,Ry,Rz, Ux,Uy,Uz}. */
    private double[] cameraAxes(RenderManager rm) {
        double yaw = Math.toRadians(rm.playerViewY);
        double pitch = Math.toRadians((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX);
        return new double[]{Math.cos(yaw), 0, Math.sin(yaw),
                -Math.sin(pitch) * Math.sin(yaw), Math.cos(pitch), Math.sin(pitch) * Math.cos(yaw)};
    }

    /** Losange ou étoile à 4 branches tournée vers la caméra (entre glBegin(GL_QUADS) et glEnd()). */
    private void sprite(double x, double y, double z, double size, double angle, double[] ax, boolean star) {
        double c = Math.cos(angle), s = Math.sin(angle);
        double e1x = ax[0] * c + ax[3] * s, e1y = ax[1] * c + ax[4] * s, e1z = ax[2] * c + ax[5] * s;
        double e2x = -ax[0] * s + ax[3] * c, e2y = -ax[1] * s + ax[4] * c, e2z = -ax[2] * s + ax[5] * c;
        if (star) {
            double t = size * 0.28;
            GL11.glVertex3d(x + e2x * size, y + e2y * size, z + e2z * size);
            GL11.glVertex3d(x + e1x * t, y + e1y * t, z + e1z * t);
            GL11.glVertex3d(x - e2x * size, y - e2y * size, z - e2z * size);
            GL11.glVertex3d(x - e1x * t, y - e1y * t, z - e1z * t);
            GL11.glVertex3d(x + e1x * size, y + e1y * size, z + e1z * size);
            GL11.glVertex3d(x - e2x * t, y - e2y * t, z - e2z * t);
            GL11.glVertex3d(x - e1x * size, y - e1y * size, z - e1z * size);
            GL11.glVertex3d(x + e2x * t, y + e2y * t, z + e2z * t);
        } else {
            GL11.glVertex3d(x + e2x * size, y + e2y * size, z + e2z * size);
            GL11.glVertex3d(x + e1x * size, y + e1y * size, z + e1z * size);
            GL11.glVertex3d(x - e2x * size, y - e2y * size, z - e2z * size);
            GL11.glVertex3d(x - e1x * size, y - e1y * size, z - e1z * size);
        }
    }

    private static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    private static int alpha(int argb, float a) {
        int na = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * a)));
        return (argb & 0x00FFFFFF) | (na << 24);
    }

    private static int shade(int argb, float f) {
        int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * f));
        int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * f));
        int b = Math.min(255, Math.round((argb & 0xFF) * f));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, float t) {
        t = t < 0 ? 0 : (t > 1 ? 1 : t);
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    private static void color(int argb) {
        GL11.glColor4f(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f,
                ((argb >>> 24) & 0xFF) / 255f);
    }
}
