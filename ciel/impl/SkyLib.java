import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/**
 * Bibliothèque partagée du pack Ciel. Le module lui-même ne fait rien (caché, aucun listener).
 *
 * Tout est dessiné dans EventRenderSky.Post, donc après le ciel vanilla et AVANT le relief :
 * le terrain recouvre toujours nos dessins. begin()/end() sauvegardent et restaurent l'état GL,
 * laissent le test de profondeur activé et utilisent une transparence normale (jamais additive).
 *
 * Remarque : la vanilla ne dessine le ciel qu'à partir de 4 chunks de distance de rendu.
 */
@ModuleInfo(name = "SkyLib", description = "Outils partagés du pack Ciel (ne fait rien seul)",
        category = ModuleCategory.RENDER, tier = ModuleTier.QOL, hidden = true)
public class SkyLib extends Module {

    /** Rayon de la sphère céleste sur laquelle on dessine (en blocs, centrée sur la caméra). */
    public static final double R = 90.0;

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

    public static double[] normalize(double[] v) {
        double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (l < 1e-9) return new double[]{0, 1, 0};
        return new double[]{v[0] / l, v[1] / l, v[2] / l};
    }

    public static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    public static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    public static double[] scale(double[] v, double k) {
        return new double[]{v[0] * k, v[1] * k, v[2] * k};
    }

    /** a + b * k */
    public static double[] add(double[] a, double[] b, double k) {
        return new double[]{a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k};
    }

    /** Point c + a*x + b*y (sans l'émettre). */
    public static double[] offset(double[] c, double[] a, double[] b, double x, double y) {
        return new double[]{c[0] + a[0] * x + b[0] * y, c[1] + a[1] * x + b[1] * y, c[2] + a[2] * x + b[2] * y};
    }

    /** Direction aléatoire uniforme sur la sphère. */
    public static double[] randomDir(Random r) {
        double y = r.nextDouble() * 2 - 1, phi = r.nextDouble() * Math.PI * 2;
        double rxy = Math.sqrt(Math.max(0, 1 - y * y));
        return new double[]{Math.cos(phi) * rxy, y, Math.sin(phi) * rxy};
    }

    // ---------- Couleurs (ARGB) ----------
    public static int opaque(int rgb) {
        return 0xFF000000 | (rgb & 0x00FFFFFF);
    }

    /** Multiplie l'alpha de la couleur par a (0..1). */
    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (argb & 0x00FFFFFF) | (na << 24);
    }

    /** Assombrit (f < 1) ou éclaircit (f > 1) sans toucher à l'alpha. */
    public static int shade(int argb, float f) {
        int r = Math.min(255, Math.max(0, Math.round(((argb >> 16) & 0xFF) * f)));
        int g = Math.min(255, Math.max(0, Math.round(((argb >> 8) & 0xFF) * f)));
        int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * f)));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int mix(int a, int b, float t) {
        t = clamp01(t);
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int oa = Math.round(aa + (ba - aa) * t), or = Math.round(ar + (br - ar) * t);
        int og = Math.round(ag + (bg - ag) * t), ob = Math.round(ab + (bb - ab) * t);
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    public static void color(int argb) {
        GL11.glColor4f(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f,
                ((argb >>> 24) & 0xFF) / 255f);
    }

    // ---------- État GL ----------
    /**
     * Sauvegarde l'état GL et prépare un dessin coloré sans texture dans le ciel.
     * Test de profondeur activé, pas d'écriture de profondeur (le relief passe devant).
     * Le brouillard est seulement désactivé le temps de notre dessin (comme la vanilla pour les étoiles) :
     * sa distance et sa densité ne sont jamais modifiées, et end() rétablit tout.
     */
    public static void begin() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT);
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glDepthMask(false);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    public static void end() {
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    // ---------- Repères du ciel ----------
    /** Direction unitaire. az : 0 = nord (-Z), 90 = est (+X). el : hauteur au-dessus de l'horizon, en degrés. */
    public static double[] skyDir(double azDeg, double elDeg) {
        double az = Math.toRadians(azDeg), el = Math.toRadians(elDeg);
        return new double[]{Math.sin(az) * Math.cos(el), Math.sin(el), -Math.cos(az) * Math.cos(el)};
    }

    /** Point de la sphère céleste (direction * R). */
    public static double[] at(double azDeg, double elDeg) {
        double[] d = skyDir(azDeg, elDeg);
        return new double[]{d[0] * R, d[1] * R, d[2] * R};
    }

    /** Axes « droite » et « haut » de l'écran pour un objet vu dans la direction d : {droite, haut}. */
    public static double[][] basis(double[] d) {
        double[] right = Math.abs(d[1]) > 0.999 ? new double[]{1, 0, 0} : normalize(cross(d, new double[]{0, 1, 0}));
        double[] up = normalize(cross(right, d));
        return new double[][]{right, up};
    }

    /** Rayon (en blocs, à la distance R) d'un objet de diamètre apparent sizeDeg. */
    public static double radiusFor(double sizeDeg) {
        return R * Math.tan(Math.toRadians(sizeDeg / 2.0));
    }

    /** Émet le sommet c + a*x + b*y. */
    public static void emit(double[] c, double[] a, double[] b, double x, double y) {
        GL11.glVertex3d(c[0] + a[0] * x + b[0] * y, c[1] + a[1] * x + b[1] * y, c[2] + a[2] * x + b[2] * y);
    }

    /** Émet les 4 sommets d'un rectangle centré en c (à utiliser entre glBegin(GL_QUADS) et glEnd()). */
    public static void quad(double[] c, double[] a, double[] b, double hw, double hh) {
        emit(c, a, b, -hw, -hh);
        emit(c, a, b, hw, -hh);
        emit(c, a, b, hw, hh);
        emit(c, a, b, -hw, hh);
    }

    /** Disque doux : couleur col avec l'alpha a au centre, totalement transparent au bord. Fait son propre glBegin. */
    public static void softDisc(double[] c, double[] a, double[] b, double rad, int col, float alphaCentre) {
        if (alphaCentre <= 0.003f) return;
        final int seg = 24;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        color(alpha(col, alphaCentre));
        emit(c, a, b, 0, 0);
        color(alpha(col, 0f));
        for (int j = 0; j <= seg; j++) {
            double ang = 2 * Math.PI * j / seg;
            emit(c, a, b, Math.cos(ang) * rad, Math.sin(ang) * rad);
        }
        GL11.glEnd();
    }

    // ---------- Sphère céleste qui tourne avec le soleil ----------
    /** Angle du ciel (0..1) comme la vanilla. */
    public static float celestialAngle(float pt) {
        return game().theWorld == null ? 0f : game().theWorld.getCelestialAngle(pt);
    }

    /**
     * Tourne une direction du repère « étoiles » exactement comme la vanilla tourne le soleil et les étoiles
     * (rotation de -90° sur Y puis de angle*360° sur X). Le point (0, 1, 0) donne la position du soleil.
     */
    public static double[] celestial(double[] v, float angle) {
        double th = angle * Math.PI * 2.0, s = Math.sin(th), c = Math.cos(th);
        double y = v[1] * c - v[2] * s;
        double z = v[1] * s + v[2] * c;
        return new double[]{-z, y, v[0]};
    }

    /** Direction unitaire du soleil. */
    public static double[] sunDir(float pt) {
        return celestial(new double[]{0, 1, 0}, celestialAngle(pt));
    }

    /** 0 sous l'horizon, 1 un peu au-dessus : évite que les objets « tournants » coupent net à l'horizon. */
    public static float horizonFade(double y) {
        return clamp01((float) ((y + 0.04) / 0.18));
    }

    // ---------- Monde (lecture seule) ----------
    /** 0 en plein jour, 1 en pleine nuit. */
    public static float nightFactor(float pt) {
        if (game().theWorld == null) return 0f;
        float angle = game().theWorld.getCelestialAngle(pt);
        double sun = Math.cos(angle * Math.PI * 2.0);
        return clamp01((float) (-sun * 3.0));
    }

    /** 1 par temps clair, 0 sous une forte pluie. */
    public static float clearSky(float pt) {
        if (game().theWorld == null) return 0f;
        return clamp01(1f - game().theWorld.getRainStrength(pt));
    }

    public static boolean isOverworld() {
        return game().theWorld != null && game().theWorld.provider.getDimensionId() == 0;
    }
}
