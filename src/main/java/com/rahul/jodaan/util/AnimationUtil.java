package com.rahul.jodaan.util;

import com.rahul.jodaan.service.AppContext;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Translate;
import javafx.util.Duration;

import java.util.List;

/**
 * Subtle editorial micro-animations (respects Reduce Motion setting).
 */
public final class AnimationUtil {
    public static final Interpolator GLIDE = Interpolator.SPLINE(0.2, 0.7, 0.2, 1);

    private AnimationUtil() {}

    /** Put all lines on the same clock so a new selection can finish the whole reveal at once. */
    public static void reveal(Timeline motion, Node line, int delayMs, double rise) {
        if (AppContext.isReduceMotion()) return;
        GaussianBlur blur = new GaussianBlur(6);
        line.setEffect(blur);
        line.setOpacity(0);
        line.setTranslateY(rise);
        motion.getKeyFrames().addAll(
                new KeyFrame(Duration.millis(delayMs),
                        new KeyValue(line.opacityProperty(), 0),
                        new KeyValue(line.translateYProperty(), rise),
                        new KeyValue(blur.radiusProperty(), 6)),
                new KeyFrame(Duration.millis(delayMs + 540),
                        new KeyValue(line.opacityProperty(), 1, GLIDE),
                        new KeyValue(line.translateYProperty(), 0, GLIDE),
                        new KeyValue(blur.radiusProperty(), 0, GLIDE),
                        new KeyValue(line.effectProperty(), null, Interpolator.DISCRETE)));
    }

    /** Move only the photo. The small extra crop keeps its edges inside the frame. */
    public static void attachParallax(Region frame, Node photo) {
        if (AppContext.isReduceMotion()) return;
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(frame.widthProperty());
        clip.heightProperty().bind(frame.heightProperty());
        frame.setClip(clip);
        photo.setScaleX(1.026);
        photo.setScaleY(1.026);

        class Drift extends AnimationTimer {
            private double targetX, targetY;
            private long lastPulse;

            void move(double x, double y) {
                targetX = x;
                targetY = y;
                start();
            }

            @Override public void handle(long now) {
                double dx = targetX - photo.getTranslateX();
                double dy = targetY - photo.getTranslateY();
                if (Math.abs(dx) + Math.abs(dy) < 0.1) {
                    photo.setTranslateX(targetX);
                    photo.setTranslateY(targetY);
                    lastPulse = 0;
                    stop();
                    return;
                }
                double dt = lastPulse == 0 ? 1.0 / 60 : (now - lastPulse) / 1e9;
                lastPulse = now;
                double blend = 1 - Math.exp(-9 * dt);
                photo.setTranslateX(photo.getTranslateX() + dx * blend);
                photo.setTranslateY(photo.getTranslateY() + dy * blend);
            }

            void reset() {
                stop();
                lastPulse = 0;
                photo.setTranslateX(0);
                photo.setTranslateY(0);
            }
        }
        Drift drift = new Drift();
        frame.addEventHandler(MouseEvent.MOUSE_MOVED, event -> drift.move(
                (frame.getWidth() / 2 - event.getX()) * 0.024,
                (frame.getHeight() / 2 - event.getY()) * 0.016));
        frame.addEventHandler(MouseEvent.MOUSE_EXITED, e -> drift.move(0, 0));
        frame.layoutBoundsProperty().addListener(obs -> drift.reset());
        frame.sceneProperty().addListener(obs -> drift.reset());
    }

    public static void pop(Node icon) {
        if (AppContext.isReduceMotion()) return;
        new Timeline(
                new KeyFrame(Duration.millis(145),
                        new KeyValue(icon.scaleXProperty(), 1.35, GLIDE),
                        new KeyValue(icon.scaleYProperty(), 1.35, GLIDE)),
                new KeyFrame(Duration.millis(450),
                        new KeyValue(icon.scaleXProperty(), 1, GLIDE),
                        new KeyValue(icon.scaleYProperty(), 1, GLIDE))).play();
    }

    public static void fadeIn(Node node) {
        fadeIn(node, 240);
    }

    public static void fadeIn(Node node, double durationMs) {
        fadeIn(node, durationMs, 0);
    }

    public static void fadeIn(Node node, double durationMs, double delayMs) {
        if (node == null) return;
        if (AppContext.isReduceMotion()) {
            node.setOpacity(1.0);
            node.setTranslateY(0);
            return;
        }
        node.setOpacity(0.0);
        node.setTranslateY(8);

        FadeTransition ft = new FadeTransition(Duration.millis(durationMs), node);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);
        ft.setDelay(Duration.millis(delayMs));
        ft.setInterpolator(GLIDE);

        TranslateTransition tt = new TranslateTransition(Duration.millis(durationMs), node);
        tt.setFromY(8);
        tt.setToY(0);
        tt.setDelay(Duration.millis(delayMs));
        tt.setInterpolator(GLIDE);

        new ParallelTransition(ft, tt).play();
    }

    public static void staggerCards(List<? extends Node> cards) {
        if (cards == null || cards.isEmpty()) return;
        if (AppContext.isReduceMotion()) {
            for (Node n : cards) {
                n.setOpacity(1.0);
                n.setTranslateY(0);
            }
            return;
        }
        int limit = Math.min(8, cards.size());
        for (int i = 0; i < limit; i++) {
            fadeIn(cards.get(i), 320, i * 40.0);
        }
    }

    public static void attachButtonFeedback(ButtonBase btn) {
        if (btn == null || AppContext.isReduceMotion()) return;
        ScaleTransition press = new ScaleTransition(Duration.millis(110), btn);
        press.setFromX(1);
        press.setFromY(1);
        press.setToX(0.975);
        press.setToY(0.975);
        press.setInterpolator(GLIDE);
        btn.armedProperty().addListener((obs, was, armed) -> {
            press.setRate(armed ? 1 : -1);
            press.play();
        });
    }

    public static void attachHoverLift(Node card, Node visualArea) {
        if (card == null || AppContext.isReduceMotion()) return;
        // A separate transform lets the card finish its entrance while the pointer is over it.
        Translate offset = new Translate();
        card.getTransforms().add(offset);
        Duration end = Duration.millis(220);
        Timeline lift = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(offset.yProperty(), 0)),
                new KeyFrame(end, new KeyValue(offset.yProperty(), -4, GLIDE)));
        if (visualArea != null) {
            lift.getKeyFrames().addAll(
                    new KeyFrame(Duration.ZERO, new KeyValue(visualArea.scaleXProperty(), 1),
                            new KeyValue(visualArea.scaleYProperty(), 1)),
                    new KeyFrame(end, new KeyValue(visualArea.scaleXProperty(), 1.025, GLIDE),
                            new KeyValue(visualArea.scaleYProperty(), 1.025, GLIDE)));
        }
        card.hoverProperty().addListener((obs, was, hovered) -> {
            lift.setRate(hovered ? 1 : -1);
            lift.play();
        });
    }

    public static void animateCounter(Label label, int targetValue, String suffix) {
        if (label == null) return;
        if (AppContext.isReduceMotion()) {
            label.setText(targetValue + suffix);
            return;
        }
        IntegerProperty counter = new SimpleIntegerProperty(0);
        counter.addListener((obs, oldVal, newVal) -> label.setText(newVal.intValue() + suffix));
        Timeline tl = new Timeline(
                new KeyFrame(Duration.millis(480), new KeyValue(counter, targetValue, Interpolator.EASE_OUT))
        );
        tl.play();
    }

    public static void animateProgress(ProgressBar bar, double targetProgress) {
        if (bar == null) return;
        if (AppContext.isReduceMotion()) {
            bar.setProgress(targetProgress);
            return;
        }
        bar.setProgress(0);
        Timeline tl = new Timeline(
                new KeyFrame(Duration.millis(500), new KeyValue(bar.progressProperty(), targetProgress, Interpolator.EASE_OUT))
        );
        tl.play();
    }

    public static void slideToastIn(Node toastNode) {
        fadeIn(toastNode, 340);
    }
}
