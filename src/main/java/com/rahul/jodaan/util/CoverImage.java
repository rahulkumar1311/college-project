package com.rahul.jodaan.util;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;

/** Center-crops artwork to its allocated area without forcing the parent to the image's native size. */
public final class CoverImage extends Region {
    private final ImageView view = new ImageView();

    public CoverImage() {
        setMouseTransparent(true);
        setMinSize(0, 0);
        view.setManaged(false);
        view.imageProperty().addListener(obs -> requestLayout());
        getChildren().add(view);
    }

    public ImageView imageView() { return view; }
    public void setImage(Image image) { view.setImage(image); }

    @Override
    protected void layoutChildren() {
        Image image = view.getImage();
        if (image == null || getWidth() <= 0 || getHeight() <= 0) return;
        double scale = Math.max(getWidth() / image.getWidth(), getHeight() / image.getHeight());
        double w = getWidth() / scale;
        double h = getHeight() / scale;
        view.setViewport(new Rectangle2D((image.getWidth() - w) / 2, (image.getHeight() - h) / 2, w, h));
        view.setFitWidth(getWidth());
        view.setFitHeight(getHeight());
    }
}
