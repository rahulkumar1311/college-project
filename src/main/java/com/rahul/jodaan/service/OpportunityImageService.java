package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Opportunity;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/**
 * Loads, caches (memory + data/image-cache/), and falls back for opportunity posters and organization logo tiles.
 * Remote image_url / logo_url values are fetched asynchronously without sending API keys or user data.
 */
public class OpportunityImageService {

    private static final Logger LOG = Logger.getLogger(OpportunityImageService.class.getName());
    private static final String PHOTO_BASE = "/com/rahul/jodaan/images/opportunities/";
    private static final String DEMO_BASE = "https://example.edu/demo/";
    private static final int CARD_PHOTO_WIDTH = 640;
    private static final String LOGO_BASE = "/com/rahul/jodaan/images/logos/";
    private static final Path DISK_CACHE_DIR = Paths.get("data", "image-cache");
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 5000;

    private final Map<String, Image> memoryCache = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "jodaan-image-loader");
        t.setDaemon(true);
        return t;
    });

    /** All surfaces use the same photograph, cropped by the view to fit its bounds. */
    public Image getPosterForOpportunity(Opportunity opp) {
        String path = photoPath(opp);
        // Many photos appear at once. Only decode full-size versions for the featured banner.
        return loadLocalOrFallback(path, opp != null ? opp.getType() : "Internship",
                path.startsWith(PHOTO_BASE) ? CARD_PHOTO_WIDTH : 0);
    }

    public Image getPortraitPosterForOpportunity(Opportunity opp) {
        return getPosterForOpportunity(opp);
    }

    public Image getHeroForOpportunity(Opportunity opp) {
        return loadLocalOrFallback(photoPath(opp), opp != null ? opp.getType() : "Internship");
    }

    /** Show the bundled photo immediately while an optional provider poster loads. */
    public void bindPosterImage(ImageView target, Opportunity opp, boolean portrait) {
        if (target != null) bindImage(target, opp, getPosterForOpportunity(opp));
    }

    public void bindHeroImage(ImageView target, Opportunity opp) {
        if (target != null) bindImage(target, opp, getHeroForOpportunity(opp));
    }

    private void bindImage(ImageView target, Opportunity opp, Image local) {
        target.setImage(local);

        if (opp != null && isValidRemoteUrl(opp.getPosterImageUrl())) {
            loadRemoteAsync(opp.getPosterImageUrl(), remoteImg -> {
                target.setImage(remoteImg);
                if (!AppContext.isReduceMotion()) {
                    FadeTransition ft = new FadeTransition(Duration.millis(220), target);
                    ft.setFromValue(0.65);
                    ft.setToValue(1.0);
                    ft.play();
                }
            });
        }
    }

    /**
     * Builds a rounded-square organization logo tile (64x64 or 72x72).
     * Shows permitted logo_image_url / logo_image_path if available, otherwise renders
     * an original gradient tile with bold organization initials.
     */
    public StackPane createLogoTileNode(Opportunity opp, double size) {
        StackPane tile = new StackPane();
        tile.setPrefSize(size, size);
        tile.setMinSize(size, size);
        tile.setMaxSize(size, size);
        Rectangle clip = new Rectangle(size, size);
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        tile.setClip(clip);

        String tileAsset = resolveLogoTileAsset(opp);
        Image bgImg = loadLocalOrFallback(tileAsset, opp != null ? opp.getType() : "Internship");
        ImageView bgView = new ImageView(bgImg);
        bgView.setFitWidth(size);
        bgView.setFitHeight(size);
        bgView.setPreserveRatio(false);
        bgView.setSmooth(true);

        String initials = computeInitials(opp);
        Label initialsLbl = new Label(initials);
        initialsLbl.setStyle("-fx-font-size: " + Math.round(size * 0.34) + "px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");

        tile.getChildren().addAll(bgView, initialsLbl);

        if (opp != null && opp.getLogoImagePath() != null && !opp.getLogoImagePath().isBlank()) {
            Image localLogo = tryLoadSafeLocalFile(opp.getLogoImagePath());
            if (localLogo != null) {
                applyLogoImage(tile, localLogo, size);
            }
        } else if (opp != null && isValidRemoteUrl(opp.getLogoImageUrl())) {
            loadRemoteAsync(opp.getLogoImageUrl(), remoteLogo -> applyLogoImage(tile, remoteLogo, size));
        }

        return tile;
    }

    private void applyLogoImage(StackPane tile, Image logoImg, double size) {
        if (logoImg == null || logoImg.isError()) return;
        ImageView logoView = new ImageView(logoImg);
        logoView.setFitWidth(size - 12);
        logoView.setFitHeight(size - 12);
        logoView.setPreserveRatio(true);
        logoView.setSmooth(true);
        StackPane bg = new StackPane(logoView);
        bg.setPadding(new Insets(6));
        bg.setAlignment(Pos.CENTER);
        bg.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 14;");
        tile.getChildren().setAll(bg);
    }

    public Image loadLocalOrFallback(String resourcePath, String themeHint) {
        return loadLocalOrFallback(resourcePath, themeHint, 0);
    }

    private Image loadLocalOrFallback(String resourcePath, String themeHint, int width) {
        if (resourcePath != null && !resourcePath.isBlank()) {
            Image localFileImg = tryLoadSafeLocalFile(resourcePath);
            if (localFileImg != null) return localFileImg;
        }
        String key = (resourcePath == null ? themeHint : resourcePath) + "#" + width;
        return memoryCache.computeIfAbsent(key, unused -> {
            if (resourcePath != null && resourcePath.startsWith("/")) {
                try (InputStream is = OpportunityImageService.class.getResourceAsStream(resourcePath)) {
                    if (is != null) {
                        Image img = new Image(is, width, 0, true, true);
                        if (!img.isError() && img.getWidth() > 0) {
                            return img;
                        }
                    }
                } catch (Exception e) {
                    LOG.warning("Failed loading local asset " + key + ": " + e.getMessage());
                }
            }
            return createBrightFallback(themeHint);
        });
    }

    /**
     * Loads a remote image asynchronously with disk caching in data/image-cache/.
     * Never sends API keys or user data; falls back safely on error/timeout.
     */
    public CompletableFuture<Image> loadRemoteAsync(String url, java.util.function.Consumer<Image> onSuccessUi) {
        if (!isValidRemoteUrl(url)) {
            return CompletableFuture.completedFuture(null);
        }
        Image cached = memoryCache.get(url);
        if (cached != null && !cached.isError()) {
            if (onSuccessUi != null) runOnFxThread(() -> onSuccessUi.accept(cached));
            return CompletableFuture.completedFuture(cached);
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                byte[] bytes = readFromDiskCache(url);
                if (bytes == null) {
                    bytes = fetchRemoteBytes(url);
                    if (bytes != null && bytes.length > 0) {
                        writeToDiskCache(url, bytes);
                    }
                }
                if (bytes != null && bytes.length > 0) {
                    Image img = new Image(new ByteArrayInputStream(bytes));
                    if (!img.isError() && img.getWidth() > 0) {
                        memoryCache.put(url, img);
                        if (onSuccessUi != null) {
                            runOnFxThread(() -> onSuccessUi.accept(img));
                        }
                        return img;
                    }
                }
            } catch (Exception e) {
                LOG.warning("Remote image fetch failed for " + url + ": " + e.getMessage());
            }
            return null;
        }, executor);
    }

    private void runOnFxThread(Runnable r) {
        try {
            if (Platform.isFxApplicationThread()) r.run();
            else Platform.runLater(r);
        } catch (IllegalStateException ignored) {
            // Toolkit not initialized during unit tests
        }
    }

    private byte[] fetchRemoteBytes(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "JodaanDesktop/1.0");
        int status = conn.getResponseCode();
        if (status < 200 || status >= 300) {
            throw new IOException("HTTP " + status);
        }
        try (InputStream in = conn.getInputStream()) {
            return in.readAllBytes();
        } finally {
            conn.disconnect();
        }
    }

    private byte[] readFromDiskCache(String url) {
        try {
            Path p = DISK_CACHE_DIR.resolve(sha256Hex(url) + ".img");
            if (Files.exists(p)) {
                return Files.readAllBytes(p);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void writeToDiskCache(String url, byte[] data) {
        try {
            Files.createDirectories(DISK_CACHE_DIR);
            Path p = DISK_CACHE_DIR.resolve(sha256Hex(url) + ".img");
            Files.write(p, data);
        } catch (Exception e) {
            LOG.warning("Could not write image cache: " + e.getMessage());
        }
    }

    public String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    public boolean isValidRemoteUrl(String url) {
        if (url == null || url.isBlank()) return false;
        try {
            URI uri = URI.create(url.trim());
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private Image tryLoadSafeLocalFile(String pathStr) {
        if (pathStr == null || pathStr.isBlank() || pathStr.startsWith("/") || pathStr.contains("..")) {
            return null;
        }
        try {
            Path p = Paths.get("data", pathStr).normalize();
            if (p.startsWith(Paths.get("data")) && Files.exists(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    Image img = new Image(in);
                    if (!img.isError() && img.getWidth() > 0) return img;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public String resolvePosterPath(Opportunity opp, boolean hero, boolean portrait) {
        return photoPath(opp);
    }

    static String photoPath(Opportunity opp) {
        if (opp == null) return PHOTO_BASE + "open-learning.jpg";
        if (opp.getImageAssetPath() != null && !opp.getImageAssetPath().isBlank()) {
            return opp.getImageAssetPath();
        }

        // The stable demo URL identifies each listing even after a database reset or a title change.
        String url = opp.getSourceUrl();
        if (!opp.isLive() && url != null && url.startsWith(DEMO_BASE)) {
            String slug = url.substring(DEMO_BASE.length());
            if (slug.matches("[a-z0-9-]+")) {
                String path = PHOTO_BASE + slug + ".jpg";
                if (OpportunityImageService.class.getResource(path) != null) return path;
            }
        }

        // Imported listings can lack an image. Prefer their subject over the broad category.
        String title = opp.getTitle() == null ? "" : opp.getTitle().toLowerCase(Locale.ROOT);
        String type = opp.getType() == null ? "" : opp.getType().toLowerCase(Locale.ROOT);
        return PHOTO_BASE + subject(title, type) + ".jpg";
    }

    private static String subject(String title, String type) {
        if (title.contains("cyber") || title.contains("security")) return "cyber-ideathon";
        if (title.contains("robot")) return "robotics-intern";
        if (title.contains("solar")) return "solar-intern";
        if (title.contains("energy")) return "clean-energy";
        if (title.contains("agri") || title.contains("farm")) return "smart-farming";
        if (title.contains("circuit") || title.contains("electronics")) return "pcb-workshop";
        if (title.contains("cloud") || title.contains("devops")) return "cloud-cohort";
        if (title.contains("analytics") || title.contains("data science")) return "analytics-intern";
        if (title.contains("designer") || title.contains("ui/ux") || title.contains("figma")) return "designathon";
        if (title.contains("backend") || title.contains("java")) return "backend-intern";
        if (title.contains("developer") || title.contains("web") || title.contains("react")) return "fullstack";
        if (title.contains("coding") || title.contains("programming")) return "codesprint";
        return switch (type) {
            case "hackathon" -> "bihar-hackathon";
            case "competition" -> "robotics-arena";
            case "scholarship" -> "aicte-scholarship";
            case "govt scheme" -> "digital-learning";
            case "research" -> "iitp-research";
            case "workshop" -> "genai-bootcamp";
            case "job" -> "coding-tutor";
            default -> "open-learning";
        };
    }

    private String resolveLogoTileAsset(Opportunity opp) {
        String type = opp != null && opp.getType() != null ? opp.getType().toLowerCase(Locale.ROOT) : "";
        if (type.contains("hack")) return LOGO_BASE + "logo-tile-violet.png";
        if (type.contains("intern")) return LOGO_BASE + "logo-tile-teal.png";
        if (type.contains("job")) return LOGO_BASE + "logo-tile-blue.png";
        if (type.contains("scholar") || type.contains("govt")) return LOGO_BASE + "logo-tile-emerald.png";
        if (type.contains("comp")) return LOGO_BASE + "logo-tile-coral.png";
        return LOGO_BASE + "logo-tile-amber.png";
    }

    public String computeInitials(Opportunity opp) {
        if (opp != null && opp.getOrganizationInitials() != null && !opp.getOrganizationInitials().isBlank()) {
            return opp.getOrganizationInitials();
        }
        String org = opp != null ? opp.getOrganization() : "";
        if (org == null || org.isBlank()) return "JD";
        String[] parts = org.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.ROOT);
    }

    private Image createBrightFallback(String hint) {
        int w = 400, h = 225;
        WritableImage img = new WritableImage(w, h);
        PixelWriter pw = img.getPixelWriter();
        String key = hint == null ? "" : hint.toLowerCase(Locale.ROOT);
        Color c1 = key.contains("hack") ? Color.web("#6D28D9")
                : key.contains("scholar") ? Color.web("#059669")
                : key.contains("job") ? Color.web("#1D4ED8")
                : Color.web("#0F766E");
        Color c2 = key.contains("hack") ? Color.web("#0EA5E9")
                : key.contains("scholar") ? Color.web("#F59E0B")
                : key.contains("job") ? Color.web("#F5B544")
                : Color.web("#2563EB");

        for (int y = 0; y < h; y++) {
            double ty = (double) y / h;
            for (int x = 0; x < w; x++) {
                double tx = (double) x / w;
                pw.setColor(x, y, c1.interpolate(c2, 0.5 * tx + 0.5 * ty));
            }
        }
        return img;
    }
}
