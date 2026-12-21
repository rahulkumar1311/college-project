package com.rahul.jodaan.controller;

import com.rahul.jodaan.MainApp;
import com.rahul.jodaan.repository.DatabaseManager;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.JodaanLogo;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.util.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Run on a desktop with mvn -Dtest=DesktopUiIT test. No windows are shown. */
class DesktopUiIT {
    private static final String BASE = "/com/rahul/jodaan/";

    @Test
    void desktopFlows(@TempDir Path temp) throws Exception {
        String originalUrl = DatabaseManager.getJdbcUrl();
        DatabaseManager.setJdbcUrl("jdbc:sqlite:" + temp.resolve("preview.db").toAbsolutePath());
        try {
            DatabaseManager.initializeDatabase();
            FutureTask<Scene> task = new FutureTask<>(() -> {
                AppContext.setReduceMotion(true);
                checkScreens(1024, 620);
                checkScreens(1280, 800);
                // Simulate the older installation where several original picks have expired.
                try (var db = DatabaseManager.getConnection(); var sql = db.createStatement()) {
                    sql.executeUpdate("UPDATE opportunities SET deadline = date(deadline, '-7 days') WHERE id <= 16");
                }
                AppContext.auth().loginDemoStudent();
                Scene wide = new Scene(load("MainLayout"), 1920, 1080);
                wide.getStylesheets().add(MainApp.class.getResource(BASE + "css/jodaan.css").toExternalForm());
                checkOpportunityRows(wide);
                wide.setRoot(new StackPane());
                AppContext.auth().logout();
                AppContext.setReduceMotion(false);
                return startMotionChecks();
            });
            Platform.startup(task);
            Scene animated = task.get(180, TimeUnit.SECONDS);
            // Let real JavaFX pulses drive the transitions without blocking the FX application thread.
            FutureTask<Void> settled = new FutureTask<>(() -> {
                checkSettledMotion(animated);
                return null;
            });
            Platform.runLater(() -> {
                PauseTransition wait = new PauseTransition(Duration.millis(750));
                wait.setOnFinished(e -> settled.run());
                wait.play();
            });
            settled.get(30, TimeUnit.SECONDS);
        } finally {
            AppContext.auth().logout();
            AppContext.setReduceMotion(false);
            Platform.exit();
            DatabaseManager.setJdbcUrl(originalUrl);
        }
    }

    private void checkScreens(int width, int height) throws Exception {
        Scene scene = new Scene(new StackPane(), width, height);
        // Exercise the real sign-in buttons without writing the workstation's remembered account.
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource(BASE + "view/Login.fxml"));
        loader.setControllerFactory(type -> new LoginController(user -> {
            assertSame(user, AppContext.auth().getCurrentUser());
            try {
                scene.setRoot(load("MainLayout"));
            } catch (IOException ex) {
                throw new AssertionError(ex);
            }
        }));
        Parent login = loader.load();
        scene.setRoot(login);
        scene.getStylesheets().add(MainApp.class.getResource(BASE + "css/jodaan.css").toExternalForm());
        // Keep the workstation's remembered account out of generated screenshots.
        login.applyCss();
        login.layout();
        login.lookup("#rememberedChipBox").setVisible(false);
        preview(scene, "Login");
        assertNull(login.lookup(".opening-cover"));
        assertNull(login.lookup("#campusHeadline").getEffect());
        assertEquals(1, login.lookup("#campusHeadline").getOpacity());
        assertEquals(0, login.lookup("#campusCopy").getTranslateY());
        Button studentDemo = (Button) login.lookup("#studentDemoBtn");
        Button mentorDemo = (Button) login.lookup("#mentorDemoBtn");
        Node demoBar = login.lookup("#demoBar");
        assertTrue(demoBar.isVisible());
        assertTrue(studentDemo.getBoundsInParent().getMaxX() < mentorDemo.getBoundsInParent().getMinX());
        assertTrue(mentorDemo.getBoundsInParent().getMaxX() <= demoBar.getLayoutBounds().getWidth());
        demoBar.setVisible(false);
        mentorDemo.fire();
        assertNull(AppContext.auth().getCurrentUser());
        demoBar.setVisible(true);
        TextField password = (TextField) login.lookup("#passwordField");
        password.setText("example");
        ((Button) login.lookup("#togglePassBtn")).fire();
        assertTrue(login.lookup("#passwordVisibleField").isVisible());
        assertEquals("example", ((TextField) login.lookup("#passwordVisibleField")).getText());
        ((Button) login.lookup("#loginBtn")).fire();
        assertTrue(login.lookup("#statusLabel").isVisible());
        assertNull(AppContext.auth().getCurrentUser());

        if (width == 1024) {
            ((TextField) login.lookup("#emailField")).setText("22105126001");
            password.setText("demo123");
            ((Button) login.lookup("#loginBtn")).fire();
        } else {
            studentDemo.fire();
        }
        assertEquals("STUDENT", AppContext.auth().getCurrentUser().getRole());
        Parent root = scene.getRoot();
        MainController shell = MainController.getInstance();
        preview(scene, "Dashboard");
        checkOpportunityRows(scene);
        assertMarkerAt(scene, "#navDashboard");
        assertFalse(root.lookup("#playbackControl").isVisible());
        assertTrue(root.lookup("#avatarButton").localToScene(root.lookup("#avatarButton").getBoundsInLocal()).getMaxX() <= width);
        assertFalse(((MenuButton) root.lookup("#moreMenuBtn")).getItems().stream()
                .anyMatch(item -> "adminItem".equals(item.getId()) && item.isVisible()));
        shell.showAdmin();
        assertNotNull(root.lookup("#dashboardRoot"));
        var first = ((Label) root.lookup("#heroOppTitle")).getText();
        ((Button) root.lookup("#heroNextBtn")).fire();
        assertNotEquals(first, ((Label) root.lookup("#heroOppTitle")).getText());
        assertEquals(1, ((StackPane) root.lookup("#heroArtworkLayer")).getChildren().size());
        assertEquals(1, root.lookup("#heroText").getOpacity());
        assertEquals(0, root.lookup("#heroText").getTranslateX());
        assertNull(root.lookup("#heroHeading").getEffect());
        assertEquals(0, root.lookup("#heroInfo").getTranslateY());
        ((Button) root.lookup("#heroPrevBtn")).fire();
        assertEquals(first, ((Label) root.lookup("#heroOppTitle")).getText());
        Button save = (Button) root.lookup("#heroSaveBtn");
        if (width == 1024) {
            assertFalse(save.isDisabled());
            save.fire();
            assertTrue(root.lookup("#toastLayer").isVisible());
            assertEquals(1, save.getGraphic().getScaleX());
        }
        assertEquals("Saved", save.getText());
        assertTrue(save.isDisabled());
        ((Button) root.lookup("#searchButton")).fire();
        assertFalse(root.lookup("#toastLayer").isVisible());
        preview(scene, "Opportunities");
        assertMarkerAt(scene, "#navOpportunities");
        CheckBox expired = (CheckBox) root.lookup("#hideExpiredCheck");
        assertEquals(17, expired.lookup(".mark").getTranslateX());
        expired.fire();
        root.applyCss();
        assertEquals(0, expired.lookup(".mark").getTranslateX());
        expired.fire();
        TextField search = (TextField) root.lookup("#searchField");
        search.setText("unlikely-to-find-this-123456");
        assertTrue(root.lookup("#emptyState").isVisible());
        search.clear();
        assertFalse(root.lookup("#emptyState").isVisible());
        shell.showMentorTeam();
        preview(scene, "Mentors");
        assertFalse(root.lookup("#manageSlotsButton").isVisible());
        assertTrue(root.lookup("#myBookingsButton").isVisible());
        shell.showProfile();
        preview(scene, "Profile");
        shell.showResources();
        preview(scene, "Resources");
        shell.showPortfolio();
        preview(scene, "Portfolio");
        shell.showScamShield();
        preview(scene, "ScamShield");
        TextArea offer = (TextArea) root.lookup("#messageArea");
        offer.setText("Pay a security deposit and share your OTP.");
        ((Button) root.lookup("#checkRiskBtn")).fire();
        assertTrue(((Label) root.lookup("#riskLevelBadge")).getText().contains("HIGH"));
        offer.clear();
        assertEquals("READY", ((Label) root.lookup("#riskLevelBadge")).getText());
        assertEquals(0, ((ProgressBar) root.lookup("#riskProgressBar")).getProgress());
        shell.showSources();
        preview(scene, "Sources");
        assertFalse(root.lookup("#publishingActions").isVisible());

        AppContext.auth().logout();
        scene.setRoot(login);
        mentorDemo.fire();
        assertEquals("MENTOR", AppContext.auth().getCurrentUser().getRole());
        assertEquals("aditya.alumni@bcebhagalpur.ac.in", AppContext.auth().getCurrentUser().getEmail());
        preview(scene, "MentorProfile");
        assertMarkerAt(scene, "#avatarButton");
        MainController.getInstance().showMentorTeam();
        preview(scene, "MentorSessions");
        assertTrue(scene.lookup("#manageSlotsButton").isVisible());
        assertFalse(scene.lookup("#myBookingsButton").isVisible());
        AppContext.auth().loginDemoAdmin();
        scene.setRoot(load("MainLayout"));
        preview(scene, "Admin");
        assertNotNull(scene.lookup("#adminScroll"));
        MainController.getInstance().showSources();
        preview(scene, "AdminSources");
        assertTrue(scene.lookup("#publishingActions").isVisible());
        scene.setRoot(new StackPane());
        AppContext.auth().logout();
    }

    private void checkOpportunityRows(Scene scene) throws IOException {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        var rows = (VBox) scene.lookup("#rowsContainer");
        int categories = 0;
        for (Node row : rows.getChildren()) {
            if (row.lookup(".listing-card") == null) continue;
            var scroller = (ScrollPane) row.lookup(".scroll-pane");
            var track = (HBox) scroller.getContent();
            var cards = track.getChildren();
            assertTrue(cards.size() >= 4);
            double width = scroller.getViewportBounds().getWidth();
            double right = 0;
            int visible = 0;
            for (Node card : cards) {
                var image = (ImageView) card.lookup(".image-view");
                assertNotNull(image.getImage());
                assertFalse(image.getImage().isError());
                assertTrue(image.getFitWidth() >= 270 && image.getFitHeight() > 100);
                // Bounds in parent also include the shadow of the next off-screen card.
                if (card.getLayoutX() < width) {
                    right = card.getLayoutX() + card.getLayoutBounds().getWidth();
                    visible++;
                }
            }
            assertTrue(visible >= (scene.getWidth() >= 1280 ? 4 : 3));
            assertEquals(width, right, 9, "The last visible card must reach the right edge");
            if (visible < cards.size()) {
                var arrows = row.lookupAll(".carousel-arrow-btn");
                var next = (Button) arrows.stream().filter(n -> n.getAccessibleText().startsWith("Next ")).findFirst().orElseThrow();
                var previous = (Button) arrows.stream().filter(n -> n.getAccessibleText().startsWith("Previous ")).findFirst().orElseThrow();
                next.fire();
                assertTrue(scroller.getHvalue() > 0);
                previous.fire();
                assertEquals(0, scroller.getHvalue(), 0.001);
            }
            categories++;
        }
        assertEquals(8, categories);
        if (Boolean.getBoolean("jodaan.preview")) {
            // Frame the first three category rows independently of the vertical scroll position.
            var params = new SnapshotParameters();
            params.setFill(Color.web("#F4E9CF"));
            double first = rows.getChildren().get(1).getLayoutY();
            double last = rows.getChildren().get(4).getLayoutY();
            params.setViewport(new Rectangle2D(0, rows.getLayoutY() + first - 14,
                    scene.getWidth(), last - first));
            writePreview(rows.snapshot(params, null), "DashboardRows");
        }
    }

    private Scene startMotionChecks() throws IOException {
        // Exercise the opening in a windowless scene and interrupt it just like a quick sign-in.
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource(BASE + "view/Login.fxml"));
        Parent login = loader.load();
        Scene opening = new Scene(login, 1024, 620);
        opening.getStylesheets().add(MainApp.class.getResource(BASE + "css/jodaan.css").toExternalForm());
        login.applyCss();
        login.lookup("#rememberedChipBox").setVisible(false);
        LoginController controller = loader.getController();
        Timeline wipe = controller.playIntro();
        wipe.pause();
        wipe.jumpTo(Duration.millis(350));
        preview(opening, "Opening");
        assertNotNull(login.lookup(".opening-cover"));
        assertFalse(login.lookup("#loginBtn").isDisabled());
        wipe.jumpTo(Duration.millis(850));
        assertTrue(login.lookup("#campusHeadline").getOpacity() > 0);
        assertEquals(0, login.lookup("#campusCopy").getOpacity());
        opening.setRoot(new StackPane());
        assertNull(login.lookup(".opening-cover"));
        assertNull(login.lookup("#campusHeadline").getEffect());
        assertEquals(1, login.lookup("#campusCopy").getOpacity());

        Timeline intro = new Timeline();
        var logo = JodaanLogo.create(38, intro);
        var edge = (Line) logo.getChildren().get(1);
        assertEquals(edge.getStartX(), edge.getEndX());
        intro.play();
        intro.jumpTo(Duration.millis(150));
        assertTrue(edge.getEndX() > edge.getStartX());
        intro.jumpTo(intro.getTotalDuration());
        assertEquals(1, logo.getChildren().getLast().getScaleX());
        intro.stop();

        AppContext.auth().setSessionUser(AppContext.trustGate().loginWithCredentials("22105126001", "demo123"));
        Scene scene = new Scene(load("MainLayout"), 1280, 800);
        scene.getStylesheets().add(MainApp.class.getResource(BASE + "css/jodaan.css").toExternalForm());
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        Button pause = (Button) scene.lookup("#pauseButton");
        assertTrue(scene.lookup("#playbackControl").isVisible());
        pause.fire();
        assertEquals("Resume slideshow", pause.getAccessibleText());
        pause.fire();
        assertEquals("Pause slideshow", pause.getAccessibleText());
        assertTrue(((Circle) scene.lookup("#slideProgress")).getStrokeDashOffset() > 0);

        var layers = (StackPane) scene.lookup("#heroArtworkLayer");
        var text = scene.lookup("#heroText");
        var next = (Button) scene.lookup("#heroNextBtn");
        var prev = (Button) scene.lookup("#heroPrevBtn");
        String first = ((Label) scene.lookup("#heroOppTitle")).getText();
        next.fire();
        assertTrue(text.getTranslateX() > 0);
        assertNotNull(scene.lookup("#heroHeading").getEffect());
        assertEquals(0, scene.lookup("#heroInfo").getOpacity());
        prev.fire();
        assertTrue(text.getTranslateX() < 0);
        assertEquals(first, ((Label) scene.lookup("#heroOppTitle")).getText());
        assertEquals(2, layers.getChildren().size());
        assertTrue(layers.getChildren().getLast().getOpacity() < 1);
        scene.lookup("#heroCarouselContainer").fireEvent(new MouseEvent(MouseEvent.MOUSE_MOVED,
                50, 120, 50, 120, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, false, false, false, null));
        return scene;
    }

    private void checkSettledMotion(Scene scene) throws IOException {
        preview(scene, "DashboardMotion");
        assertEquals(1, scene.lookup("#dashboardRoot").getOpacity());
        var layers = (StackPane) scene.lookup("#heroArtworkLayer");
        var text = scene.lookup("#heroText");
        assertEquals(1, layers.getChildren().size());
        assertEquals(1, layers.getChildren().getFirst().getScaleX());
        assertTrue(layers.getTranslateX() > 0 && layers.getTranslateX() <= layers.getWidth() * 0.012);
        assertNull(scene.lookup("#heroHeading").getEffect());
        assertNull(scene.lookup("#heroInfo").getEffect());
        assertEquals(1, scene.lookup("#heroInfo").getOpacity());
        assertEquals(0, text.getTranslateX());
        assertEquals(1, text.getOpacity());
        ((Button) scene.lookup("#heroNextBtn")).fire();
        MainController.getInstance().showOpportunities();
        assertEquals(1, layers.getChildren().size());
        assertEquals(0, layers.getTranslateX());
        assertEquals(0, text.getTranslateX());
        assertTrue(scene.lookup("#navIndicator").getTranslateX() < 0);
        MainController.getInstance().showMentorTeam();
        var marker = scene.lookup("#navIndicator");
        assertTrue(marker.getTranslateX() < 0);
        scene.setRoot(new StackPane());
        assertEquals(0, marker.getTranslateX());
    }

    private void assertMarkerAt(Scene scene, String selector) {
        Node tab = scene.lookup(selector);
        Node marker = scene.lookup("#navIndicator");
        assertEquals(tab.localToScene(tab.getBoundsInLocal()).getCenterX(),
                marker.localToScene(marker.getBoundsInLocal()).getCenterX(), 0.5);
    }

    private Parent load(String name) throws IOException {
        return FXMLLoader.load(MainApp.class.getResource(BASE + "view/" + name + ".fxml"));
    }

    private void preview(Scene scene, String name) throws IOException {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        if (!Boolean.getBoolean("jodaan.preview")) return;
        writePreview(scene.snapshot(null), name);
    }

    private void writePreview(WritableImage snap, String name) throws IOException {
        int w = (int) snap.getWidth(), h = (int) snap.getHeight();
        int[] pixels = new int[w * h];
        snap.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, w, h, pixels, 0, w);
        Path output = Files.createDirectories(Path.of("target", "ui-check"));
        ImageIO.write(image, "png", output.resolve(name + w + ".png").toFile());
    }
}
