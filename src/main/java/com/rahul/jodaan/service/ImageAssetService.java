package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Opportunity;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Loads, caches, and provides local PNG poster assets for opportunities, heroes, and categories.
 * Falls back to a bright generated gradient image if a resource is missing.
 */
public class ImageAssetService {

    private static final Logger LOG = Logger.getLogger(ImageAssetService.class.getName());
    private static final String POSTER_BASE = "/com/rahul/jodaan/images/posters/";

    private final Map<String, Image> cache = new ConcurrentHashMap<>();

    public Image getPosterForOpportunity(Opportunity opp) {
        String path = resolvePosterPath(opp, false);
        return loadOrFallback(path, opp != null ? opp.getType() : "Internship");
    }

    public Image getHeroForOpportunity(Opportunity opp) {
        String path = resolvePosterPath(opp, true);
        return loadOrFallback(path, opp != null ? opp.getType() : "Internship");
    }

    public Image getPosterByName(String fileName) {
        return loadOrFallback(POSTER_BASE + fileName, fileName);
    }

    public String resolvePosterPath(Opportunity opp, boolean hero) {
        return OpportunityImageService.photoPath(opp);
    }

    public Image loadOrFallback(String resourcePath, String themeHint) {
        return cache.computeIfAbsent(resourcePath, key -> {
            try (InputStream is = ImageAssetService.class.getResourceAsStream(key)) {
                if (is != null) {
                    Image img = new Image(is);
                    if (!img.isError() && img.getWidth() > 0) {
                        return img;
                    }
                }
            } catch (Exception e) {
                LOG.warning("Failed loading poster asset " + key + ": " + e.getMessage());
            }
            LOG.warning("Poster asset missing or unreadable, using bright fallback gradient: " + key);
            return createBrightFallback(themeHint);
        });
    }

    private Image createBrightFallback(String hint) {
        int w = 400, h = 225;
        WritableImage img = new WritableImage(w, h);
        PixelWriter pw = img.getPixelWriter();
        Color c1 = Color.web("#0D9488");
        Color c2 = Color.web("#3B82F6");
        if (hint != null && hint.toLowerCase(Locale.ROOT).contains("hack")) {
            c1 = Color.web("#6D28D9");
            c2 = Color.web("#2563EB");
        } else if (hint != null && hint.toLowerCase(Locale.ROOT).contains("scholar")) {
            c1 = Color.web("#059669");
            c2 = Color.web("#F59E0B");
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double t = (x / (double) w + y / (double) h) * 0.5;
                pw.setColor(x, y, c1.interpolate(c2, t));
            }
        }
        return img;
    }
}
