package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.service.AvsarSimulatorService;
import com.rahul.jodaan.util.AnimationUtil;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Interactive "what-if" skill simulator showing how learning new skills unlocks more opportunities.
 */
public class AvsarSimulatorController {

    @FXML private VBox simulatorCard;
    @FXML private Label currentSkillsLabel;
    @FXML private Label currentMatchesLabel;
    @FXML private Label totalOppsLabel;
    @FXML private ComboBox<String> targetCombo;
    @FXML private VBox skillBarsBox;
    @FXML private Label bestComboTitle;
    @FXML private Label beforeCountLabel;
    @FXML private Label afterCountLabel;
    @FXML private Label deltaLabel;

    private AvsarSimulatorService.SimulationResult lastResult;

    @FXML
    public void initialize() {
        targetCombo.getItems().setAll("Next 30 Days", "Next 60 Days", "Next 90 Days");
        targetCombo.setValue("Next 30 Days");
        AnimationUtil.fadeIn(simulatorCard, 280);
        runSimulation();
    }

    @FXML
    private void handleTargetChange() {
        runSimulation();
    }

    private int parseTargetDays() {
        String val = targetCombo.getValue();
        if (val != null && val.contains("60")) return 60;
        if (val != null && val.contains("90")) return 90;
        return 30;
    }

    private void runSimulation() {
        StudentProfile profile = AppContext.auth().getCurrentProfile();
        lastResult = AppContext.avsarSimulator().simulateForStudent(profile, parseTargetDays());

        List<String> skills = lastResult.currentSkills();
        currentSkillsLabel.setText(skills.isEmpty() ? "No skills added yet" : String.join(", ", skills));
        currentMatchesLabel.setText(lastResult.currentMatches() + " Opportunities");
        totalOppsLabel.setText("Analyzed across " + lastResult.totalOpportunities() + " active listings");

        skillBarsBox.getChildren().clear();
        List<AvsarSimulatorService.SkillGain> gains = lastResult.skillGains();
        if (gains.isEmpty()) {
            Label done = new Label("Great job — your current skills already cover all active opportunity requirements.");
            done.setWrapText(true);
            done.getStyleClass().add("body-text");
            skillBarsBox.getChildren().add(done);
        } else {
            int maxGain = Math.max(1, gains.getFirst().additionalMatches());
            int shown = Math.min(6, gains.size());
            for (int i = 0; i < shown; i++) {
                AvsarSimulatorService.SkillGain g = gains.get(i);
                HBox row = new HBox(12);
                row.setAlignment(Pos.CENTER_LEFT);

                Label name = new Label("Learn " + g.skill());
                name.setMinWidth(135);
                name.setPrefWidth(150);
                name.setStyle("-fx-font-size: 13.5px; -fx-font-weight: 600; -fx-text-fill: -jd-ink;");

                ProgressBar bar = new ProgressBar();
                bar.setMaxWidth(Double.MAX_VALUE);
                bar.setPrefHeight(12);
                HBox.setHgrow(bar, Priority.ALWAYS);
                AnimationUtil.animateProgress(bar, (double) g.additionalMatches() / maxGain);

                Label delta = new Label("+" + g.additionalMatches());
                delta.setMinWidth(44);
                delta.setAlignment(Pos.CENTER_RIGHT);
                delta.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: -jd-cocoa;");

                row.getChildren().addAll(name, bar, delta);
                skillBarsBox.getChildren().add(row);
            }
        }

        AvsarSimulatorService.SkillCombination best = lastResult.bestCombination();
        if (best == null) {
            bestComboTitle.setText("All Active Skills Matched");
            beforeCountLabel.setText(lastResult.currentMatches() + " Matches");
            afterCountLabel.setText(lastResult.totalOpportunities() + " Matches");
            deltaLabel.setText("0 Additional Skill Matches Needed");
        } else {
            bestComboTitle.setText(best.label());
            beforeCountLabel.setText(best.beforeMatches() + " Matches");
            afterCountLabel.setText(best.afterMatches() + " Matches");
            deltaLabel.setText(best.additionalMatches() + " Additional Skill Matches");
        }
    }

    @FXML
    private void handleFindMentor() {
        if (lastResult != null && lastResult.bestCombination() != null) {
            AppContext.setRequestedMentorGoal(lastResult.bestCombination().firstSkill());
        }
        MainController.getInstance().showMentorTeam();
    }

    @FXML
    private void handleFindTeammate() {
        AppContext.setFocusTeammatesOnMentorScreen(true);
        MainController.getInstance().showMentorTeam();
    }

    @FXML
    private void handleViewOpportunities() {
        MainController.getInstance().showOpportunities();
    }

    @FXML
    private void handleCreatePlan() {
        String plan = AppContext.avsarSimulator().buildLearningPlan(lastResult);
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        if (simulatorCard.getScene() != null) {
            alert.initOwner(simulatorCard.getScene().getWindow());
            alert.getDialogPane().getStylesheets().addAll(simulatorCard.getScene().getStylesheets());
        }
        alert.setTitle("Jodaan — Learning Plan");
        alert.setHeaderText(lastResult != null && lastResult.bestCombination() != null
                ? lastResult.targetDays() + "-Day Plan: " + lastResult.bestCombination().label()
                : "Your Learning Plan");
        TextArea area = new TextArea(plan);
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefRowCount(14);
        area.setPrefColumnCount(48);
        alert.getDialogPane().setContent(area);
        alert.showAndWait();
    }
}
