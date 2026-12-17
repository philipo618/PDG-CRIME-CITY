import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Iterator;
import java.util.Random;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;

/**
 * Generates high-craft PBR textures (albedo, normal, roughness) for PDG Crime City Phase 2:
 * - Realistic East African male face & skin textures matched to UV landmarks
 * - Diverse pedestrian skin/clothing/Kitenge textures
 * - Architectural facades, glass curtain walls, shopfronts, pavers, asphalt, sand & ocean waves
 * - Compact 512px JPEG conversion for Quaternius C2 CC0 prop textures
 */
public class TexGen {

    public static void main(String[] args) throws Exception {
        File outDir = new File(args.length > 0 ? args[0] : "app/src/main/assets/game/textures/phase2");
        outDir.mkdirs();

        // 1. Hero Character Face + Skin + Fabric PBR Textures
        generateCharacterFace(outDir, "player_face", 104, 62, 41, true);
        generateCharacterSkin(outDir, "player_skin", 104, 62, 41);
        generateShirtWeave(outDir);
        generateDenimFabric(outDir);
        generateSneakerTexture(outDir);

        // 2. Diverse Pedestrian Face & Outfit Textures
        generateCharacterFace(outDir, "ped_face_female_warm", 118, 72, 48, false);
        generateCharacterSkin(outDir, "ped_skin_female_warm", 118, 72, 48);
        generateCharacterFace(outDir, "ped_face_male_deep", 82, 48, 32, true);
        generateCharacterSkin(outDir, "ped_skin_male_deep", 82, 48, 32);
        generateCharacterFace(outDir, "ped_face_bronze", 156, 108, 76, false);
        generateCharacterSkin(outDir, "ped_skin_bronze", 156, 108, 76);
        generateKitengeFabric(outDir, "ped_kitenge_a.jpg", new Color(214, 134, 24), new Color(18, 122, 136), new Color(172, 34, 42));
        generateKitengeFabric(outDir, "ped_kitenge_b.jpg", new Color(34, 118, 66), new Color(228, 178, 34), new Color(24, 52, 112));

        // 3. Building & World Architectural Textures
        generateCurtainGlass(outDir);
        generateBrickWindowFacade(outDir);
        generateOfficeConcreteFacade(outDir);
        generateShopfrontFacade(outDir);
        generateCorrugatedMetal(outDir);
        generateSidewalkPaver(outDir);
        generateAsphaltSurface(outDir);
        generateSandAndOcean(outDir);

        // 4. Downsample any C2 PNGs passed under /tmp/c2_tex if present
        File c2Dir = new File("/tmp/c2_tex");
        if (c2Dir.isDirectory()) {
            File[] files = c2Dir.listFiles((d, name) -> name.endsWith(".png"));
            if (files != null) {
                for (File f : files) {
                    BufferedImage src = ImageIO.read(f);
                    if (src != null) {
                        int tw = Math.min(512, src.getWidth());
                        int th = Math.min(512, src.getHeight());
                        BufferedImage dst = new BufferedImage(tw, th, BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = dst.createGraphics();
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(src, 0, 0, tw, th, null);
                        g.dispose();
                        String outName = f.getName().replace(".png", ".jpg");
                        writeJpeg(dst, new File(c2Dir, outName), 0.88f);
                    }
                }
            }
        }
        System.out.println("TexGen complete in " + outDir.getAbsolutePath());
    }

    private static void generateCharacterFace(File dir, String prefix, int r0, int g0, int b0, boolean maleStubble) throws Exception {
        int W = 1024, H = 512;
        BufferedImage albedo = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        float[][] height = new float[H][W];
        BufferedImage rough = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D ga = albedo.createGraphics();
        ga.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Base warm skin fill + subtle micro-pore tonal texture
        Random rng = new Random(42 + r0);
        Color baseSkin = new Color(r0, g0, b0);
        ga.setColor(baseSkin);
        ga.fillRect(0, 0, W, H);

        // Subsurface forehead/cheek warmth and lower neck/jaw contour
        GradientPaint vertGrad = new GradientPaint(
            0, 40, new Color(clamp(r0 + 18), clamp(g0 + 14), clamp(b0 + 10)),
            0, H - 20, new Color(clamp(r0 - 24), clamp(g0 - 16), clamp(b0 - 12))
        );
        ga.setPaint(vertGrad);
        ga.fillRect(0, 0, W, H);

        // Cheekbone highlights (u=0.38..0.44 and u=0.56..0.62, v=0.50..0.60)
        drawSoftBlob(ga, W * 0.39f, H * 0.54f, 68f, 44f, new Color(clamp(r0 + 28), clamp(g0 + 20), clamp(b0 + 14), 115));
        drawSoftBlob(ga, W * 0.61f, H * 0.54f, 68f, 44f, new Color(clamp(r0 + 28), clamp(g0 + 20), clamp(b0 + 14), 115));
        // Forehead center sheen
        drawSoftBlob(ga, W * 0.50f, H * 0.20f, 90f, 52f, new Color(clamp(r0 + 24), clamp(g0 + 18), clamp(b0 + 12), 95));
        // Under-cheek & jaw contour shadows
        drawSoftBlob(ga, W * 0.34f, H * 0.68f, 75f, 50f, new Color(clamp(r0 - 28), clamp(g0 - 20), clamp(b0 - 14), 95));
        drawSoftBlob(ga, W * 0.66f, H * 0.68f, 75f, 50f, new Color(clamp(r0 - 28), clamp(g0 - 20), clamp(b0 - 14), 95));
        // Back neck hairline shade
        ga.setColor(new Color(clamp(r0 - 30), clamp(g0 - 22), clamp(b0 - 16), 140));
        ga.fillRect(0, 0, (int) (W * 0.22f), H);
        ga.fillRect((int) (W * 0.78f), 0, (int) (W * 0.22f), H);

        // Eye sockets subtle depth (R u=0.438, L u=0.562, v=0.406)
        float eyeRv = H * 0.406f, eyeLv = H * 0.406f;
        float eyeRu = W * 0.438f, eyeLu = W * 0.562f;
        drawSoftBlob(ga, eyeRu, eyeRv, 34f, 22f, new Color(clamp(r0 - 32), clamp(g0 - 22), clamp(b0 - 16), 130));
        drawSoftBlob(ga, eyeLu, eyeLv, 34f, 22f, new Color(clamp(r0 - 32), clamp(g0 - 22), clamp(b0 - 16), 130));

        // Draw crisp realistic eyes
        drawDetailedEye(ga, eyeRu, eyeRv, 19.5f, 10.5f, r0, g0, b0);
        drawDetailedEye(ga, eyeLu, eyeLv, 19.5f, 10.5f, r0, g0, b0);

        // Sculpted eyebrows (v ~ 0.328)
        drawEyebrow(ga, eyeRu, H * 0.328f, true, maleStubble);
        drawEyebrow(ga, eyeLu, H * 0.328f, false, maleStubble);

        // Nose bridge highlight + nostrils (u=0.500, v=0.42..0.605)
        drawSoftBlob(ga, W * 0.50f, H * 0.50f, 12f, 44f, new Color(clamp(r0 + 34), clamp(g0 + 24), clamp(b0 + 16), 145));
        drawSoftBlob(ga, W * 0.50f, H * 0.595f, 17f, 13f, new Color(clamp(r0 + 24), clamp(g0 + 16), clamp(b0 + 10), 130));
        // Nostrils & alar shadow
        ga.setColor(new Color(26, 14, 10, 210));
        ga.fillOval((int) (W * 0.483f - 5), (int) (H * 0.605f - 3), 10, 6);
        ga.fillOval((int) (W * 0.517f - 5), (int) (H * 0.605f - 3), 10, 6);
        drawSoftBlob(ga, W * 0.474f, H * 0.592f, 11f, 10f, new Color(clamp(r0 - 26), clamp(g0 - 18), clamp(b0 - 12), 110));
        drawSoftBlob(ga, W * 0.526f, H * 0.592f, 11f, 10f, new Color(clamp(r0 - 26), clamp(g0 - 18), clamp(b0 - 12), 110));

        // Full realistic lips (u=0.45..0.55, v=0.695..0.742)
        float mouthX = W * 0.50f, mouthY = H * 0.715f;
        // Upper lip
        GeneralPath upperLip = new GeneralPath();
        upperLip.moveTo(mouthX - 44, mouthY);
        upperLip.quadTo(mouthX - 18, mouthY - 12, mouthX - 6, mouthY - 8);
        upperLip.quadTo(mouthX, mouthY - 5, mouthX + 6, mouthY - 8);
        upperLip.quadTo(mouthX + 18, mouthY - 12, mouthX + 44, mouthY);
        upperLip.closePath();
        ga.setColor(new Color(clamp(r0 - 16), clamp(g0 - 18), clamp(b0 - 12), 235));
        ga.fill(upperLip);

        // Lower lip
        GeneralPath lowerLip = new GeneralPath();
        lowerLip.moveTo(mouthX - 42, mouthY);
        lowerLip.quadTo(mouthX, mouthY + 18, mouthX + 42, mouthY);
        lowerLip.closePath();
        ga.setColor(new Color(clamp(r0 + 18), clamp(g0 - 2), clamp(b0 + 2), 235));
        ga.fill(lowerLip);
        drawSoftBlob(ga, mouthX, mouthY + 7f, 20f, 5f, new Color(clamp(r0 + 38), clamp(g0 + 14), clamp(b0 + 12), 110));

        // Mouth crease
        ga.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        ga.setColor(new Color(24, 12, 10, 220));
        ga.draw(new QuadCurve2D.Float(mouthX - 44, mouthY, mouthX, mouthY + 2, mouthX + 44, mouthY));

        // Subtle male facial hair (fade hairline, neat mustache & chin goatee)
        if (maleStubble) {
            ga.setColor(new Color(18, 13, 12, 75));
            for (int i = 0; i < 4200; i++) {
                float angle = rng.nextFloat() * 6.283f;
                int px = (int) (mouthX + (rng.nextFloat() - 0.5f) * 95);
                int py = (int) (H * 0.78f + rng.nextFloat() * 105);
                if (Math.hypot((px - mouthX) / 52f, (py - H * 0.87f) / 48f) < 1.0f) {
                    ga.fillRect(px, py, 2, 2);
                }
            }
            // Neat mustache trace
            drawSoftBlob(ga, mouthX, mouthY - 12f, 44f, 6f, new Color(20, 14, 13, 105));
            // Hairline shadow across top forehead
            ga.fillRect(0, 0, W, (int) (H * 0.055f));
        } else {
            // Subtle warm cheek & lip tint
            drawSoftBlob(ga, W * 0.39f, H * 0.56f, 48f, 26f, new Color(165, 62, 54, 48));
            drawSoftBlob(ga, W * 0.61f, H * 0.56f, 48f, 26f, new Color(165, 62, 54, 48));
        }

        // Ears (u=0.25 and u=0.75, v=0.35..0.52)
        drawEar(ga, W * 0.25f, H * 0.43f, r0, g0, b0);
        drawEar(ga, W * 0.75f, H * 0.43f, r0, g0, b0);

        ga.dispose();

        // Add subtle organic skin micro-variation + build normal/roughness
        Graphics2D gr = rough.createGraphics();
        gr.setColor(new Color(128, 128, 128)); // ~0.50 roughness
        gr.fillRect(0, 0, W, H);
        // Glossy eyes (low roughness ~0.10) & semi-gloss lips (~0.32)
        gr.setColor(new Color(26, 26, 26));
        gr.fillOval((int) (eyeRu - 18), (int) (eyeRv - 9), 36, 18);
        gr.fillOval((int) (eyeLu - 18), (int) (eyeLv - 9), 36, 18);
        gr.setColor(new Color(84, 84, 84));
        gr.fillOval((int) (mouthX - 42), (int) (mouthY - 9), 84, 24);
        gr.dispose();

        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int rgb = albedo.getRGB(x, y);
                int pr = (rgb >> 16) & 0xff, pg = (rgb >> 8) & 0xff, pb = rgb & 0xff;
                float pore = (rng.nextFloat() - 0.5f) * 7f;
                int nr = clamp(Math.round(pr + pore));
                int ng = clamp(Math.round(pg + pore * 0.8f));
                int nb = clamp(Math.round(pb + pore * 0.6f));
                albedo.setRGB(x, y, (nr << 16) | (ng << 8) | nb);
                height[y][x] = (pr + pg + pb) / (3f * 255f) + pore * 0.015f;
            }
        }
        BufferedImage norm = heightToNormal(height, 2.6f);
        writeJpeg(albedo, new File(dir, prefix + "_albedo.jpg"), 0.92f);
        writeJpeg(norm, new File(dir, prefix + "_normal.jpg"), 0.90f);
        writeJpeg(rough, new File(dir, prefix + "_rough.jpg"), 0.88f);
    }

    private static void drawDetailedEye(Graphics2D g, float cx, float cy, float rx, float ry, int r0, int g0, int b0) {
        // Almond sclera opening
        GeneralPath eyeShape = new GeneralPath();
        eyeShape.moveTo(cx - rx, cy);
        eyeShape.quadTo(cx, cy - ry * 1.15f, cx + rx, cy);
        eyeShape.quadTo(cx, cy + ry * 0.95f, cx - rx, cy);
        eyeShape.closePath();

        Shape prevClip = g.getClip();
        g.setClip(eyeShape);
        g.setColor(new Color(238, 232, 224));
        g.fill(eyeShape);
        // Subtle top lid shadow inside eye
        g.setColor(new Color(145, 130, 122, 110));
        g.fillRect((int) (cx - rx), (int) (cy - ry - 1), (int) (rx * 2), (int) (ry * 0.45f));
        // Rich dark brown iris + pupil
        float ir = ry * 0.84f;
        g.setColor(new Color(48, 28, 16));
        g.fill(new Ellipse2D.Float(cx - ir, cy - ir, ir * 2f, ir * 2f));
        g.setColor(new Color(14, 10, 10));
        float pr = ir * 0.48f;
        g.fill(new Ellipse2D.Float(cx - pr, cy - pr, pr * 2f, pr * 2f));
        // Corneal highlight glint
        g.setColor(new Color(255, 255, 255, 235));
        g.fill(new Ellipse2D.Float(cx + ir * 0.25f, cy - ir * 0.45f, 3.8f, 3.8f));
        g.setClip(prevClip);

        // Upper lash line & eyelid crease
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(18, 12, 10));
        g.draw(new QuadCurve2D.Float(cx - rx - 1, cy + 1, cx, cy - ry * 1.15f, cx + rx + 1, cy + 1));
        g.setStroke(new BasicStroke(1.3f));
        g.setColor(new Color(clamp(r0 - 38), clamp(g0 - 26), clamp(b0 - 18), 185));
        g.draw(new QuadCurve2D.Float(cx - rx * 0.9f, cy - ry * 0.5f, cx, cy - ry * 1.6f, cx + rx * 0.9f, cy - ry * 0.5f));
    }

    private static void drawEyebrow(Graphics2D g, float cx, float cy, boolean isRight, boolean thick) {
        g.setColor(new Color(20, 14, 12, 225));
        g.setStroke(new BasicStroke(thick ? 6.5f : 4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float s = isRight ? 1f : -1f;
        g.draw(new QuadCurve2D.Float(cx - 24 * s, cy + 4, cx - 2 * s, cy - 6, cx + 22 * s, cy + 1));
    }

    private static void drawEar(Graphics2D g, float cx, float cy, int r0, int g0, int b0) {
        drawSoftBlob(g, cx, cy, 24f, 34f, new Color(clamp(r0 - 22), clamp(g0 - 16), clamp(b0 - 12), 180));
        drawSoftBlob(g, cx, cy + 2f, 11f, 18f, new Color(clamp(r0 - 38), clamp(g0 - 26), clamp(b0 - 20), 170));
    }

    private static void generateCharacterSkin(File dir, String prefix, int r0, int g0, int b0) throws Exception {
        int S = 512;
        BufferedImage albedo = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] height = new float[S][S];
        BufferedImage rough = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        Random rng = new Random(101 + r0);

        for (int y = 0; y < S; y++) {
            float v = y / (float) S;
            // Subtle warm gradient from shoulder/upper arm to forearm/hand
            float light = 1.04f - 0.08f * (float) Math.sin(v * Math.PI);
            for (int x = 0; x < S; x++) {
                float u = x / (float) S;
                float muscle = 0.04f * (float) Math.cos(u * 4.0 * Math.PI);
                float pore = (rng.nextFloat() - 0.5f) * 6f;
                int r = clamp(Math.round(r0 * (light + muscle) + pore));
                int g = clamp(Math.round(g0 * (light + muscle) + pore * 0.8f));
                int b = clamp(Math.round(b0 * (light + muscle) + pore * 0.6f));
                albedo.setRGB(x, y, (r << 16) | (g << 8) | b);
                height[y][x] = 0.5f + muscle * 0.4f + pore * 0.01f;
                int rv = clamp(128 + (int) (pore * 2f));
                rough.setRGB(x, y, (rv << 16) | (rv << 8) | rv);
            }
        }
        writeJpeg(albedo, new File(dir, prefix + "_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(height, 2.2f), new File(dir, prefix + "_normal.jpg"), 0.88f);
        writeJpeg(rough, new File(dir, prefix + "_rough.jpg"), 0.86f);
    }

    private static void generateShirtWeave(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Random rng = new Random(77);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                float weave = ((x % 4 < 2) ^ (y % 4 < 2)) ? 14f : -10f;
                float fold = 12f * (float) Math.sin(x * 0.045f + Math.sin(y * 0.025f) * 2.0f);
                float noise = (rng.nextFloat() - 0.5f) * 8f;
                int v = clamp(Math.round(224f + weave * 0.45f + fold * 0.65f + noise));
                img.setRGB(x, y, (v << 16) | (v << 8) | v);
                h[y][x] = (v / 255f);
            }
        }
        writeJpeg(img, new File(dir, "cloth_weave_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 2.4f), new File(dir, "cloth_weave_normal.jpg"), 0.88f);
    }

    private static void generateDenimFabric(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Random rng = new Random(88);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                int twill = ((x + y) % 5 < 2) ? 16 : -12;
                float noise = (rng.nextFloat() - 0.5f) * 14f;
                int r = clamp(Math.round(175 + twill + noise));
                int g = clamp(Math.round(192 + twill + noise));
                int b = clamp(Math.round(218 + twill + noise));
                img.setRGB(x, y, (r << 16) | (g << 8) | b);
                h[y][x] = (twill + noise) / 80f + 0.5f;
            }
        }
        writeJpeg(img, new File(dir, "denim_twill_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 2.8f), new File(dir, "denim_twill_normal.jpg"), 0.88f);
    }

    private static void generateSneakerTexture(File dir) throws Exception {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                boolean meshDot = ((x % 6) < 3) && ((y % 6) < 3);
                int v = meshDot ? 236 : 208;
                img.setRGB(x, y, (v << 16) | (v << 8) | v);
                h[y][x] = meshDot ? 0.65f : 0.35f;
            }
        }
        writeJpeg(img, new File(dir, "sneaker_mesh_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 2.5f), new File(dir, "sneaker_mesh_normal.jpg"), 0.88f);
    }

    private static void generateKitengeFabric(File dir, String name, Color c1, Color c2, Color c3) throws Exception {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c1);
        g.fillRect(0, 0, S, S);
        int cell = 64;
        for (int gy = 0; gy < S; gy += cell) {
            for (int gx = 0; gx < S; gx += cell) {
                g.setColor(c2);
                g.fillPolygon(
                    new int[]{gx + cell / 2, gx + cell - 4, gx + cell / 2, gx + 4},
                    new int[]{gy + 4, gy + cell / 2, gy + cell - 4, gy + cell / 2},
                    4
                );
                g.setColor(c3);
                g.fillOval(gx + cell / 2 - 12, gy + cell / 2 - 12, 24, 24);
                g.setColor(new Color(248, 244, 224));
                g.drawOval(gx + cell / 2 - 16, gy + cell / 2 - 16, 32, 32);
            }
        }
        g.dispose();
        writeJpeg(img, new File(dir, name), 0.90f);
    }

    private static void generateCurtainGlass(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Graphics2D g = img.createGraphics();
        g.setPaint(new GradientPaint(0, 0, new Color(36, 76, 108), 0, S, new Color(62, 114, 148)));
        g.fillRect(0, 0, S, S);

        Random rng = new Random(19);
        int cols = 4, rows = 4;
        int cw = S / cols, ch = S / rows;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x = c * cw, y = r * ch;
                // Subtle interior office depth variation
                boolean litBlind = rng.nextFloat() > 0.42f;
                g.setColor(litBlind ? new Color(84, 134, 162, 140) : new Color(24, 48, 72, 160));
                g.fillRect(x + 8, y + 8, cw - 16, ch - 16);
                // Vertical blind slats
                g.setColor(new Color(140, 185, 210, 48));
                for (int sx = x + 14; sx < x + cw - 12; sx += 12) {
                    g.fillRect(sx, y + 10, 3, ch - 20);
                }
                // Diagonal sky reflection sheen
                g.setColor(new Color(185, 225, 250, 55));
                g.fillPolygon(new int[]{x + 8, x + cw / 2, x + 8}, new int[]{y + 8, y + 8, y + ch / 2}, 3);
                // Metallic mullion frames
                g.setColor(new Color(44, 52, 62));
                g.fillRect(x, y, cw, 9);
                g.fillRect(x, y, 9, ch);
                g.fillRect(x, y + ch - 4, cw, 4);
            }
        }
        g.dispose();

        BufferedImage rough = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                boolean mullion = (x % cw < 9) || (y % ch < 9) || (y % ch >= ch - 4);
                h[y][x] = mullion ? 0.9f : 0.25f;
                int gVal = mullion ? 250 : 185;
                int bVal = mullion ? 210 : 255;
                rough.setRGB(x, y, (200 << 16) | (gVal << 8) | bVal);
            }
        }
        writeJpeg(img, new File(dir, "arch_curtain_glass_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 4.0f), new File(dir, "arch_curtain_glass_normal.jpg"), 0.88f);
        writeJpeg(rough, new File(dir, "arch_curtain_glass_rough.jpg"), 0.88f);
    }

    private static void generateBrickWindowFacade(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Graphics2D g = img.createGraphics();
        Random rng = new Random(33);
        // Base mortar
        g.setColor(new Color(172, 162, 148));
        g.fillRect(0, 0, S, S);
        int bh = 16, bw = 42;
        for (int row = 0; row < S / bh; row++) {
            int offset = (row % 2 == 0) ? 0 : bw / 2;
            for (int col = -1; col <= S / bw; col++) {
                int v = 185 + rng.nextInt(38);
                g.setColor(new Color(v, (int) (v * 0.82f), (int) (v * 0.68f)));
                int bx = col * bw + offset + 2, by = row * bh + 2;
                g.fillRect(bx, by, bw - 3, bh - 3);
                for (int yy = Math.max(0, by); yy < Math.min(S, by + bh - 3); yy++) {
                    for (int xx = Math.max(0, bx); xx < Math.min(S, bx + bw - 3); xx++) {
                        h[yy][xx] = 0.72f + rng.nextFloat() * 0.08f;
                    }
                }
            }
        }
        // Subtle architectural vertical & horizontal cornice bands + recessed windows
        int cols = 4, rows = 4;
        int cw = S / cols, ch = S / rows;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int x = c * cw, y = r * ch;
                // Stone window surround / lintel
                g.setColor(new Color(134, 126, 118));
                g.fillRect(x + 22, y + 18, cw - 44, ch - 34);
                // Recessed dark glass pane
                g.setColor(rng.nextFloat() > 0.35f ? new Color(34, 58, 76) : new Color(56, 74, 88));
                g.fillRect(x + 28, y + 24, cw - 56, ch - 46);
                // Window crossbar & sill
                g.setColor(new Color(205, 198, 188));
                g.fillRect(x + 28, y + ch / 2 - 2, cw - 56, 4);
                g.fillRect(x + 18, y + ch - 18, cw - 36, 7);
                for (int yy = y + 24; yy < y + ch - 22; yy++) {
                    for (int xx = x + 28; xx < x + cw - 28; xx++) {
                        h[yy][xx] = 0.12f;
                    }
                }
            }
        }
        g.dispose();
        writeJpeg(img, new File(dir, "arch_brick_facade_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 3.6f), new File(dir, "arch_brick_facade_normal.jpg"), 0.88f);
    }

    private static void generateOfficeConcreteFacade(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Graphics2D g = img.createGraphics();
        Random rng = new Random(55);
        g.setColor(new Color(190, 186, 178));
        g.fillRect(0, 0, S, S);
        int panel = 128;
        for (int py = 0; py < S; py += panel) {
            for (int px = 0; px < S; px += panel) {
                int tone = 178 + rng.nextInt(26);
                g.setColor(new Color(tone, tone - 3, tone - 8));
                g.fillRect(px + 2, py + 2, panel - 4, panel - 4);
                // Modern ribbon window across panel
                g.setColor(new Color(38, 66, 92));
                g.fillRect(px + 12, py + 30, panel - 24, 68);
                g.setColor(new Color(92, 138, 172, 120));
                g.fillRect(px + 18, py + 36, (panel - 36) / 2, 56);
                g.setColor(new Color(122, 124, 128));
                g.fillRect(px + panel / 2 - 2, py + 30, 4, 68);
                for (int y = py + 30; y < py + 98; y++) {
                    for (int x = px + 12; x < px + panel - 12; x++) {
                        h[y][x] = 0.2f;
                    }
                }
            }
        }
        g.dispose();
        writeJpeg(img, new File(dir, "arch_office_concrete_albedo.jpg"), 0.90f);
        writeJpeg(heightToNormal(h, 3.2f), new File(dir, "arch_office_concrete_normal.jpg"), 0.88f);
    }

    private static void generateShopfrontFacade(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(216, 206, 188));
        g.fillRect(0, 0, S, S);
        // Header signboard strip
        g.setColor(new Color(22, 58, 96));
        g.fillRect(0, 0, S, 118);
        g.setColor(new Color(245, 188, 36));
        g.fillRect(0, 108, S, 10);
        g.setFont(new Font("SansSerif", Font.BOLD, 34));
        g.setColor(new Color(248, 248, 244));
        g.drawString("KARIAKOO PLAZA", 96, 70);
        // Warm illuminated shop display bays
        g.setColor(new Color(44, 52, 62));
        g.fillRect(16, 140, 210, 340);
        g.fillRect(286, 140, 210, 340);
        g.setPaint(new GradientPaint(0, 148, new Color(84, 128, 156), 0, 460, new Color(212, 166, 98)));
        g.fillRect(24, 148, 194, 324);
        g.fillRect(294, 148, 194, 324);
        // Central glazed entrance door
        g.setColor(new Color(32, 36, 44));
        g.fillRect(234, 168, 44, 344);
        g.setColor(new Color(72, 112, 138));
        g.fillRect(240, 178, 32, 326);
        g.dispose();
        writeJpeg(img, new File(dir, "arch_shopfront_albedo.jpg"), 0.90f);
    }

    private static void generateCorrugatedMetal(File dir) throws Exception {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Random rng = new Random(12);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                float rib = (float) Math.sin(x * 2.0 * Math.PI / 16.0);
                float grit = (rng.nextFloat() - 0.5f) * 10f;
                int v = clamp(Math.round(168 + rib * 24f + grit));
                img.setRGB(x, y, (v << 16) | (v << 8) | (v + 6));
                h[y][x] = 0.5f + rib * 0.42f;
            }
        }
        writeJpeg(img, new File(dir, "arch_corrugated_albedo.jpg"), 0.88f);
        writeJpeg(heightToNormal(h, 4.2f), new File(dir, "arch_corrugated_normal.jpg"), 0.88f);
    }

    private static void generateSidewalkPaver(File dir) throws Exception {
        int S = 512;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Random rng = new Random(71);
        int cell = 64;
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                boolean joint = (x % cell < 3) || (y % cell < 3);
                int tileSeed = (x / cell) * 31 + (y / cell) * 17;
                int tone = 118 + ((tileSeed & 7) * 4) + rng.nextInt(10);
                if (joint) {
                    img.setRGB(x, y, (72 << 16) | (74 << 8) | 76);
                    h[y][x] = 0.15f;
                } else {
                    int r = clamp(tone + 4), g = clamp(tone + 2), b = clamp(tone - 2);
                    img.setRGB(x, y, (r << 16) | (g << 8) | b);
                    h[y][x] = 0.72f + rng.nextFloat() * 0.08f;
                }
            }
        }
        writeJpeg(img, new File(dir, "arch_sidewalk_paver_albedo.jpg"), 0.88f);
        writeJpeg(heightToNormal(h, 3.0f), new File(dir, "arch_sidewalk_paver_normal.jpg"), 0.86f);
    }

    private static void generateAsphaltSurface(File dir) throws Exception {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] h = new float[S][S];
        Random rng = new Random(93);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                int grit = 42 + rng.nextInt(26);
                img.setRGB(x, y, (grit << 16) | ((grit + 2) << 8) | (grit + 5));
                h[y][x] = grit / 80f;
            }
        }
        writeJpeg(img, new File(dir, "arch_asphalt_albedo.jpg"), 0.86f);
        writeJpeg(heightToNormal(h, 2.5f), new File(dir, "arch_asphalt_normal.jpg"), 0.86f);
    }

    private static void generateSandAndOcean(File dir) throws Exception {
        int S = 256;
        BufferedImage sand = new BufferedImage(S, S, BufferedImage.TYPE_INT_RGB);
        float[][] hSand = new float[S][S];
        float[][] hOcean = new float[S][S];
        Random rng = new Random(123);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                float ripple = (float) Math.sin(x * 0.14f + Math.sin(y * 0.09f) * 1.5f);
                float grain = (rng.nextFloat() - 0.5f) * 16f;
                int sr = clamp(Math.round(212 + ripple * 8f + grain));
                int sg = clamp(Math.round(182 + ripple * 7f + grain * 0.8f));
                int sb = clamp(Math.round(126 + ripple * 5f + grain * 0.6f));
                sand.setRGB(x, y, (sr << 16) | (sg << 8) | sb);
                hSand[y][x] = 0.5f + ripple * 0.25f + grain * 0.01f;

                float wave = (float) (Math.sin(x * 0.18 + y * 0.10) * 0.45 + Math.cos(x * 0.07 - y * 0.22) * 0.35);
                hOcean[y][x] = 0.5f + wave * 0.42f;
            }
        }
        writeJpeg(sand, new File(dir, "arch_sand_albedo.jpg"), 0.88f);
        writeJpeg(heightToNormal(hSand, 2.2f), new File(dir, "arch_sand_normal.jpg"), 0.86f);
        writeJpeg(heightToNormal(hOcean, 3.6f), new File(dir, "arch_ocean_normal.jpg"), 0.88f);
    }

    private static BufferedImage heightToNormal(float[][] h, float strength) {
        int H = h.length, W = h[0].length;
        BufferedImage norm = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < H; y++) {
            int ym = (y - 1 + H) % H, yp = (y + 1) % H;
            for (int x = 0; x < W; x++) {
                int xm = (x - 1 + W) % W, xp = (x + 1) % W;
                float dx = (h[y][xp] - h[y][xm]) * strength;
                float dy = (h[yp][x] - h[ym][x]) * strength;
                float nx = -dx, ny = -dy, nz = 1.0f;
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                nx /= len; ny /= len; nz /= len;
                int r = clamp(Math.round((nx * 0.5f + 0.5f) * 255f));
                int g = clamp(Math.round((ny * 0.5f + 0.5f) * 255f));
                int b = clamp(Math.round((nz * 0.5f + 0.5f) * 255f));
                norm.setRGB(x, y, (r << 16) | (g << 8) | b);
            }
        }
        return norm;
    }

    private static void drawSoftBlob(Graphics2D g, float cx, float cy, float rx, float ry, Color col) {
        Paint prev = g.getPaint();
        float[] dist = {0.0f, 1.0f};
        Color[] cols = {col, new Color(col.getRed(), col.getGreen(), col.getBlue(), 0)};
        float r = Math.max(rx, ry);
        RadialGradientPaint rg = new RadialGradientPaint(new Point2D.Float(cx, cy), r, dist, cols);
        g.setPaint(rg);
        g.fill(new Ellipse2D.Float(cx - rx, cy - ry, rx * 2f, ry * 2f));
        g.setPaint(prev);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static void writeJpeg(BufferedImage img, File file, float quality) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        ImageWriter writer = writers.next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        try (FileImageOutputStream out = new FileImageOutputStream(file)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(img, null, null), param);
        }
        writer.dispose();
    }
}
