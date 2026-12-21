package com.rahul.jodaan.util;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Generates original, colorful, high-resolution local PNG poster assets
 * using Java2D (gradients + geometric campus/tech/scholarship illustrations).
 */
public final class PosterAssetGenerator {

    private PosterAssetGenerator() {}

    public static void main(String[] args) throws IOException {
        File outDir = new File("src/main/resources/com/rahul/jodaan/images/posters");
        if (!outDir.exists() && !outDir.mkdirs()) {
            throw new IOException("Could not create poster directory: " + outDir.getAbsolutePath());
        }

        // 13 Card Posters (800x450)
        generate(outDir, "hackathon-ai.png", 800, 450, new Color(0x4C1D95), new Color(0x2563EB), new Color(0x14B8A6), "HACKATHON");
        generate(outDir, "hackathon-campus.png", 800, 450, new Color(0x312E81), new Color(0x0D9488), new Color(0xF59E0B), "HACKATHON");
        generate(outDir, "internship-backend.png", 800, 450, new Color(0x0F766E), new Color(0x1D4ED8), new Color(0x38BDF8), "INTERNSHIP");
        generate(outDir, "internship-genai.png", 800, 450, new Color(0x0D9488), new Color(0x6D28D9), new Color(0x2DD4BF), "INTERNSHIP");
        generate(outDir, "internship-campus.png", 800, 450, new Color(0x1E3A8A), new Color(0x0F766E), new Color(0xFBBF24), "INTERNSHIP");
        generate(outDir, "job-skyline.png", 800, 450, new Color(0x1E293B), new Color(0xD97706), new Color(0x38BDF8), "JOB");
        generate(outDir, "job-startup.png", 800, 450, new Color(0x0F172A), new Color(0xB45309), new Color(0x14B8A6), "JOB");
        generate(outDir, "scholarship-book.png", 800, 450, new Color(0x065F46), new Color(0xD97706), new Color(0xFDE68A), "SCHOLARSHIP");
        generate(outDir, "scholarship-rise.png", 800, 450, new Color(0x047857), new Color(0xF59E0B), new Color(0x34D399), "SCHOLARSHIP");
        generate(outDir, "research-orbit.png", 800, 450, new Color(0x0E7490), new Color(0x4338CA), new Color(0x67E8F9), "RESEARCH");
        generate(outDir, "competition-code.png", 800, 450, new Color(0xBE123C), new Color(0x6D28D9), new Color(0xFB7185), "COMPETITION");
        generate(outDir, "mentor-network.png", 800, 450, new Color(0x0F766E), new Color(0x4F46E5), new Color(0x5EEAD4), "MENTOR");
        generate(outDir, "resource-library.png", 800, 450, new Color(0x1D4ED8), new Color(0x059669), new Color(0xFBBF24), "RESOURCE");

        // 5 Hero Posters (1600x900)
        generate(outDir, "hero-genai.png", 1600, 900, new Color(0x0D9488), new Color(0x5B21B6), new Color(0x38BDF8), "INTERNSHIP");
        generate(outDir, "hero-hackathon.png", 1600, 900, new Color(0x4338CA), new Color(0x0F766E), new Color(0xF59E0B), "HACKATHON");
        generate(outDir, "hero-internship.png", 1600, 900, new Color(0x1E40AF), new Color(0x0D9488), new Color(0x67E8F9), "INTERNSHIP");
        generate(outDir, "hero-scholarship.png", 1600, 900, new Color(0x065F46), new Color(0xD97706), new Color(0xFDE047), "SCHOLARSHIP");
        generate(outDir, "hero-mentor.png", 1600, 900, new Color(0x0F766E), new Color(0x312E81), new Color(0x2DD4BF), "MENTOR");

        System.out.println("Generated 18 poster PNGs in " + outDir.getAbsolutePath());
    }

    private static void generate(File dir, String name, int w, int h,
                                 Color c1, Color c2, Color accent, String theme) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Rich multi-layer gradient background
        g.setPaint(new GradientPaint(0, 0, c1, w, h, c2));
        g.fillRect(0, 0, w, h);

        // Soft glowing radial highlights on right side
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 55));
        g.fill(new Ellipse2D.Double(w * 0.50, -h * 0.15, w * 0.60, h * 0.90));
        g.setColor(new Color(255, 255, 255, 28));
        g.fill(new Ellipse2D.Double(w * 0.62, h * 0.25, w * 0.35, h * 0.60));

        // Subtle geometric dot grid
        g.setColor(new Color(255, 255, 255, 34));
        int step = Math.max(28, w / 22);
        for (int x = (int) (w * 0.45); x < w - 20; x += step) {
            for (int y = 24; y < h - 24; y += step) {
                g.fill(new Ellipse2D.Double(x, y, 4, 4));
            }
        }

        // Theme-specific bright vector illustration positioned on the right 45%
        float strokeW = Math.max(3f, w / 220f);
        g.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (theme) {
            case "HACKATHON", "COMPETITION" -> drawHackathonArt(g, w, h, accent);
            case "INTERNSHIP" -> drawInternshipArt(g, w, h, accent);
            case "JOB" -> drawJobSkylineArt(g, w, h, accent);
            case "SCHOLARSHIP" -> drawScholarshipArt(g, w, h, accent);
            case "RESEARCH" -> drawResearchOrbitArt(g, w, h, accent);
            default -> drawNetworkArt(g, w, h, accent);
        }

        g.dispose();
        ImageIO.write(img, "png", new File(dir, name));
    }

    private static void drawHackathonArt(Graphics2D g, int w, int h, Color accent) {
        // Code window + trophy diamond
        double x = w * 0.56, y = h * 0.18, bw = w * 0.34, bh = h * 0.58;
        g.setColor(new Color(15, 23, 42, 165));
        g.fill(new RoundRectangle2D.Double(x, y, bw, bh, 26, 26));
        g.setColor(new Color(255, 255, 255, 110));
        g.draw(new RoundRectangle2D.Double(x, y, bw, bh, 26, 26));

        // Window dots
        g.setColor(accent);
        g.fill(new Ellipse2D.Double(x + bw * 0.08, y + bh * 0.08, bw * 0.04, bw * 0.04));
        g.setColor(new Color(245, 181, 68));
        g.fill(new Ellipse2D.Double(x + bw * 0.15, y + bh * 0.08, bw * 0.04, bw * 0.04));

        // Code brackets < />
        g.setColor(Color.WHITE);
        double cy = y + bh * 0.52;
        GeneralPath leftB = new GeneralPath();
        leftB.moveTo(x + bw * 0.32, cy - bh * 0.14);
        leftB.lineTo(x + bw * 0.20, cy);
        leftB.lineTo(x + bw * 0.32, cy + bh * 0.14);
        g.draw(leftB);

        GeneralPath rightB = new GeneralPath();
        rightB.moveTo(x + bw * 0.68, cy - bh * 0.14);
        rightB.lineTo(x + bw * 0.80, cy);
        rightB.lineTo(x + bw * 0.68, cy + bh * 0.14);
        g.draw(rightB);

        g.setColor(accent);
        g.drawLine((int) (x + bw * 0.54), (int) (cy - bh * 0.16), (int) (x + bw * 0.46), (int) (cy + bh * 0.16));
    }

    private static void drawInternshipArt(Graphics2D g, int w, int h, Color accent) {
        // Campus/office blocks + upward growth path
        double baseY = h * 0.78;
        double[] bx = {w * 0.56, w * 0.67, w * 0.78};
        double[] bh = {h * 0.28, h * 0.42, h * 0.54};
        double bw = w * 0.09;

        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(255, 255, 255, 45 + i * 25));
            g.fill(new RoundRectangle2D.Double(bx[i], baseY - bh[i], bw, bh[i], 14, 14));
            g.setColor(new Color(255, 255, 255, 130));
            g.draw(new RoundRectangle2D.Double(bx[i], baseY - bh[i], bw, bh[i], 14, 14));
        }

        // Upward arrow path
        g.setColor(accent);
        GeneralPath path = new GeneralPath();
        path.moveTo(w * 0.52, h * 0.68);
        path.lineTo(w * 0.68, h * 0.42);
        path.lineTo(w * 0.86, h * 0.20);
        g.draw(path);
        g.fill(new Ellipse2D.Double(w * 0.86 - 10, h * 0.20 - 10, 20, 20));
    }

    private static void drawJobSkylineArt(Graphics2D g, int w, int h, Color accent) {
        double baseY = h * 0.82;
        double[] xs = {w * 0.54, w * 0.62, w * 0.72, w * 0.82};
        double[] hs = {h * 0.34, h * 0.56, h * 0.46, h * 0.62};
        double bw = w * 0.075;
        for (int i = 0; i < xs.length; i++) {
            g.setColor(new Color(15, 23, 42, 160));
            g.fill(new RoundRectangle2D.Double(xs[i], baseY - hs[i], bw, hs[i], 10, 10));
            g.setColor(accent);
            g.draw(new RoundRectangle2D.Double(xs[i], baseY - hs[i], bw, hs[i], 10, 10));
        }
    }

    private static void drawScholarshipArt(Graphics2D g, int w, int h, Color accent) {
        // Rising sun arc + open book curves
        double cx = w * 0.72, cy = h * 0.62;
        g.setColor(new Color(253, 224, 71, 90));
        g.fill(new Arc2D.Double(cx - w * 0.14, cy - w * 0.14, w * 0.28, w * 0.28, 0, 180, Arc2D.PIE));
        g.setColor(accent);
        g.draw(new Arc2D.Double(cx - w * 0.14, cy - w * 0.14, w * 0.28, w * 0.28, 0, 180, Arc2D.OPEN));

        // Open book pages
        g.setColor(Color.WHITE);
        GeneralPath book = new GeneralPath();
        book.moveTo(cx - w * 0.16, cy + h * 0.14);
        book.quadTo(cx - w * 0.08, cy + h * 0.02, cx, cy + h * 0.12);
        book.quadTo(cx + w * 0.08, cy + h * 0.02, cx + w * 0.16, cy + h * 0.14);
        g.draw(book);
    }

    private static void drawResearchOrbitArt(Graphics2D g, int w, int h, Color accent) {
        double cx = w * 0.72, cy = h * 0.50;
        double[] radii = {w * 0.07, w * 0.13, w * 0.19};
        for (double r : radii) {
            g.setColor(new Color(255, 255, 255, 110));
            g.draw(new Ellipse2D.Double(cx - r, cy - r * 0.55, r * 2, r * 1.1));
        }
        g.setColor(accent);
        g.fill(new Ellipse2D.Double(cx - 14, cy - 14, 28, 28));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(cx + radii[1] - 8, cy - 8, 16, 16));
    }

    private static void drawNetworkArt(Graphics2D g, int w, int h, Color accent) {
        double[][] pts = {
                {w * 0.58, h * 0.34}, {w * 0.74, h * 0.24}, {w * 0.86, h * 0.46},
                {w * 0.72, h * 0.70}, {w * 0.56, h * 0.62}
        };
        g.setColor(new Color(255, 255, 255, 110));
        for (int i = 0; i < pts.length; i++) {
            double[] a = pts[i];
            double[] b = pts[(i + 1) % pts.length];
            g.drawLine((int) a[0], (int) a[1], (int) b[0], (int) b[1]);
        }
        for (double[] p : pts) {
            g.setColor(accent);
            g.fill(new Ellipse2D.Double(p[0] - 12, p[1] - 12, 24, 24));
            g.setColor(Color.WHITE);
            g.draw(new Ellipse2D.Double(p[0] - 12, p[1] - 12, 24, 24));
        }
    }
}
