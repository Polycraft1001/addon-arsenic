import arsenic.module.Module;
import arsenic.module.ModuleCategory;
import arsenic.module.ModuleInfo;
import arsenic.module.ModuleTier;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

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
