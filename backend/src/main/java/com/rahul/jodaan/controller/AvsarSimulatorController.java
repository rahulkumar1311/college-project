package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.LearningMilestone;
import com.rahul.jodaan.model.LearningPlan;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.SimulationResult;
import com.rahul.jodaan.model.SimulationResult.SimulatedOpportunity;
import com.rahul.jodaan.model.SkillCombination;
import com.rahul.jodaan.model.SkillRecommendation;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.AvsarSimulatorService;
import com.rahul.jodaan.util.AnimationUtil;
import com.rahul.jodaan.util.DateFormatter;
import com.rahul.jodaan.util.OpportunityDetailModal;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Interactive Avsar Simulator controller.
 * Runs all simulation calculations off the JavaFX Application Thread via Task
 * and discards stale results when skills or target dates change rapidly.
 */
public class AvsarSimulatorController {

    @FXML private Label loadingLabel;
    @FXML private FlowPane currentSkillsPane;
    @FXML private FlowPane simulatedSkillsPane;
    @FXML private ComboBox<String> skillPickerCombo;
    @FXML private DatePicker targetDatePicker;
    @FXML private FlowPane datePresetsPane;
    @FXML private Label statusNoticeLabel;

    @FXML private Label kpiCurrentMatches;
    @FXML private Label kpiProjectedMatches;
    @FXML private Label kpiAdditionalMatches;
    @FXML private Label kpiPartialHint;
    @FXML private Label kpiRemainingGaps;
    @FXML private Label kpiUnknownHint;

    @FXML private BarChart<Number, String> skillsBarChart;
    @FXML private BarChart<String, Number> compareBarChart;
    @FXML private Canvas coverageRingCanvas;
    @FXML private Label ringCaptionLabel;
    @FXML private VBox combinationsBox;
    @FXML private BarChart<String, Number> deadlineBarChart;

    @FXML private VBox insightsBox;
    @FXML private VBox recommendationsBox;
    @FXML private Label excludedLabel;
    @FXML private VBox opportunitiesBox;
    @FXML private VBox learningPlansBox;

    private final Set<String> selectedSimulatedSkills = new LinkedHashSet<>();
    private final AtomicLong requestSeq = new AtomicLong(0);
    private SimulationResult lastResult;

    @FXML
    public void initialize() {
        targetDatePicker.setValue(LocalDate.now().plusDays(30));
        refreshLearningPlansAsync();
        runSimulationAsync();
    }

    @FXML
    private void handleAddSimulatedSkill() {
        String raw = skillPickerCombo.getEditor().getText();
        if (raw == null || raw.isBlank()) raw = skillPickerCombo.getValue();
        if (raw == null || raw.isBlank()) {
            statusNoticeLabel.setText("Type or pick a skill to simulate.");
            return;
        }
        String skill = raw.trim();
        if (selectedSimulatedSkills.size() >= AvsarSimulatorService.MAX_SIMULATED_SKILLS) {
            statusNoticeLabel.setText("Maximum " + AvsarSimulatorService.MAX_SIMULATED_SKILLS + " hypothetical skills can be simulated at once.");
            return;
        }
        boolean duplicate = selectedSimulatedSkills.stream().anyMatch(s -> s.equalsIgnoreCase(skill));
        if (duplicate) {
            statusNoticeLabel.setText(skill + " is already in your simulated skill list.");
            return;
        }
        selectedSimulatedSkills.add(skill);
        skillPickerCombo.getEditor().clear();
        skillPickerCombo.setValue(null);
        statusNoticeLabel.setText("Added hypothetical skill: " + skill);
        runSimulationAsync();
    }

    @FXML
    private void handleResetSimulation() {
        selectedSimulatedSkills.clear();
        targetDatePicker.setValue(LocalDate.now().plusDays(30));
        highlightDateChip("30 Days");
        statusNoticeLabel.setText("Simulation reset. Your real profile skills were not modified.");
        runSimulationAsync();
    }

    @FXML private void handleTarget7() { setTargetDays(7, "7 Days"); }
    @FXML private void handleTarget15() { setTargetDays(15, "15 Days"); }
    @FXML private void handleTarget30() { setTargetDays(30, "30 Days"); }
    @FXML private void handleTarget60() { setTargetDays(60, "60 Days"); }

    @FXML
    private void handleCustomDateSelected() {
        highlightDateChip("");
        runSimulationAsync();
    }

    private void setTargetDays(int days, String chipText) {
        targetDatePicker.setValue(LocalDate.now().plusDays(days));
        highlightDateChip(chipText);
        runSimulationAsync();
    }

    private void highlightDateChip(String activeText) {
        for (Node n : datePresetsPane.getChildren()) {
            if (n instanceof Button b) {
                if (b.getText().equals(activeText)) {
                    if (!b.getStyleClass().contains("sim-date-chip-active")) b.getStyleClass().add("sim-date-chip-active");
                } else {
                    b.getStyleClass().remove("sim-date-chip-active");
                }
            }
        }
    }

    private void runSimulationAsync() {
        long seq = requestSeq.incrementAndGet();
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        List<String> simList = new ArrayList<>(selectedSimulatedSkills);
        LocalDate target = targetDatePicker.getValue() == null ? LocalDate.now().plusDays(30) : targetDatePicker.getValue();

        loadingLabel.setText("Calculating...");
        Task<SimulationResult> task = new Task<>() {
            @Override
            protected SimulationResult call() {
                return AppContext.avsarSimulator().simulateForStudent(profile, simList, target);
            }
        };
        task.setOnSucceeded(e -> {
            if (seq != requestSeq.get()) return; // Discard stale result
            lastResult = task.getValue();
            loadingLabel.setText("Updated");
            renderResult(lastResult);
        });
        task.setOnFailed(e -> {
            if (seq != requestSeq.get()) return;
            loadingLabel.setText("Error");
            statusNoticeLabel.setText("Could not run simulation: " + task.getException().getMessage());
        });

        Thread worker = new Thread(task, "avsar-simulator-task-" + seq);
        worker.setDaemon(true);
        worker.start();
    }

    private void renderResult(SimulationResult r) {
        // Section B: skill chips
        currentSkillsPane.getChildren().clear();
        if (r.getCurrentSkills().isEmpty()) {
            Label none = new Label("No skills in profile yet");
            none.getStyleClass().add("muted-text");
            currentSkillsPane.getChildren().add(none);
        } else {
            for (String s : r.getCurrentSkills()) {
                Label chip = new Label(s);
                chip.getStyleClass().add("sim-chip-have");
                currentSkillsPane.getChildren().add(chip);
            }
        }

        simulatedSkillsPane.getChildren().clear();
        if (r.getSimulatedSkills().isEmpty()) {
            Label hint = new Label("None selected — add up to 5 skills to test");
            hint.getStyleClass().add("muted-text");
            simulatedSkillsPane.getChildren().add(hint);
        } else {
            for (String s : r.getSimulatedSkills()) {
                HBox chip = new HBox(4);
                chip.setAlignment(Pos.CENTER_LEFT);
                chip.getStyleClass().add("sim-chip-hyp");
                Label name = new Label(s);
                name.setStyle("-fx-text-fill: -jd-cream; -fx-font-weight: bold;");
                Button rm = new Button("×");
                rm.getStyleClass().add("sim-chip-remove");
                rm.setOnAction(ev -> {
                    selectedSimulatedSkills.removeIf(item -> item.equalsIgnoreCase(s));
                    runSimulationAsync();
                });
                chip.getChildren().addAll(name, rm);
                simulatedSkillsPane.getChildren().add(chip);
            }
        }

        // Update picker options
        String existingEditor = skillPickerCombo.getEditor().getText();
        skillPickerCombo.getItems().setAll(r.getAvailableSkillsToAdd());
        skillPickerCombo.getEditor().setText(existingEditor);

        // Section C: KPI cards
        AnimationUtil.animateCounter(kpiCurrentMatches, r.getCurrentMatches(), "");
        AnimationUtil.animateCounter(kpiProjectedMatches, r.getProjectedMatches(), "");
        kpiAdditionalMatches.setText("+" + r.getAdditionalMatches());
        kpiPartialHint.setText(r.getPartialImprovements() + " partial improvements");
        AnimationUtil.animateCounter(kpiRemainingGaps, r.getRemainingSkillGapCount(), "");
        kpiUnknownHint.setText(r.getUnknownDeadlineCount() + " unknown deadlines");

        // Section D: Charts
        renderCharts(r);
        renderCombinations(r.getTopCombinations());

        // Section G: Insights
        insightsBox.getChildren().clear();
        for (String line : r.getInsights()) {
            Label l = new Label(line);
            l.setWrapText(true);
            l.setMaxWidth(Double.MAX_VALUE);
            l.getStyleClass().add("sim-insight-row");
            insightsBox.getChildren().add(l);
        }

        // Section E: Best next skills
        renderRecommendations(r.getTopRecommendations());

        // Section F: Opportunities
        excludedLabel.setText(r.getExcludedBeforeTargetCount() + " excluded before " + DateFormatter.formatDisplay(r.getTargetDate().toString()));
        renderOpportunities(r);
    }

    private void renderCharts(SimulationResult r) {
        // Horizontal BarChart for recommended skills
        skillsBarChart.getData().clear();
        XYChart.Series<Number, String> skillSeries = new XYChart.Series<>();
        for (SkillRecommendation rec : r.getTopRecommendations()) {
            skillSeries.getData().add(new XYChart.Data<>(rec.getNewlyMatchedCount(), rec.getSkill()));
        }
        skillsBarChart.getData().add(skillSeries);

        // Before vs After BarChart
        compareBarChart.getData().clear();
        XYChart.Series<String, Number> cmpSeries = new XYChart.Series<>();
        cmpSeries.getData().add(new XYChart.Data<>("Current", r.getCurrentMatches()));
        cmpSeries.getData().add(new XYChart.Data<>("Projected", r.getProjectedMatches()));
        compareBarChart.getData().add(cmpSeries);

        // Deadline distribution BarChart
        deadlineBarChart.getData().clear();
        XYChart.Series<String, Number> dlSeries = new XYChart.Series<>();
        for (Map.Entry<String, Integer> e : r.getDeadlineDistribution().entrySet()) {
            dlSeries.getData().add(new XYChart.Data<>(e.getKey(), e.getValue()));
        }
        deadlineBarChart.getData().add(dlSeries);

        // Canvas progress ring
        double total = Math.max(1, r.getTotalConsideredOpportunities());
        double ratio = Math.min(1.0, r.getProjectedMatches() / total);
        drawProgressRing(ratio);
        ringCaptionLabel.setText(Math.round(ratio * 100) + "% (" + r.getProjectedMatches() + " of " + r.getTotalConsideredOpportunities() + " considered listings)");
    }

    private void drawProgressRing(double ratio) {
        double w = coverageRingCanvas.getWidth();
        double h = coverageRingCanvas.getHeight();
        GraphicsContext g = coverageRingCanvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);

        double pad = 18;
        double size = Math.min(w, h) - pad * 2;
        g.setLineWidth(14);
        g.setStroke(Color.web("#E8D9B5"));
        g.strokeArc(pad, pad, size, size, 0, 360, ArcType.OPEN);

        g.setStroke(Color.web("#5A3418"));
        g.strokeArc(pad, pad, size, size, 90, -360 * ratio, ArcType.OPEN);

        g.setFill(Color.web("#2A1C12"));
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 28));
        String txt = Math.round(ratio * 100) + "%";
        g.fillText(txt, w / 2 - (txt.length() * 8.2), h / 2 + 10);
    }

    private void renderCombinations(List<SkillCombination> pairs) {
        combinationsBox.getChildren().clear();
        if (pairs.isEmpty()) {
            combinationsBox.getChildren().add(new Label("No multi-skill pair unlocks additional opportunities right now."));
            return;
        }
        for (SkillCombination pair : pairs) {
            VBox card = new VBox(5);
            card.getStyleClass().add("sim-rec-card");
            HBox head = new HBox(10);
            head.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(pair.getLabel());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: -jd-cocoa;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label badge = new Label("+" + pair.getTotalNewMatches() + " matches");
            badge.getStyleClass().add("badge-success");
            head.getChildren().addAll(title, sp, badge);

            Label exp = new Label(pair.getExplanation());
            exp.setWrapText(true);
            exp.getStyleClass().add("muted-text");

            Button simPair = new Button("Simulate Both");
            simPair.getStyleClass().add("compact-secondary-button");
            simPair.setOnAction(e -> {
                selectedSimulatedSkills.clear();
                selectedSimulatedSkills.add(pair.getFirstSkill());
                if (pair.getSecondSkill() != null && !pair.getSecondSkill().isBlank()) {
                    selectedSimulatedSkills.add(pair.getSecondSkill());
                }
                runSimulationAsync();
            });
            card.getChildren().addAll(head, exp, simPair);
            combinationsBox.getChildren().add(card);
        }
    }

    private void renderRecommendations(List<SkillRecommendation> recs) {
        recommendationsBox.getChildren().clear();
        if (recs.isEmpty()) {
            Label none = new Label("No missing skills found across eligible, trusted opportunities.");
            none.getStyleClass().add("muted-text");
            recommendationsBox.getChildren().add(none);
            return;
        }
        for (SkillRecommendation rec : recs) {
            VBox card = new VBox(8);
            card.getStyleClass().add("sim-rec-card");

            HBox top = new HBox(10);
            top.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(rec.getSkill());
            name.setStyle("-fx-font-weight: bold; -fx-font-size: 16px; -fx-text-fill: -jd-cocoa;");
            Label newBadge = new Label("+" + rec.getNewlyMatchedCount() + " new matches");
            newBadge.getStyleClass().add("badge-success");
            Label partBadge = new Label("+" + rec.getPartialMatchCount() + " partial");
            partBadge.getStyleClass().add("badge-warning");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label dl = new Label("Earliest: " + rec.getEarliestDeadline());
            dl.getStyleClass().add("muted-text");
            top.getChildren().addAll(name, newBadge, partBadge, sp, dl);

            Label exp = new Label(rec.getExplanation());
            exp.setWrapText(true);
            exp.getStyleClass().add("body-text");

            FlowPane actions = new FlowPane(8, 8);
            Button simBtn = new Button("Simulate Skill");
            simBtn.getStyleClass().add("primary-button");
            simBtn.setOnAction(e -> {
                if (selectedSimulatedSkills.stream().noneMatch(s -> s.equalsIgnoreCase(rec.getSkill()))
                        && selectedSimulatedSkills.size() < AvsarSimulatorService.MAX_SIMULATED_SKILLS) {
                    selectedSimulatedSkills.add(rec.getSkill());
                    runSimulationAsync();
                }
            });

            Button mentorBtn = new Button("Find Mentor (" + rec.getMentorCount() + ")");
            mentorBtn.getStyleClass().add("compact-secondary-button");
            mentorBtn.setOnAction(e -> {
                AppContext.setRequestedMentorGoal(rec.getSkill());
                MainController.getInstance().showMentorTeam();
            });

            Button oppsBtn = new Button("View Opportunities");
            oppsBtn.getStyleClass().add("compact-secondary-button");
            oppsBtn.setOnAction(e -> MainController.getInstance().showOpportunities());

            Button planBtn = new Button("Create Learning Plan");
            planBtn.getStyleClass().add("compact-secondary-button");
            planBtn.setOnAction(e -> handleCreatePlanForSkill(rec.getSkill(), rec.getNewlyMatchedCount() + rec.getPartialMatchCount()));

            actions.getChildren().addAll(simBtn, mentorBtn, oppsBtn, planBtn);
            card.getChildren().addAll(top, exp, actions);
            recommendationsBox.getChildren().add(card);
        }
    }

    private void renderOpportunities(SimulationResult r) {
        opportunitiesBox.getChildren().clear();
        List<SimulatedOpportunity> combined = new ArrayList<>();
        combined.addAll(r.getNewlyMatchedOpportunities());
        combined.addAll(r.getPartialOpportunities());

        if (combined.isEmpty()) {
            Label empty = new Label("Select one or more hypothetical skills above to preview newly unlocked or improved opportunities.");
            empty.setWrapText(true);
            empty.getStyleClass().add("muted-text");
            opportunitiesBox.getChildren().add(empty);
            return;
        }

        User user = AppContext.auth().getCurrentUser();
        for (SimulatedOpportunity so : combined) {
            Opportunity o = so.getOpportunity();
            VBox card = new VBox(8);
            card.getStyleClass().add("sim-rec-card");

            HBox head = new HBox(10);
            head.setAlignment(Pos.CENTER_LEFT);
            VBox titleBox = new VBox(2);
            HBox.setHgrow(titleBox, Priority.ALWAYS);
            Label title = new Label(o.getTitle());
            title.setWrapText(true);
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 14.5px; -fx-text-fill: -jd-cocoa;");
            Label org = new Label(o.getOrganization() + " · " + o.getType() + " · Deadline: "
                    + (so.isUnknownDeadline() ? "Unknown (check source)" : DateFormatter.formatDisplay(o.getDeadline())));
            org.setWrapText(true);
            org.getStyleClass().add("muted-text");
            titleBox.getChildren().addAll(title, org);

            Label typeBadge = new Label(so.isNewlyMatched() ? "NEW MATCH" : "PARTIAL");
            typeBadge.getStyleClass().add(so.isNewlyMatched() ? "badge-success" : "badge-warning");
            Label scoreBadge = new Label("Score: " + so.getCurrentScore() + "% → " + so.getProjectedScore() + "%");
            scoreBadge.getStyleClass().add("badge-neutral");
            head.getChildren().addAll(titleBox, typeBadge, scoreBadge);

            Label meta = new Label("Covered: " + String.join(", ", so.getNewlyCoveredSkills())
                    + "  |  Remaining: " + (so.getRemainingSkills().isEmpty() ? "None" : String.join(", ", so.getRemainingSkills()))
                    + "  |  " + so.getEligibilityStatus() + " · " + so.getTrustStatus());
            meta.setWrapText(true);
            meta.getStyleClass().add("muted-text");

            HBox actions = new HBox(8);
            Button detailsBtn = new Button("View Details");
            detailsBtn.getStyleClass().add("compact-secondary-button");
            detailsBtn.setOnAction(e -> {
                var rec = AppContext.opportunities().evaluateMatch(AppContext.auth().getCurrentProfile(), o);
                OpportunityDetailModal.show(rec, () -> runSimulationAsync());
            });
            Button saveBtn = new Button("Save Opportunity");
            saveBtn.getStyleClass().add("compact-secondary-button");
            saveBtn.setOnAction(e -> {
                if (user != null) {
                    AppContext.opportunities().saveOpportunity(user.getId(), o.getId());
                    if (MainController.getInstance() != null) {
                        MainController.getInstance().showToast("Saved: " + o.getTitle());
                    }
                }
            });
            actions.getChildren().addAll(detailsBtn, saveBtn);
            card.getChildren().addAll(head, meta, actions);
            opportunitiesBox.getChildren().add(card);
        }
    }

    private void handleCreatePlanForSkill(String skill, int relatedCount) {
        User user = AppContext.auth().getCurrentUser();
        if (user == null) {
            statusNoticeLabel.setText("Sign in to create a persistent learning plan.");
            return;
        }
        LocalDate target = targetDatePicker.getValue() == null ? LocalDate.now().plusDays(30) : targetDatePicker.getValue();
        try {
            AppContext.learningPlans().createPlan(user.getId(), skill, target, relatedCount,
                    "Created from Avsar Simulator (does not modify HAVE skills).");
            if (MainController.getInstance() != null) {
                MainController.getInstance().showToast("Learning plan created for " + skill);
            }
            refreshLearningPlansAsync();
        } catch (Exception ex) {
            statusNoticeLabel.setText(ex.getMessage());
        }
    }

    private void refreshLearningPlansAsync() {
        User user = AppContext.auth().getCurrentUser();
        if (user == null) return;
        Task<List<LearningPlan>> task = new Task<>() {
            @Override
            protected List<LearningPlan> call() {
                return AppContext.learningPlans().getPlansForStudent(user.getId());
            }
        };
        task.setOnSucceeded(e -> renderLearningPlans(user, task.getValue()));
        Thread t = new Thread(task, "learning-plans-load");
        t.setDaemon(true);
        t.start();
    }

    private void renderLearningPlans(User user, List<LearningPlan> plans) {
        learningPlansBox.getChildren().clear();
        if (plans == null || plans.isEmpty()) {
            Label empty = new Label("No saved learning plans yet. Click 'Create Learning Plan' on any recommended skill above.");
            empty.setWrapText(true);
            empty.getStyleClass().add("muted-text");
            learningPlansBox.getChildren().add(empty);
            return;
        }

        for (LearningPlan plan : plans) {
            VBox card = new VBox(8);
            card.getStyleClass().add("sim-plan-card");

            HBox head = new HBox(10);
            head.setAlignment(Pos.CENTER_LEFT);
            Label title = new Label(plan.getSkillName() + " (" + plan.getCompletionPercent() + "%)");
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 15px; -fx-text-fill: -jd-cocoa;");
            Label statusBadge = new Label(plan.getStatus());
            statusBadge.getStyleClass().add("COMPLETED".equalsIgnoreCase(plan.getStatus()) ? "badge-success"
                    : ("PAUSED".equalsIgnoreCase(plan.getStatus()) ? "badge-warning" : "badge-neutral"));
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label dates = new Label("Target: " + DateFormatter.formatDisplay(plan.getTargetDate())
                    + " · " + plan.getRelatedOpportunitiesCount() + " related");
            dates.getStyleClass().add("muted-text");
            head.getChildren().addAll(title, statusBadge, sp, dates);

            ProgressBar pb = new ProgressBar(plan.getCompletionPercent() / 100.0);
            pb.setMaxWidth(Double.MAX_VALUE);

            VBox msBox = new VBox(4);
            for (LearningMilestone ms : plan.getMilestones()) {
                CheckBox cb = new CheckBox(ms.getTitle() + (ms.getDueDate() != null && !ms.getDueDate().isBlank()
                        ? " (due " + DateFormatter.formatDisplay(ms.getDueDate()) + ")" : ""));
                cb.setSelected(ms.isCompleted());
                cb.setOnAction(ev -> {
                    boolean justCompleted = AppContext.learningPlans()
                            .toggleMilestone(plan.getId(), ms.getId(), user.getId(), cb.isSelected());
                    if (justCompleted) {
                        promptAddCompletedSkillToProfile(user, plan.getSkillName());
                    }
                    refreshLearningPlansAsync();
                });
                msBox.getChildren().add(cb);
            }

            FlowPane btns = new FlowPane(8, 6);
            Button addMs = new Button("Add Milestone");
            addMs.getStyleClass().add("compact-secondary-button");
            addMs.setOnAction(e -> {
                TextInputDialog dlg = new TextInputDialog();
                dlg.setTitle("Add Milestone");
                dlg.setHeaderText("Add a milestone for " + plan.getSkillName());
                dlg.showAndWait().ifPresent(txt -> {
                    if (!txt.isBlank()) {
                        AppContext.learningPlans().addMilestone(plan.getId(), user.getId(), txt, LocalDate.now().plusDays(14));
                        refreshLearningPlansAsync();
                    }
                });
            });

            Button togglePause = new Button("PAUSED".equalsIgnoreCase(plan.getStatus()) ? "Resume Plan" : "Pause Plan");
            togglePause.getStyleClass().add("compact-secondary-button");
            togglePause.setOnAction(e -> {
                if ("PAUSED".equalsIgnoreCase(plan.getStatus())) {
                    AppContext.learningPlans().resumePlan(plan.getId(), user.getId());
                } else {
                    AppContext.learningPlans().pausePlan(plan.getId(), user.getId());
                }
                refreshLearningPlansAsync();
            });

            Button del = new Button("Delete Plan");
            del.getStyleClass().add("danger-button");
            del.setStyle("-fx-min-height: 30; -fx-padding: 4 12; -fx-font-size: 12px;");
            del.setOnAction(e -> {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Delete your learning plan for " + plan.getSkillName() + "?",
                        ButtonType.OK, ButtonType.CANCEL);
                confirm.showAndWait().ifPresent(bt -> {
                    if (bt == ButtonType.OK) {
                        AppContext.learningPlans().deletePlan(plan.getId(), user.getId());
                        refreshLearningPlansAsync();
                    }
                });
            });

            btns.getChildren().addAll(addMs, togglePause, del);
            card.getChildren().addAll(head, pb, msBox, btns);
            learningPlansBox.getChildren().add(card);
        }
    }

    private void promptAddCompletedSkillToProfile(User user, String skillName) {
        Platform.runLater(() -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Learning Plan Completed!");
            confirm.setHeaderText("All milestones completed for " + skillName);
            confirm.setContentText("Would you like to add \"" + skillName
                    + "\" to your profile's current skills? (No verified achievement is created automatically.)");
            confirm.showAndWait().ifPresent(bt -> {
                if (bt == ButtonType.OK) {
                    AppContext.users().addUserSkill(user.getId(), skillName, "HAVE", "Beginner");
                    AppContext.auth().refreshProfile();
                    runSimulationAsync();
                }
            });
        });
    }
}
