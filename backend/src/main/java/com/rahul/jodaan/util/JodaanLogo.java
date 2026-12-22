package com.rahul.jodaan.util;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

/**
 * Jodaan's three-node mark adapts to the navigation bar and the sign-in photo.
 */
public final class JodaanLogo {

    private JodaanLogo() {}

    public static Group create(double size) {
        return create(size, null);
    }

    /** Optionally add the mark's drawing sequence to the sign-in timeline. */
    public static Group create(double size, Timeline entrance) {
        Group group = new Group();
        group.getStyleClass().add("network-mark");
        double s = size / 36.0;

        Line l1 = new Line(7 * s, 26 * s, 18 * s, 9 * s);
        l1.setStrokeWidth(2.0 * s);

        Line l2 = new Line(18 * s, 9 * s, 29 * s, 26 * s);
        l2.setStrokeWidth(2.0 * s);

        Line l3 = new Line(7 * s, 26 * s, 29 * s, 26 * s);
        l3.setStrokeWidth(1.6 * s);

        Circle topNode = new Circle(18 * s, 9 * s, 4.5 * s);
        topNode.getStyleClass().add("apex");
        Circle leftNode = new Circle(7 * s, 26 * s, 4.0 * s);
        Circle rightNode = new Circle(29 * s, 26 * s, 4.0 * s);

        group.getChildren().addAll(l3, l1, l2, leftNode, rightNode, topNode);
        if (entrance != null) {
            reveal(entrance, leftNode, 0);
            connect(entrance, l1, 70, 245);
            reveal(entrance, topNode, 195);
            connect(entrance, l2, 245, 420);
            connect(entrance, l3, 180, 420);
            reveal(entrance, rightNode, 370);
        }
        return group;
    }

    private static void connect(Timeline entrance, Line line, int start, int end) {
        double x = line.getEndX(), y = line.getEndY();
        line.setStrokeLineCap(StrokeLineCap.BUTT);
        line.setEndX(line.getStartX());
        line.setEndY(line.getStartY());
        entrance.getKeyFrames().addAll(
                new KeyFrame(Duration.millis(start), new KeyValue(line.endXProperty(), line.getStartX()),
                        new KeyValue(line.endYProperty(), line.getStartY())),
                new KeyFrame(Duration.millis(end), new KeyValue(line.endXProperty(), x, Interpolator.EASE_BOTH),
                        new KeyValue(line.endYProperty(), y, Interpolator.EASE_BOTH)));
    }

    private static void reveal(Timeline entrance, Circle dot, int start) {
        dot.setScaleX(0);
        dot.setScaleY(0);
        entrance.getKeyFrames().addAll(scale(dot, start, 0), scale(dot, start + 110, 1.12), scale(dot, start + 195, 1));
    }

    private static KeyFrame scale(Circle dot, int ms, double scale) {
        return new KeyFrame(Duration.millis(ms), new KeyValue(dot.scaleXProperty(), scale, Interpolator.EASE_OUT),
                new KeyValue(dot.scaleYProperty(), scale, Interpolator.EASE_OUT));
    }
}
