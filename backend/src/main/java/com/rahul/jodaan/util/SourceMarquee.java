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

import java.util.List;

/**
 * Infinite scrolling text-wordmark strip of trusted opportunity source platforms.
 * No external logos or images are used.
 */
public class SourceMarquee extends StackPane {

    private static final List<String> PLATFORMS = List.of(
            "Unstop", "Devpost", "Devfolio", "HackerEarth", "HackerRank", "MLH", "Kaggle",
            "Internshala", "AICTE Internship", "PM Internship", "Wellfound", "LinkedIn Jobs",
            "Naukri Campus", "Indeed India", "Foundit", "Cutshort", "Instahyre",
            "National Career Service", "National Scholarship Portal", "MyGov", "Bihar Govt Schemes"
    );

    private static final double SPEED_PX_PER_SEC = 34.0;

    private final HBox track = new HBox(0);
    private final HBox firstSet = new HBox(16);
    private final HBox secondSet = new HBox(16);

    private AnimationTimer timer;
    private boolean hovered = false;
    private double offset = 0.0;
    private long lastNanos = 0L;

    public SourceMarquee() {
        setPrefHeight(40);
        setMinHeight(40);
        setMaxHeight(40);
        setStyle("-fx-background-color: #050A12;");

        populate(firstSet);
        populate(secondSet);

        firstSet.setAlignment(Pos.CENTER_LEFT);
        secondSet.setAlignment(Pos.CENTER_LEFT);
        firstSet.setStyle("-fx-padding: 0 16 0 0;");
        secondSet.setStyle("-fx-padding: 0 16 0 0;");

        track.setAlignment(Pos.CENTER_LEFT);
        track.getChildren().addAll(firstSet, secondSet);

        Pane clipPane = new Pane(track);
        clipPane.setMinHeight(40);
        clipPane.setPrefHeight(40);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(clipPane.widthProperty());
        clip.heightProperty().bind(clipPane.heightProperty());
        clipPane.setClip(clip);
        track.layoutYProperty().bind(clipPane.heightProperty().subtract(track.heightProperty()).divide(2));

        Region leftFade = new Region();
        leftFade.setPrefWidth(52);
        leftFade.setMaxWidth(52);
        leftFade.setMouseTransparent(true);
        leftFade.setStyle("-fx-background-color: linear-gradient(to right, #050A12, rgba(5,10,18,0));");
        StackPane.setAlignment(leftFade, Pos.CENTER_LEFT);

        Region rightFade = new Region();
        rightFade.setPrefWidth(52);
        rightFade.setMaxWidth(52);
        rightFade.setMouseTransparent(true);
        rightFade.setStyle("-fx-background-color: linear-gradient(to left, #050A12, rgba(5,10,18,0));");
        StackPane.setAlignment(rightFade, Pos.CENTER_RIGHT);

        getChildren().addAll(clipPane, leftFade, rightFade);

        setOnMouseEntered(e -> hovered = true);
        setOnMouseExited(e -> {
            hovered = false;
            lastNanos = 0L;
        });
        sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene == null) stop();
            else start();
        });
        start();
    }

    private void populate(HBox box) {
        for (String name : PLATFORMS) {
            Label lbl = new Label(name);
            lbl.setMinWidth(Region.USE_PREF_SIZE);
            lbl.setStyle("-fx-font-size: 13px; -fx-font-weight: 600; -fx-text-fill: #7E8A9A;");
            Label dot = new Label("•");
            dot.setMinWidth(Region.USE_PREF_SIZE);
            dot.setStyle("-fx-font-size: 11px; -fx-text-fill: rgba(255,255,255,0.20);");
            box.getChildren().addAll(lbl, dot);
        }
    }

    public void start() {
        if (timer != null) return;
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
                double dt = Math.min((now - lastNanos) / 1_000_000_000.0, 0.05);
                lastNanos = now;
                double w = firstSet.getWidth();
                if (w <= 0) return;
                offset -= SPEED_PX_PER_SEC * dt;
                if (offset <= -w) offset += w;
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
