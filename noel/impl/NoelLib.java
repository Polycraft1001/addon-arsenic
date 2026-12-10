import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import arsenic.utils.java.ColorUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Bibliothèque partagée du pack Noël : couleurs, particules simples et aides de dessin 3D.
 * Le module lui-même ne fait rien (caché, aucun listener) ; les autres addons du pack appellent ses méthodes statiques.
 *
 * Règles de dessin : tout passe par begin()/end(), qui sauvegardent puis restaurent l'état GL
 * (glPushAttrib/glPopAttrib) et laissent TOUJOURS le test de profondeur activé.
 */
@ModuleInfo(name = "NoelLib", description = "Outils partagés du pack Noël (ne fait rien seul)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL, hidden = true)
public class NoelLib extends Module {

    // ---------- Couleurs de Noël (ARGB) ----------
    public static final int RED = 0xFFD62828;
    public static final int DARK_RED = 0xFF8E1414;
    public static final int GREEN = 0xFF2A9D4B;
    public static final int DARK_GREEN = 0xFF0F5A26;
    public static final int WHITE = 0xFFF4F8FF;
    public static final int SNOW = 0xFFE3EEFF;
    public static final int GOLD = 0xFFFFC93C;
    public static final int SILVER = 0xFFC9D3DD;
    public static final int BROWN = 0xFF6B4423;
    public static final int TAN = 0xFFC8A070;
    public static final int ORANGE = 0xFFFF8C1A;
    public static final int BLACK = 0xFF15151A;
    public static final int SKIN = 0xFFF2C9A0;
    public static final int AURORA_GREEN = 0xFF3DFF9A;
    public static final int AURORA_VIOLET = 0xFFA24DFF;
    public static final int[] BAUBLES = {RED, GOLD, 0xFF2F6FE0, SILVER, 0xFFB03CC8, WHITE};
    public static final int[] FESTIVE = {RED, GREEN, WHITE, GOLD};

    public static final Random RNG = new Random();

    public static Minecraft game() {
        return Minecraft.getMinecraft();
    }

    // ---------- Maths ----------
    public static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Interpole un angle en degrés par le chemin le plus court. */
    public static float lerpAngle(float prev, float cur, float t) {
        float d = cur - prev;
        while (d < -180f) d += 360f;
        while (d >= 180f) d -= 360f;
        return prev + d * t;
    }

    public static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    public static double[] normalize(double[] v) {
        double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (l < 1e-9) return new double[]{0, 1, 0};
        return new double[]{v[0] / l, v[1] / l, v[2] / l};
    }

    public static double rand(double min, double max) {
        return min + RNG.nextDouble() * (max - min);
    }

    // ---------- Couleurs ----------
    /** Multiplie l'alpha de la couleur par a (0..1). */
    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (argb & 0x00FFFFFF) | (na << 24);
    }

    /** Assombrit (f < 1) ou éclaircit (f > 1) la couleur sans toucher à l'alpha. */
    public static int shade(int argb, float f) {
        int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * f));
        int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * f));
        int b = Math.min(255, Math.round((argb & 0xFF) * f));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int mix(int a, int b, float t) {
        return ColorUtils.mixArgb(a, b, clamp01(t));
    }

    public static void color(int argb) {
        GL11.glColor4f(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, ((argb >>> 24) & 0xFF) / 255f);
    }

    public static void v(double x, double y, double z) {
        GL11.glVertex3d(x, y, z);
    }

    // ---------- État GL ----------
    /**
     * Sauvegarde l'état GL et prépare un dessin coloré sans texture.
     * Le test de profondeur reste activé : rien ne se voit à travers les murs.
     * @param writeDepth true pour les objets opaques, false pour les particules transparentes.
     */
    public static void begin(boolean writeDepth) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_LINE_BIT | GL11.GL_POLYGON_BIT);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA); // transparence normale, jamais additive
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(writeDepth);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    /**
     * Pour EventRenderSky.Post : comme begin(false), et le brouillard est désactivé le temps de notre dessin
     * (la vanilla fait pareil pour les étoiles). La distance et la densité du brouillard ne sont jamais modifiées,
     * et end() rétablit l'état d'origine.
     */
    public static void beginSky() {
        begin(false);
        GL11.glDisable(GL11.GL_FOG);
    }

    /** Restaure la matrice et tout l'état GL sauvegardé par begin(). */
    public static void end() {
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    // ---------- Caméra / entités ----------
    public static double camX() {
        return game().getRenderManager().viewerPosX;
    }

    public static double camY() {
        return game().getRenderManager().viewerPosY;
    }

    public static double camZ() {
        return game().getRenderManager().viewerPosZ;
    }

    public static double ix(Entity e, float pt) {
        return e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
    }

    public static double iy(Entity e, float pt) {
        return e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
    }

    public static double iz(Entity e, float pt) {
        return e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
    }

    /** true si on peut dessiner un accessoire sur NOTRE joueur (jamais sur un autre). */
    public static boolean canDrawOnSelf(boolean firstPersonToo) {
        Minecraft mc = game();
        if (mc.thePlayer == null || mc.theWorld == null) return false;
        if (mc.getRenderViewEntity() != mc.thePlayer) return false;
        if (mc.thePlayer.isInvisible()) return false;
        return firstPersonToo || mc.gameSettings.thirdPersonView != 0;
    }

    /**
     * Repère du corps de notre joueur : origine aux pieds, +Y vers le haut, +Z vers l'avant, +X vers sa gauche.
     * Suit la rotation du corps et l'inclinaison quand il s'accroupit.
     */
    public static void applyBodyFrame(EntityLivingBase p, float pt) {
        GL11.glTranslated(ix(p, pt) - camX(), iy(p, pt) - camY(), iz(p, pt) - camZ());
        GL11.glRotatef(-lerpAngle(p.prevRenderYawOffset, p.renderYawOffset, pt), 0f, 1f, 0f);
        if (p.isSneaking()) {
            double neck = 1.22;
            GL11.glTranslated(0, neck, 0);
            GL11.glRotatef(28.6f, 1f, 0f, 0f);
            GL11.glTranslated(0, -neck, 0);
        }
    }

    /** Hauteur du cou (pivot de la tête) au-dessus des pieds. */
    public static double neckHeight(EntityLivingBase p) {
        return p.isSneaking() ? 1.16 : 1.406;
    }

    /** Repère de la tête de notre joueur : origine au cou, +Z vers où il regarde. Le haut de la tête est à y = 0.47. */
    public static void applyHeadFrame(EntityLivingBase p, float pt) {
        GL11.glTranslated(ix(p, pt) - camX(), iy(p, pt) - camY() + neckHeight(p), iz(p, pt) - camZ());
        GL11.glRotatef(-lerpAngle(p.prevRotationYawHead, p.rotationYawHead, pt), 0f, 1f, 0f);
        GL11.glRotatef(p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt, 1f, 0f, 0f);
    }

    // ---------- Ciel ----------
    /** Direction unitaire dans le ciel. az : 0 = nord (-Z), 90 = est (+X). el : hauteur en degrés. */
    public static double[] skyDir(double azDeg, double elDeg) {
        double az = Math.toRadians(azDeg), el = Math.toRadians(elDeg);
        return new double[]{Math.sin(az) * Math.cos(el), Math.sin(el), -Math.cos(az) * Math.cos(el)};
    }

    /** 0 en plein jour, 1 en pleine nuit. Lecture seule de l'heure du monde. */
    public static float nightFactor(float pt) {
        if (game().theWorld == null) return 0f;
        float angle = game().theWorld.getCelestialAngle(pt);
        double sun = Math.cos(angle * Math.PI * 2.0);
        return clamp01((float) (-sun * 3.0));
    }

    public static boolean isOverworld() {
        return game().theWorld != null && game().theWorld.provider.getDimensionId() == 0;
    }

    // ---------- Formes ----------
    public static void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
        color(argb);
        GL11.glBegin(GL11.GL_LINES);
        v(x1, y1, z1);
        v(x2, y2, z2);
        GL11.glEnd();
    }

    /** Pavé avec un ombrage simple par face. */
    public static void box(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
        GL11.glBegin(GL11.GL_QUADS);
        color(shade(argb, 1.0f));
        v(x1, y2, z1); v(x2, y2, z1); v(x2, y2, z2); v(x1, y2, z2);
        color(shade(argb, 0.55f));
        v(x1, y1, z1); v(x1, y1, z2); v(x2, y1, z2); v(x2, y1, z1);
        color(shade(argb, 0.82f));
        v(x1, y1, z1); v(x2, y1, z1); v(x2, y2, z1); v(x1, y2, z1);
        v(x1, y1, z2); v(x1, y2, z2); v(x2, y2, z2); v(x2, y1, z2);
        color(shade(argb, 0.68f));
        v(x1, y1, z1); v(x1, y2, z1); v(x1, y2, z2); v(x1, y1, z2);
        v(x2, y1, z1); v(x2, y1, z2); v(x2, y2, z2); v(x2, y2, z1);
        GL11.glEnd();
    }

    public static void sphere(double cx, double cy, double cz, double r, int argb, int slices, int stacks) {
        for (int i = 0; i < stacks; i++) {
            double t0 = Math.PI * i / stacks - Math.PI / 2, t1 = Math.PI * (i + 1) / stacks - Math.PI / 2;
            double y0 = Math.sin(t0), y1 = Math.sin(t1), r0 = Math.cos(t0), r1 = Math.cos(t1);
            int c0 = shade(argb, 0.6f + 0.4f * (float) ((y0 + 1) / 2)), c1 = shade(argb, 0.6f + 0.4f * (float) ((y1 + 1) / 2));
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int j = 0; j <= slices; j++) {
                double a = 2 * Math.PI * j / slices, ca = Math.cos(a), sa = Math.sin(a);
                color(c1);
                v(cx + ca * r1 * r, cy + y1 * r, cz + sa * r1 * r);
                color(c0);
                v(cx + ca * r0 * r, cy + y0 * r, cz + sa * r0 * r);
            }
            GL11.glEnd();
        }
    }

    /** Cône (ou pyramide avec sides = 4), base horizontale à baseY, pointe libre (peut être penchée). */
    public static void cone(double cx, double baseY, double cz, double r, double tx, double ty, double tz,
                            int sides, double startAngle, int baseColor, int tipColor, boolean cap) {
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < sides; i++) {
            double a0 = startAngle + 2 * Math.PI * i / sides, a1 = startAngle + 2 * Math.PI * (i + 1) / sides;
            float light = 0.72f + 0.28f * (float) Math.cos((a0 + a1) / 2 - 0.8);
            color(shade(tipColor, light));
            v(tx, ty, tz);
            color(shade(baseColor, light));
            v(cx + Math.cos(a0) * r, baseY, cz + Math.sin(a0) * r);
            v(cx + Math.cos(a1) * r, baseY, cz + Math.sin(a1) * r);
        }
        GL11.glEnd();
        if (cap) {
            color(shade(baseColor, 0.5f));
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            v(cx, baseY, cz);
            for (int i = 0; i <= sides; i++) {
                double a = startAngle + 2 * Math.PI * i / sides;
                v(cx + Math.cos(a) * r, baseY, cz + Math.sin(a) * r);
            }
            GL11.glEnd();
        }
    }

    public static void cylinder(double cx, double y1, double y2, double cz, double r, int sides, int argb, boolean caps) {
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= sides; i++) {
            double a = 2 * Math.PI * i / sides;
            color(shade(argb, 0.7f + 0.3f * (float) Math.cos(a - 0.8)));
            v(cx + Math.cos(a) * r, y2, cz + Math.sin(a) * r);
            v(cx + Math.cos(a) * r, y1, cz + Math.sin(a) * r);
        }
        GL11.glEnd();
        if (caps) {
            for (int k = 0; k < 2; k++) {
                double y = k == 0 ? y2 : y1;
                color(shade(argb, k == 0 ? 1f : 0.55f));
                GL11.glBegin(GL11.GL_TRIANGLE_FAN);
                v(cx, y, cz);
                for (int i = 0; i <= sides; i++) {
                    double a = 2 * Math.PI * i / sides;
                    v(cx + Math.cos(a) * r, y, cz + Math.sin(a) * r);
                }
                GL11.glEnd();
            }
        }
    }

    /** Tube le long d'une suite de points {x,y,z} ; chaque segment prend la couleur suivante (rayures). */
    public static void tube(double[][] pts, double r, int sides, int[] stripes) {
        for (int i = 0; i < pts.length - 1; i++) {
            double[] a = pts[i], b = pts[i + 1];
            double[] d = normalize(new double[]{b[0] - a[0], b[1] - a[1], b[2] - a[2]});
            double[] ref = Math.abs(d[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            double[] n1 = normalize(cross(d, ref));
            double[] n2 = cross(d, n1);
            int c = stripes[i % stripes.length];
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int k = 0; k <= sides; k++) {
                double ang = 2 * Math.PI * k / sides, co = Math.cos(ang) * r, si = Math.sin(ang) * r;
                double ox = n1[0] * co + n2[0] * si, oy = n1[1] * co + n2[1] * si, oz = n1[2] * co + n2[2] * si;
                color(shade(c, 0.65f + 0.35f * (float) Math.max(0, oy / r * 0.5 + 0.5)));
                v(a[0] + ox, a[1] + oy, a[2] + oz);
                v(b[0] + ox, b[1] + oy, b[2] + oz);
            }
            GL11.glEnd();
        }
    }

    /** Étoile plate dans le plan XY local, centrée sur l'origine. */
    public static void flatStar(double rOut, double rIn, int points, int centerColor, int edgeColor) {
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        color(centerColor);
        v(0, 0, 0);
        color(edgeColor);
        for (int i = 0; i <= points * 2; i++) {
            double a = Math.PI / 2 + Math.PI * i / points;
            double rr = (i % 2 == 0) ? rOut : rIn;
            v(Math.cos(a) * rr, Math.sin(a) * rr, 0);
        }
        GL11.glEnd();
    }

    // ---------- Sprites tournés vers la caméra ----------
    /** Axes droite/haut de l'écran en coordonnées monde : {Rx,Ry,Rz, Ux,Uy,Uz}. */
    public static double[] cameraAxes() {
        RenderManager rm = game().getRenderManager();
        double yaw = Math.toRadians(rm.playerViewY);
        double pitch = Math.toRadians((game().gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX);
        return new double[]{Math.cos(yaw), 0, Math.sin(yaw),
                -Math.sin(pitch) * Math.sin(yaw), Math.cos(pitch), Math.sin(pitch) * Math.cos(yaw)};
    }

    /** Émet un losange (ou une étoile à 4 branches) ; à appeler entre glBegin(GL_QUADS) et glEnd(). */
    public static void spriteQuads(double x, double y, double z, double size, double angle, double[] ax, boolean star) {
        double c = Math.cos(angle), s = Math.sin(angle);
        double e1x = ax[0] * c + ax[3] * s, e1y = ax[1] * c + ax[4] * s, e1z = ax[2] * c + ax[5] * s;
        double e2x = -ax[0] * s + ax[3] * c, e2y = -ax[1] * s + ax[4] * c, e2z = -ax[2] * s + ax[5] * c;
        if (star) {
            double t = size * 0.28;
            v(x + e2x * size, y + e2y * size, z + e2z * size);
            v(x + e1x * t, y + e1y * t, z + e1z * t);
            v(x - e2x * size, y - e2y * size, z - e2z * size);
            v(x - e1x * t, y - e1y * t, z - e1z * t);
            v(x + e1x * size, y + e1y * size, z + e1z * size);
            v(x - e2x * t, y - e2y * t, z - e2z * t);
            v(x - e1x * size, y - e1y * size, z - e1z * size);
            v(x + e2x * t, y + e2y * t, z + e2z * t);
        } else {
            v(x + e2x * size, y + e2y * size, z + e2z * size);
            v(x + e1x * size, y + e1y * size, z + e1z * size);
            v(x - e2x * size, y - e2y * size, z - e2z * size);
            v(x - e1x * size, y - e1y * size, z - e1z * size);
        }
    }

    // ---------- Particules ----------
    public static class Particle {
        public double x, y, z, px, py, pz, vx, vy, vz;
        public double gravity, drag = 1.0, sway, swayPhase;
        public float size, spin;
        public int color, age, life, fadeIn = 3, fadeOut = 8;

        public Particle(double x, double y, double z, double vx, double vy, double vz, float size, int color, int life) {
            this.x = this.px = x;
            this.y = this.py = y;
            this.z = this.pz = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.size = size;
            this.color = color;
            this.life = life;
            this.swayPhase = RNG.nextDouble() * Math.PI * 2;
        }

        public void tick() {
            px = x;
            py = y;
            pz = z;
            age++;
            x += vx;
            y += vy;
            z += vz;
            if (sway != 0) {
                x += Math.sin(swayPhase + age * 0.15) * sway;
                z += Math.cos(swayPhase + age * 0.13) * sway;
            }
            vy -= gravity;
            vx *= drag;
            vy *= drag;
            vz *= drag;
        }

        public boolean dead() {
            return age >= life;
        }

        public float fade(float pt) {
            float a = age + pt;
            return Math.min(clamp01(a / Math.max(1, fadeIn)), clamp01((life - a) / Math.max(1, fadeOut)));
        }
    }

    /** Fait avancer les particules d'un tick et retire les mortes. À appeler depuis EventTick. */
    public static void tickParticles(List<Particle> list) {
        Iterator<Particle> it = list.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.tick();
            if (p.dead()) it.remove();
        }
    }

    /** Dessine les particules (positions monde) en sprites. À appeler entre begin() et end(). */
    public static void drawParticles(List<Particle> list, float pt, boolean star) {
        if (list.isEmpty()) return;
        double[] ax = cameraAxes();
        double cx = camX(), cy = camY(), cz = camZ();
        GL11.glBegin(GL11.GL_QUADS);
        for (Particle p : list) {
            float a = p.fade(pt);
            if (a <= 0.01f) continue;
            color(alpha(p.color, a));
            spriteQuads(lerp(p.px, p.x, pt) - cx, lerp(p.py, p.y, pt) - cy, lerp(p.pz, p.z, pt) - cz,
                    p.size, p.spin * (p.age + pt), ax, star);
        }
        GL11.glEnd();
    }
}
