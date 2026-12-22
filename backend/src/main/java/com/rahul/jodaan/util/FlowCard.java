package com.rahul.jodaan.util;

import javafx.scene.layout.VBox;

/** Measure wrapped content at the card width when a FlowPane requests its unconstrained height. */
public final class FlowCard extends VBox {
    public FlowCard(double spacing) {
        super(spacing);
    }

    @Override
    protected double computePrefHeight(double width) {
        return super.computePrefHeight(width < 0 && getPrefWidth() > 0 ? getPrefWidth() : width);
    }
}
