package com.rahul.jodaan.util;

import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;

import java.util.Locale;

/**
 * Generates original JavaFX geometric/gradient artwork for opportunities, mentors, and login.
 * Zero external or copyrighted images are used.
 */
public final class CinematicArtwork {

    private CinematicArtwork() {}

    public static String gradientForType(String type) {
        if (type == null) return "linear-gradient(to bottom right, #0F2027, #203A43, #111A2B)";
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "hackathon", "competition" -> "linear-gradient(to bottom right, #0D2E36, #143B52, #0B1220)";
            case "internship" -> "linear-gradient(to bottom right, #132542, #0F3847, #0B1220)";
            case "job" -> "linear-gradient(to bottom right, #182238, #243B55, #0B1220)";
            case "scholarship", "govt scheme" -> "linear-gradient(to bottom right, #332211, #1F2937, #0B1220)";
            case "research", "workshop" -> "linear-gradient(to bottom right, #1D1E3D, #0F3443, #0B1220)";
            default -> "linear-gradient(to bottom right, #132542, #182238, #0B1220)";
        };
    }

    public static Pane createCategoryArt(String type, String orgName, double w, double h) {
        Pane pane = new Pane();
        pane.setPrefSize(w, h);
        pane.setStyle("-fx-background-color: " + gradientForType(type) + ";");

        String t = type == null ? "" : type.toLowerCase(Locale.ROOT);
        if (t.contains("hack") || t.contains("comp")) {
            // Abstract code brackets, trophy diamond & glowing grid dots
            for (int x = 20; x < w; x += 48) {
                for (int y = 20; y < h; y += 44) {
                    Circle dot = new Circle(x, y, 1.5, Color.web("#14B8A6", 0.22));
                    pane.getChildren().add(dot);
                }
            }
            Polygon diamond = new Polygon(w * 0.78, h * 0.20, w * 0.86, h * 0.44, w * 0.78, h * 0.68, w * 0.70, h * 0.44);
            diamond.setFill(Color.web("#14B8A6", 0.14));
            diamond.setStroke(Color.web("#14B8A6", 0.45));
            diamond.setStrokeWidth(1.5);

            Label brackets = new Label("< / >");
            brackets.setStyle("-fx-font-size: 36px; -fx-font-weight: bold; -fx-text-fill: rgba(245,181,68,0.28);");
            brackets.setLayoutX(w * 0.62);
            brackets.setLayoutY(h * 0.28);
            pane.getChildren().addAll(diamond, brackets);
        } else if (t.contains("intern") || t.contains("job")) {
            // Abstract campus/skyline blocks & upward trajectory
            Rectangle b1 = new Rectangle(w * 0.62, h * 0.42, 34, h * 0.48);
            Rectangle b2 = new Rectangle(w * 0.71, h * 0.28, 42, h * 0.62);
            Rectangle b3 = new Rectangle(w * 0.82, h * 0.36, 36, h * 0.54);
            for (Rectangle r : new Rectangle[]{b1, b2, b3}) {
                r.setArcWidth(8);
                r.setArcHeight(8);
                r.setFill(Color.web("#2D7FF9", 0.16));
                r.setStroke(Color.web("#FFFFFF", 0.12));
            }
            Line path1 = new Line(w * 0.56, h * 0.72, w * 0.72, h * 0.46);
            Line path2 = new Line(w * 0.72, h * 0.46, w * 0.88, h * 0.22);
            path1.setStroke(Color.web("#14B8A6", 0.65));
            path2.setStroke(Color.web("#F5B544", 0.75));
            path1.setStrokeWidth(2.0);
            path2.setStrokeWidth(2.0);
            pane.getChildren().addAll(b1, b2, b3, path1, path2);
        } else if (t.contains("scholar") || t.contains("govt")) {
            // Abstract rising sun arc & star circle
            Arc sun = new Arc(w * 0.76, h * 0.68, 65, 65, 0, 180);
            sun.setType(ArcType.OPEN);
            sun.setFill(Color.web("#F5B544", 0.15));
            sun.setStroke(Color.web("#F5B544", 0.55));
            sun.setStrokeWidth(2.0);

            Circle c1 = new Circle(w * 0.76, h * 0.42, 22, Color.web("#14B8A6", 0.16));
            pane.getChildren().addAll(sun, c1);
        } else {
            // Research / Workshop: orbit rings & network nodes
            Circle ring1 = new Circle(w * 0.76, h * 0.48, 52, Color.TRANSPARENT);
            ring1.setStroke(Color.web("#14B8A6", 0.28));
            ring1.setStrokeWidth(1.5);
            Circle ring2 = new Circle(w * 0.76, h * 0.48, 28, Color.TRANSPARENT);
            ring2.setStroke(Color.web("#F5B544", 0.35));
            ring2.setStrokeWidth(1.5);
            Circle core = new Circle(w * 0.76, h * 0.48, 8, Color.web("#14B8A6", 0.75));
            pane.getChildren().addAll(ring1, ring2, core);
        }

        // Subtle organization watermark initials
        Label init = new Label(initials(orgName));
        init.setStyle("-fx-font-size: 46px; -fx-font-weight: bold; -fx-text-fill: rgba(255,255,255,0.08);");
        init.setLayoutX(w * 0.76);
        init.setLayoutY(h * 0.12);
        pane.getChildren().add(init);

        return pane;
    }

    public static Pane createLoginBackdrop(double w, double h) {
        Pane pane = new Pane();
        pane.setMouseTransparent(true);

        Circle glowTeal = new Circle(w * 0.22, h * 0.28, 190, Color.web("#14B8A6", 0.08));
        Circle glowAmber = new Circle(w * 0.78, h * 0.72, 220, Color.web("#F5B544", 0.06));
        Circle glowBlue = new Circle(w * 0.65, h * 0.20, 160, Color.web("#2D7FF9", 0.07));

        // Abstract campus silhouette & network lines
        double[][] nodes = {
                {110, 140}, {260, 95}, {410, 185}, {190, 290}, {360, 340}, {520, 140}
        };
        for (int i = 0; i < nodes.length - 1; i++) {
            Line l = new Line(nodes[i][0], nodes[i][1], nodes[i + 1][0], nodes[i + 1][1]);
            l.setStroke(Color.web("#FFFFFF", 0.08));
            l.setStrokeWidth(1.2);
            pane.getChildren().add(l);
        }
        for (double[] pt : nodes) {
            Circle c = new Circle(pt[0], pt[1], 4.5, Color.web("#14B8A6", 0.45));
            pane.getChildren().add(c);
        }

        pane.getChildren().addAll(glowTeal, glowAmber, glowBlue);
        return pane;
    }

    public static String initials(String text) {
        if (text == null || text.isBlank()) return "JD";
        String[] parts = text.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
    }
}
