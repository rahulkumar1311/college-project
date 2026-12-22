package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.ImportBatch;
import com.rahul.jodaan.model.ImportedOpportunity;
import com.rahul.jodaan.model.ModelRunMetrics;
import com.rahul.jodaan.model.OpportunitySource;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.AnimationUtil;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Controller for the Opportunity Sources Registry, CSV/JSON Importer, Deduplication View, and AvsarRank ML Info.
 */
public class OpportunitySourcesController {

    @FXML private ComboBox<String> categoryFilter;
    @FXML private ComboBox<OpportunitySource> importSourceCombo;
    @FXML private Label importSummaryLabel;
    @FXML private Label mlMetricsLabel;
    @FXML private Label mlMatrixLabel;
    @FXML private Label dedupStatsLabel;
    @FXML private VBox importedListBox;
    @FXML private Label registryHeading;
    @FXML private FlowPane sourcesGrid;
    @FXML private VBox batchesBox;
    @FXML private javafx.scene.control.ProgressIndicator syncSpinner;
    @FXML private javafx.scene.control.Button syncAllBtn;
    @FXML private Label liveSyncSummaryLabel;
    @FXML private VBox liveSyncRunsBox;
    @FXML private HBox publishingActions;

    private List<OpportunitySource> allSources;

    @FXML
    public void initialize() {
        allSources = AppContext.sources().findAllSources();
        publishingActions.setVisible(AppContext.auth().isAdmin() && AppContext.auth().getCurrentUser().isActive());
        publishingActions.setManaged(publishingActions.isVisible());
        categoryFilter.getItems().add("All Categories");
        allSources.stream().map(OpportunitySource::getCategory).filter(s -> s != null && !s.isBlank())
                .distinct().sorted().forEach(categoryFilter.getItems()::add);
        categoryFilter.getSelectionModel().selectFirst();
        categoryFilter.setOnAction(e -> renderSources());

        importSourceCombo.getItems().setAll(allSources);
        if (!allSources.isEmpty()) {
            importSourceCombo.getSelectionModel().selectFirst();
        }

        renderMlMetrics();
        renderImportedSnapshots();
        renderSources();
        renderBatches();
        renderLiveSyncRuns();
    }

    private void renderLiveSyncRuns() {
        if (liveSyncRunsBox == null) return;
        liveSyncRunsBox.getChildren().clear();
        for (com.rahul.jodaan.model.SourceSyncRun r : AppContext.liveSync().getRepository().findRecentSyncRuns(8)) {
            Label l = new Label("[" + r.getStatus() + "] " + r.getSourceName()
                    + " • Fetched: " + r.getFetchedCount()
                    + " | Inserted: " + r.getInsertedCount()
                    + " | Updated: " + r.getUpdatedCount()
                    + " | Dupes: " + r.getDuplicateCount()
                    + (r.getErrorMessage() != null && !r.getErrorMessage().isBlank() ? " | Note: " + r.getErrorMessage() : ""));
            l.setWrapText(true);
            l.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + ("SUCCESS".equals(r.getStatus()) ? "-jd-good" : "-jd-warn") + ";");
            liveSyncRunsBox.getChildren().add(l);
        }
    }

    @FXML
    private void handleSyncAllLive() {
        if (syncSpinner != null) syncSpinner.setVisible(true);
        if (syncAllBtn != null) syncAllBtn.setDisable(true);
        if (liveSyncSummaryLabel != null) liveSyncSummaryLabel.setText("Syncing permitted sources in background...");

        javafx.concurrent.Task<List<com.rahul.jodaan.model.SourceSyncRun>> task = new javafx.concurrent.Task<>() {
            @Override
            protected List<com.rahul.jodaan.model.SourceSyncRun> call() {
                return AppContext.liveSync().syncAllPermitted(true);
            }
        };
        task.setOnSucceeded(e -> {
            List<com.rahul.jodaan.model.SourceSyncRun> runs = task.getValue();
            int fetched = 0, inserted = 0, dupes = 0, ok = 0;
            for (com.rahul.jodaan.model.SourceSyncRun r : runs) {
                fetched += r.getFetchedCount();
                inserted += r.getInsertedCount();
                dupes += r.getDuplicateCount();
                if ("SUCCESS".equals(r.getStatus())) ok++;
            }
            if (syncSpinner != null) syncSpinner.setVisible(false);
            if (syncAllBtn != null) syncAllBtn.setDisable(false);
            if (liveSyncSummaryLabel != null) {
                liveSyncSummaryLabel.setText("Sync complete (" + ok + "/" + runs.size() + " sources succeeded): Fetched "
                        + fetched + ", Inserted " + inserted + ", Cross-source duplicates merged " + dupes + ".");
            }
            renderLiveSyncRuns();
        });
        task.setOnFailed(e -> {
            if (syncSpinner != null) syncSpinner.setVisible(false);
            if (syncAllBtn != null) syncAllBtn.setDisable(false);
            if (liveSyncSummaryLabel != null) {
                liveSyncSummaryLabel.setText("Sync failed: " + task.getException().getMessage());
            }
        });
        Thread t = new Thread(task, "jodaan-live-sync");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleAddCompanyBoard() {
        AppContext.trustGate().requireAdmin(AppContext.auth().getCurrentUser());
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dlg = new javafx.scene.control.Dialog<>();
        dlg.setTitle("Add Company Public ATS Board");
        VBox box = new VBox(8);
        javafx.scene.control.TextField nameF = new javafx.scene.control.TextField();
        nameF.setPromptText("Company Name (e.g. GitLab)");
        javafx.scene.control.ComboBox<String> atsBox = new javafx.scene.control.ComboBox<>();
        atsBox.getItems().addAll("GREENHOUSE", "LEVER", "ASHBY");
        atsBox.setValue("GREENHOUSE");
        javafx.scene.control.TextField tokenF = new javafx.scene.control.TextField();
        tokenF.setPromptText("Public Board Token / Slug");
        javafx.scene.control.TextField urlF = new javafx.scene.control.TextField();
        urlF.setPromptText("Official Careers URL (https://...)");
        box.getChildren().addAll(new Label("Company Name"), nameF, new Label("ATS Type"), atsBox,
                new Label("Board Token/Slug"), tokenF, new Label("Official Careers URL"), urlF);
        dlg.getDialogPane().setContent(box);
        dlg.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dlg.showAndWait().ifPresent(bt -> {
            if (bt == javafx.scene.control.ButtonType.OK && !nameF.getText().isBlank() && !tokenF.getText().isBlank()) {
                AppContext.liveSync().getRepository().addCompanyWatchlist(
                        nameF.getText(), atsBox.getValue(), tokenF.getText(), urlF.getText(), "Engineering, Internship");
                if (liveSyncSummaryLabel != null) liveSyncSummaryLabel.setText("Added " + nameF.getText() + " to Company ATS Watchlist.");
            }
        });
    }

    @FXML
    private void handleAddPermittedFeed() {
        AppContext.trustGate().requireAdmin(AppContext.auth().getCurrentUser());
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dlg = new javafx.scene.control.Dialog<>();
        dlg.setTitle("Add Permitted RSS/JSON Feed");
        VBox box = new VBox(8);
        javafx.scene.control.TextField nameF = new javafx.scene.control.TextField();
        nameF.setPromptText("Feed Name");
        javafx.scene.control.TextField urlF = new javafx.scene.control.TextField();
        urlF.setPromptText("Feed URL (https://...)");
        javafx.scene.control.ComboBox<String> fmtBox = new javafx.scene.control.ComboBox<>();
        fmtBox.getItems().addAll("RSS", "JSON");
        fmtBox.setValue("RSS");
        javafx.scene.control.TextField attrF = new javafx.scene.control.TextField();
        attrF.setPromptText("Required Attribution Text");
        javafx.scene.control.CheckBox rightsCheck = new javafx.scene.control.CheckBox("I confirm this feed permits automated aggregation & attribution.");
        box.getChildren().addAll(new Label("Feed Name"), nameF, new Label("Feed URL"), urlF,
                new Label("Format"), fmtBox, new Label("Attribution"), attrF, rightsCheck);
        dlg.getDialogPane().setContent(box);
        dlg.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dlg.showAndWait().ifPresent(bt -> {
            if (bt == javafx.scene.control.ButtonType.OK) {
                if (!rightsCheck.isSelected() || nameF.getText().isBlank() || !AppContext.imports().isValidHttpUrl(urlF.getText())) {
                    liveSyncSummaryLabel.setText("Enter a feed name and web address, then confirm permission to use the feed.");
                    return;
                }
                com.rahul.jodaan.model.PermittedFeed pf = new com.rahul.jodaan.model.PermittedFeed();
                pf.setFeedName(nameF.getText());
                pf.setFeedUrl(urlF.getText().trim());
                pf.setFeedFormat(fmtBox.getValue());
                pf.setOwnerName(nameF.getText());
                pf.setPermissionNote("Admin confirmed rights");
                pf.setAttribution(attrF.getText().isBlank() ? ("via " + nameF.getText()) : attrF.getText());
                AppContext.liveSync().getRepository().addPermittedFeed(pf);
                if (liveSyncSummaryLabel != null) liveSyncSummaryLabel.setText("Added permitted feed: " + nameF.getText());
            }
        });
    }

    @FXML
    private void handleManualListingSubmit() {
        AppContext.trustGate().requireAdmin(AppContext.auth().getCurrentUser());
        javafx.scene.control.Dialog<javafx.scene.control.ButtonType> dlg = new javafx.scene.control.Dialog<>();
        dlg.setTitle("Submit / Paste Opportunity Listing");
        VBox box = new VBox(8);
        javafx.scene.control.TextField titleF = new javafx.scene.control.TextField();
        titleF.setPromptText("Opportunity Title");
        javafx.scene.control.TextField orgF = new javafx.scene.control.TextField();
        orgF.setPromptText("Organization Name");
        javafx.scene.control.ComboBox<String> typeBox = new javafx.scene.control.ComboBox<>();
        typeBox.getItems().addAll("Internship", "Job", "Hackathon", "Competition", "Scholarship", "Workshop");
        typeBox.setValue("Internship");
        javafx.scene.control.TextField urlF = new javafx.scene.control.TextField();
        urlF.setPromptText("Official Source URL (https://...)");
        javafx.scene.control.TextField dlF = new javafx.scene.control.TextField(java.time.LocalDate.now().plusDays(14).toString());
        javafx.scene.control.TextArea descF = new javafx.scene.control.TextArea();
        descF.setPromptText("Paste opportunity description / eligibility details...");
        descF.setPrefRowCount(3);
        javafx.scene.control.CheckBox rightsCheck = new javafx.scene.control.CheckBox("I confirm rights to share this listing with attribution.");
        box.getChildren().addAll(new Label("Title"), titleF, new Label("Organization"), orgF,
                new Label("Type"), typeBox, new Label("Source URL"), urlF,
                new Label("Deadline (yyyy-MM-dd)"), dlF, new Label("Description"), descF, rightsCheck);
        dlg.getDialogPane().setContent(box);
        dlg.getDialogPane().getButtonTypes().addAll(javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        dlg.showAndWait().ifPresent(bt -> {
            if (bt == javafx.scene.control.ButtonType.OK) {
                try {
                    com.rahul.jodaan.model.Opportunity o = new com.rahul.jodaan.model.Opportunity();
                    o.setTitle(titleF.getText());
                    o.setOrganization(orgF.getText());
                    o.setType(typeBox.getValue());
                    o.setSourceUrl(urlF.getText());
                    o.setApplyUrl(urlF.getText());
                    o.setSourceName("Manual / Organizer Submission");
                    o.setDeadline(dlF.getText());
                    o.setDescription(descF.getText());
                    o.setHinglishSummary(orgF.getText() + " — " + titleF.getText());
                    o.setLocation("Check Source");
                    o.setEligibleBranches("ALL");
                    o.setMinYear(1);
                    o.setMaxYear(4);
                    AppContext.liveSync().submitManualOrOrganizerListing(o, rightsCheck.isSelected());
                    if (liveSyncSummaryLabel != null) liveSyncSummaryLabel.setText("Published manual listing: " + titleF.getText());
                } catch (Exception ex) {
                    if (liveSyncSummaryLabel != null) liveSyncSummaryLabel.setText("Error: " + ex.getMessage());
                }
            }
        });
    }

    private void renderMlMetrics() {
        ModelRunMetrics rf = AppContext.avsarRank().getRandomForestMetrics();
        ModelRunMetrics lr = AppContext.avsarRank().getLogisticRegressionMetrics();

        StringBuilder sb = new StringBuilder();
        sb.append("Dataset: ").append(rf.getDatasetSource()).append("\n");
        sb.append(String.format("Stratified 80/20 Split (Seed 42): %d total (%d train / %d test)\n\n",
                rf.getDatasetSize(), rf.getTrainSize(), rf.getTestSize()));
        sb.append(String.format("Random Forest : Accuracy = %.1f%% | Macro F1 = %.1f%%\n",
                rf.getAccuracy() * 100, rf.getMacroF1() * 100));
        sb.append(String.format("Logistic Reg. : Accuracy = %.1f%% | Macro F1 = %.1f%%\n",
                lr.getAccuracy() * 100, lr.getMacroF1() * 100));
        sb.append("Winner: ").append(rf.getMacroF1() >= lr.getMacroF1() ? "Random Forest" : "Logistic Regression").append("\n\n");

        sb.append("Per-Class (P / R / F1):\n");
        for (Map.Entry<String, double[]> e : rf.getPerClassMetrics().entrySet()) {
            double[] v = e.getValue();
            sb.append(String.format("• %-10s: %.0f%% / %.0f%% / %.0f%%\n",
                    e.getKey(), v[0] * 100, v[1] * 100, v[2] * 100));
        }
        mlMetricsLabel.setText(sb.toString());

        int[][] cm = rf.getConfusionMatrix();
        StringBuilder mx = new StringBuilder();
        mx.append("Confusion Matrix (Actual \\ Pred):\n");
        mx.append("           APPLY  CONSID  SKIP\n");
        String[] labels = {"APPLY_NOW", "CONSIDER ", "SKIP     "};
        for (int r = 0; r < 3; r++) {
            mx.append(String.format("%s   %2d     %2d     %2d\n", labels[r], cm[r][0], cm[r][1], cm[r][2]));
        }
        mx.append("\nTop Feature Importances:\n");
        int count = 0;
        for (Map.Entry<String, Double> e : rf.getFeatureImportances().entrySet()) {
            if (count++ >= 5) break;
            mx.append(String.format("%d. %-20s %.1f%%\n", count, e.getKey(), e.getValue() * 100));
        }
        mlMatrixLabel.setText(mx.toString());
    }

    private void renderSources() {
        String cat = categoryFilter.getValue();
        List<OpportunitySource> filtered = allSources.stream()
                .filter(s -> cat == null || "All Categories".equals(cat) || cat.equalsIgnoreCase(s.getCategory()))
                .collect(Collectors.toList());

        registryHeading.setText("Source directory (" + filtered.size() + ")");
        sourcesGrid.getChildren().clear();

        for (OpportunitySource s : filtered) {
            VBox card = new VBox(8);
            card.getStyleClass().add("card");
            card.prefWidthProperty().bind(sourcesGrid.widthProperty().subtract(34).divide(3));
            card.setMinWidth(0);
            card.setStyle("-fx-padding: 16;");

            HBox top = new HBox(8);
            top.setAlignment(Pos.CENTER_LEFT);
            Label wordmark = new Label(s.getName());
            wordmark.setWrapText(true);
            wordmark.setStyle("-fx-font-weight: bold; -fx-font-size: 15.5px; -fx-text-fill: -jd-cocoa;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label trust = new Label(s.getTrustLevel());
            trust.setMinWidth(Region.USE_PREF_SIZE);
            trust.getStyleClass().add("High".equalsIgnoreCase(s.getTrustLevel()) ? "badge-success" : "badge-warning");
            top.getChildren().addAll(wordmark, sp, trust);

            Label meta = new Label(s.getCategory() + " • " + s.getAccessMethod());
            meta.setWrapText(true);
            meta.setStyle("-fx-font-size: 12px; -fx-font-weight: 600; -fx-text-fill: -jd-good;");

            String connStatus = AppContext.sourceAuth().getConnectionStatus(s.getName(), s.getAccessMethod());
            Label statusBadge = new Label("Status: " + connStatus);
            statusBadge.getStyleClass().add("Connected".equals(connStatus)
                    ? "badge-success" : ("API key not configured".equals(connStatus) ? "badge-warning" : "badge-neutral"));

            Label bestFor = new Label("Best for: " + s.getBestFor());
            bestFor.setWrapText(true);
            bestFor.setStyle("-fx-font-size: 12.5px; -fx-text-fill: -jd-muted;");

            Label notes = new Label(s.getNotes());
            notes.setWrapText(true);
            notes.setStyle("-fx-font-size: 12px;");

            String lastImp = s.getLastImportedAt() == null ? "Never" : s.getLastImportedAt();
            Label stats = new Label("Imported: " + s.getImportedCount() + " | Last: " + lastImp);
            stats.setStyle("-fx-font-size: 11.5px; -fx-text-fill: -jd-muted;");

            HBox actions = new HBox(8);
            Button openSite = new Button("Visit website");
            openSite.getStyleClass().add("compact-secondary-button");
            openSite.setOnAction(e -> openOfficialWebsite(s.getOfficialUrl()));

            Button copyUrl = new Button("Copy URL");
            copyUrl.getStyleClass().add("compact-secondary-button");
            copyUrl.setOnAction(e -> {
                ClipboardContent content = new ClipboardContent();
                content.putString(s.getOfficialUrl());
                Clipboard.getSystemClipboard().setContent(content);
                if (MainController.getInstance() != null) {
                    MainController.getInstance().showToast("Copied " + s.getOfficialUrl());
                }
            });
            actions.getChildren().addAll(openSite, copyUrl);

            card.getChildren().addAll(top, meta, statusBadge, bestFor, notes, stats, actions);
            AnimationUtil.attachHoverLift(card, null);
            sourcesGrid.getChildren().add(card);
        }
    }

    private void renderImportedSnapshots() {
        List<ImportedOpportunity> all = AppContext.sources().findAllImportedOpportunities();
        List<ImportedOpportunity> primaries = all.stream().filter(ImportedOpportunity::isPrimary).collect(Collectors.toList());
        long dupCount = all.stream().filter(i -> !i.isPrimary()).count();

        dedupStatsLabel.setText(primaries.size() + " unique • " + dupCount + " duplicates merged");
        importedListBox.getChildren().clear();

        for (ImportedOpportunity io : primaries) {
            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("soft-box");
            row.setStyle("-fx-padding: 12 16;");

            VBox info = new VBox(3);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label title = new Label(io.getTitle() + " (" + io.getType() + ")");
            title.setWrapText(true);
            title.setStyle("-fx-font-weight: 600; -fx-font-size: 14px; -fx-text-fill: -jd-cocoa;");
            Label meta = new Label(io.getOrganization() + " • Deadline: " + io.getDeadline()
                    + " • Primary: " + io.getSourceName());
            meta.setWrapText(true);
            meta.getStyleClass().add("muted-text");
            info.getChildren().addAll(title, meta);

            String also = io.getAlsoFoundOn();
            if (also != null && also.contains(",")) {
                Label dupBadge = new Label("Also found on: " + also);
                dupBadge.getStyleClass().add("badge-success");
                dupBadge.setMinWidth(Region.USE_PREF_SIZE);
                row.getChildren().addAll(info, dupBadge);
            } else {
                Label srcBadge = new Label("Sample: " + io.getSourceName());
                srcBadge.getStyleClass().add("badge-neutral");
                srcBadge.setMinWidth(Region.USE_PREF_SIZE);
                row.getChildren().addAll(info, srcBadge);
            }
            importedListBox.getChildren().add(row);
        }
    }

    private void renderBatches() {
        batchesBox.getChildren().clear();
        List<ImportBatch> batches = AppContext.sources().findRecentBatches();
        if (batches.isEmpty()) {
            HBox empty = new HBox(12);
            empty.setAlignment(Pos.CENTER_LEFT);
            empty.getStyleClass().add("soft-box");
            empty.setStyle("-fx-padding: 12 16;");

            VBox copy = new VBox(2);
            HBox.setHgrow(copy, Priority.ALWAYS);
            Label t = new Label("No CSV or JSON imports recorded yet.");
            t.setStyle("-fx-font-weight: 600; -fx-font-size: 13.5px; -fx-text-fill: -jd-cocoa;");
            Label s = new Label("Import a local CSV/JSON file to track total, imported, duplicate, and rejected listings here.");
            s.setWrapText(true);
            s.getStyleClass().add("muted-text");
            copy.getChildren().addAll(t, s);

            Button csvBtn = new Button("Import CSV");
            csvBtn.getStyleClass().add("compact-secondary-button");
            csvBtn.setMinWidth(Region.USE_PREF_SIZE);
            csvBtn.setOnAction(e -> handleImportCsv());

            Button jsonBtn = new Button("Import JSON");
            jsonBtn.getStyleClass().add("compact-secondary-button");
            jsonBtn.setMinWidth(Region.USE_PREF_SIZE);
            jsonBtn.setOnAction(e -> handleImportJson());

            empty.getChildren().addAll(copy, csvBtn, jsonBtn);
            batchesBox.getChildren().add(empty);
            return;
        }
        for (ImportBatch b : batches) {
            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("soft-box");
            row.setStyle("-fx-padding: 10 14;");

            VBox info = new VBox(2);
            HBox.setHgrow(info, Priority.ALWAYS);
            Label title = new Label(b.getFileName() + " (" + b.getSourceName() + ")");
            title.setWrapText(true);
            title.setStyle("-fx-font-weight: 600; -fx-font-size: 13.5px; -fx-text-fill: -jd-cocoa;");
            Label meta = new Label(String.format("%s  •  Total: %d  •  Duplicates: %d  •  Rejected: %d",
                    b.getImportedAt(), b.getTotalRows(), b.getDuplicateRows(), b.getRejectedRows()));
            meta.setWrapText(true);
            meta.getStyleClass().add("muted-text");
            info.getChildren().addAll(title, meta);

            Label badge = new Label("Imported: " + b.getImportedRows());
            badge.getStyleClass().add(b.getImportedRows() > 0 ? "badge-success" : "badge-neutral");
            badge.setMinWidth(Region.USE_PREF_SIZE);

            row.getChildren().addAll(info, badge);
            batchesBox.getChildren().add(row);
        }
    }

    @FXML
    private void handleImportCsv() {
        importFile("CSV", "*.csv");
    }

    @FXML
    private void handleImportJson() {
        importFile("JSON", "*.json");
    }

    private void importFile(String format, String ext) {
        OpportunitySource src = importSourceCombo.getValue();
        if (src == null) return;

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select " + format + " Opportunity File");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(format + " Files", ext));
        File file = chooser.showOpenDialog(sourcesGrid.getScene().getWindow());
        if (file == null) return;

        try {
            ImportBatch batch = "CSV".equals(format)
                    ? AppContext.imports().importFromCsv(file.toPath(), src.getId())
                    : AppContext.imports().importFromJson(file.toPath(), src.getId());

            importSummaryLabel.setText(String.format(
                    "Import complete (%s -> %s): Total %d | Imported %d | Duplicates %d | Rejected %d",
                    batch.getFileName(), src.getName(), batch.getTotalRows(),
                    batch.getImportedRows(), batch.getDuplicateRows(), batch.getRejectedRows()));
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("Imported " + batch.getImportedRows() + " listings from " + format);
            }
            allSources = AppContext.sources().findAllSources();
            renderImportedSnapshots();
            renderSources();
            renderBatches();
        } catch (Exception e) {
            importSummaryLabel.setText("Import failed: " + e.getMessage());
        }
    }

    @FXML
    private void handleExportTemplates() {
        try {
            AppContext.imports().exportSampleTemplates(Paths.get("data/templates"));
            importSummaryLabel.setText("Saved sample_import.csv and sample_import.json to data/templates/");
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("Sample templates saved to data/templates/");
            }
        } catch (Exception e) {
            importSummaryLabel.setText("Could not save templates: " + e.getMessage());
        }
    }

    private void openOfficialWebsite(String url) {
        if (url == null || url.isBlank()) return;
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(new java.net.URI(url));
                return;
            }
        } catch (Exception ignored) {
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(url);
        Clipboard.getSystemClipboard().setContent(content);
        if (MainController.getInstance() != null) {
            MainController.getInstance().showToast("Copied official URL: " + url);
        }
    }
}
