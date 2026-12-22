package com.rahul.jodaan.util;

import com.rahul.jodaan.service.AppContext;
import javafx.animation.AnimationTimer;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Reusable infinite horizontal college marquee for the 38 BEU government engineering colleges.
 * Uses two identical college sets inside a clipped track for seamless looping at ~40 px/s.
 */
public class CollegeMarquee extends StackPane {

    private static final String HIGHLIGHT_COLLEGE = "Government Engineering College, Jamui";
    private static final double SPEED_PX_PER_SEC = 40.0;

    private final HBox track = new HBox(0);
    private final HBox firstSet = new HBox(18);
    private final HBox secondSet = new HBox(18);

    private AnimationTimer timer;
    private boolean hovered = false;
    private double offset = 0.0;
    private long lastNanos = 0L;

    public CollegeMarquee(Consumer<String> onCollegeClick) {
        setPrefHeight(54);
        setMinHeight(54);
        setMaxHeight(54);
        setStyle("-fx-background-color: -jd-cream; -fx-border-color: -jd-line; -fx-border-width: 1 0 1 0;");

        List<String> colleges = loadColleges();
        populateSet(firstSet, colleges, onCollegeClick);
        populateSet(secondSet, colleges, onCollegeClick);

        firstSet.setAlignment(Pos.CENTER_LEFT);
        secondSet.setAlignment(Pos.CENTER_LEFT);
        firstSet.setStyle("-fx-padding: 0 18 0 0;");
        secondSet.setStyle("-fx-padding: 0 18 0 0;");

        track.setAlignment(Pos.CENTER_LEFT);
        track.getChildren().addAll(firstSet, secondSet);

        Pane clipPane = new Pane(track);
        clipPane.setMinHeight(56);
        clipPane.setPrefHeight(56);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(clipPane.widthProperty());
        clip.heightProperty().bind(clipPane.heightProperty());
        clipPane.setClip(clip);

        // Center track vertically inside clipPane
        track.layoutYProperty().bind(clipPane.heightProperty().subtract(track.heightProperty()).divide(2));

        // Left & right soft fade-out masks
        Region leftFade = new Region();
        leftFade.setPrefWidth(64);
        leftFade.setMaxWidth(64);
        leftFade.setMouseTransparent(true);
        leftFade.setStyle("-fx-background-color: linear-gradient(to right, -jd-cream, transparent);");
        StackPane.setAlignment(leftFade, Pos.CENTER_LEFT);

        Region rightFade = new Region();
        rightFade.setPrefWidth(64);
        rightFade.setMaxWidth(64);
        rightFade.setMouseTransparent(true);
        rightFade.setStyle("-fx-background-color: linear-gradient(to left, -jd-cream, transparent);");
        StackPane.setAlignment(rightFade, Pos.CENTER_RIGHT);

        getChildren().addAll(clipPane, leftFade, rightFade);

        setOnMouseEntered(e -> hovered = true);
        setOnMouseExited(e -> {
            hovered = false;
            lastNanos = 0L;
        });

        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) {
                stop();
            } else {
                start();
            }
        });

    }

    public static List<String> loadColleges() {
        List<String> list = new ArrayList<>();
        try (InputStream is = CollegeMarquee.class.getResourceAsStream("/com/rahul/jodaan/data/beu_colleges.txt")) {
            if (is != null) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (!line.trim().isEmpty()) {
                            list.add(line.trim());
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (list.isEmpty()) {
            list.add("Bhagalpur College of Engineering");
            list.add("Muzaffarpur Institute of Technology");
            list.add("Gaya College of Engineering");
            list.add(HIGHLIGHT_COLLEGE);
        }
        return list;
    }

    private void populateSet(HBox container, List<String> colleges, Consumer<String> onCollegeClick) {
        for (String name : colleges) {
            boolean isHighlight = HIGHLIGHT_COLLEGE.equalsIgnoreCase(name);
            Label lbl = new Label(name);
            lbl.setMinWidth(Region.USE_PREF_SIZE);
            if (isHighlight) {
                lbl.setStyle("-fx-font-size: 15.5px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa; -fx-cursor: hand;");
            } else {
                lbl.setStyle("-fx-font-size: 15.5px; -fx-font-weight: 600; -fx-text-fill: -jd-muted; -fx-cursor: hand;");
            }
            if (onCollegeClick != null) {
                lbl.setOnMouseClicked(e -> onCollegeClick.accept(name));
            }

            Label sep = new Label("◆");
            sep.setMinWidth(Region.USE_PREF_SIZE);
            sep.setStyle("-fx-font-size: 9px; -fx-text-fill: -jd-warn;");

            container.getChildren().addAll(lbl, sep);
        }
    }

    public void start() {
        if (timer != null || AppContext.isReduceMotion()) return;
        lastNanos = 0L;
        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (AppContext.isReduceMotion()) {
                    offset = 0.0;
                    track.setTranslateX(0.0);
                    lastNanos = 0L;
                    return;
                }
                if (hovered || !isVisible()) {
                    lastNanos = now;
                    return;
                }
                if (lastNanos == 0L) {
                    lastNanos = now;
                    return;
                }
                double dt = (now - lastNanos) / 1_000_000_000.0;
                lastNanos = now;
                // Clamp delta to avoid large jumps after window focus changes
                dt = Math.min(dt, 0.05);

                double singleWidth = firstSet.getWidth();
                if (singleWidth <= 0) return;

                offset -= SPEED_PX_PER_SEC * dt;
                if (offset <= -singleWidth) {
                    offset += singleWidth;
                }
                track.setTranslateX(offset);
            }
        };
        timer.start();
    }

    public void stop() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
        lastNanos = 0L;
    }
}
