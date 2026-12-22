package com.rahul.jodaan.controller;

import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ResourceRequest;
import com.rahul.jodaan.model.User;
import com.rahul.jodaan.service.AppContext;
import com.rahul.jodaan.util.DateFormatter;
import javafx.beans.binding.Bindings;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/** Inter-college resource discovery, requests and approval queue. */
public class ResourceController {

    @FXML private ComboBox<String> categoryFilter;
    @FXML private ComboBox<String> collegeFilter;
    @FXML private Button clearFilters;
    @FXML private Label resultCount;
    @FXML private Label feedbackLabel;
    @FXML private TilePane resourcesGrid;
    @FXML private VBox requestPanel;
    @FXML private Label requestHeading;
    @FXML private VBox requestsBox;

    @FXML
    public void initialize() {
        List<ResourceItem> resources = AppContext.resources().getResources(null, null);
        categoryFilter.getItems().add("All Categories");
        resources.stream().map(ResourceItem::getCategory).distinct().sorted().forEach(categoryFilter.getItems()::add);
        collegeFilter.getItems().add("All Colleges");
        resources.stream().map(ResourceItem::getCollegeName).distinct().sorted().forEach(collegeFilter.getItems()::add);
        categoryFilter.getSelectionModel().selectFirst();
        collegeFilter.getSelectionModel().selectFirst();

        categoryFilter.setOnAction(e -> loadResources());
        collegeFilter.setOnAction(e -> loadResources());
        clearFilters.disableProperty().bind(categoryFilter.getSelectionModel().selectedIndexProperty().isEqualTo(0)
                .and(collegeFilter.getSelectionModel().selectedIndexProperty().isEqualTo(0)));
        resourcesGrid.prefTileWidthProperty().bind(Bindings.createDoubleBinding(() -> {
            double width = resourcesGrid.getWidth();
            if (width <= 0) return 320.0;
            int columns = width >= 920 ? 3 : width >= 610 ? 2 : 1;
            return Math.floor((width - resourcesGrid.getHgap() * (columns - 1)) / columns);
        }, resourcesGrid.widthProperty()));

        loadResources();
        loadRequests();
    }

    @FXML
    private void handleClearFilters() {
        categoryFilter.getSelectionModel().selectFirst();
        collegeFilter.getSelectionModel().selectFirst();
    }

    private boolean signedIn() {
        User user = AppContext.auth().getCurrentUser();
        return user != null && !user.isGuest() && user.isActive();
    }

    private void loadResources() {
        resourcesGrid.getChildren().clear();
        List<ResourceItem> items = AppContext.resources().getResources(categoryFilter.getValue(), collegeFilter.getValue());
        resultCount.setText(items.size() + (items.size() == 1 ? " resource" : " resources"));
        feedbackLabel.setVisible(false);
        feedbackLabel.setManaged(false);
        if (items.isEmpty()) {
            feedback("No resources match these filters. Try a different college or category.", "body-text");
        } else if (!signedIn()) {
            feedback("Sign in to request a resource and track its status.", "body-text");
        }
        for (ResourceItem item : items) resourcesGrid.getChildren().add(buildResourceCard(item));
    }

    private void feedback(String message, String style) {
        feedbackLabel.setText(message);
        feedbackLabel.getStyleClass().setAll("label", style);
        feedbackLabel.setVisible(true);
        feedbackLabel.setManaged(true);
    }

    record Availability(LocalDate start, LocalDate end) {
        boolean includes(LocalDate date) {
            return date != null && !date.isBefore(start) && !date.isAfter(end);
        }
    }

    static Optional<Availability> availability(ResourceItem item, LocalDate today) {
        if (item.getQuantity() < 1 || !"AVAILABLE".equalsIgnoreCase(item.getStatus())
                || item.getAvailableFrom() == null || item.getAvailableTo() == null) return Optional.empty();
        try {
            LocalDate start = LocalDate.parse(item.getAvailableFrom());
            LocalDate end = LocalDate.parse(item.getAvailableTo());
            if (start.isBefore(today)) start = today;
            return start.isAfter(end) ? Optional.empty() : Optional.of(new Availability(start, end));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private VBox buildResourceCard(ResourceItem item) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");
        card.prefWidthProperty().bind(resourcesGrid.prefTileWidthProperty());
        boolean available = availability(item, LocalDate.now()).isPresent();

        Label category = new Label(item.getCategory());
        category.getStyleClass().add("badge-neutral");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label quantity = new Label(available ? item.getQuantity() + " available" : "Unavailable");
        quantity.getStyleClass().add(available ? "badge-success" : "badge-warning");
        HBox top = new HBox(6, category, spacer, quantity);
        top.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label(item.getTitle());
        title.setWrapText(true);
        title.getStyleClass().add("card-title");
        Label college = new Label(item.getCollegeName());
        college.setWrapText(true);
        college.getStyleClass().add("body-text");
        Label description = new Label(item.getDescription());
        description.setWrapText(true);
        description.getStyleClass().add("card-subtitle");
        Label window = new Label(DateFormatter.formatDisplay(item.getAvailableFrom())
                + " – " + DateFormatter.formatDisplay(item.getAvailableTo()));
        window.getStyleClass().add("card-subtitle");

        Region vSpacer = new Region();
        VBox.setVgrow(vSpacer, Priority.ALWAYS);
        Button request = new Button(available ? "Request resource" : "Unavailable");
        request.getStyleClass().add("primary-button");
        request.setMaxWidth(Double.MAX_VALUE);
        request.setDisable(!available || !signedIn());
        request.setOnAction(e -> openRequestDialog(item));
        card.getChildren().addAll(top, title, college, description, vSpacer, window, request);
        return card;
    }

    private void openRequestDialog(ResourceItem item) {
        if (!signedIn()) return;
        User user = AppContext.auth().getCurrentUser();
        Availability dates = availability(item, LocalDate.now()).orElse(null);
        if (dates == null) {
            loadResources();
            feedback("This resource is no longer available.", "badge-warning");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(resourcesGrid.getScene().getWindow());
        dialog.setTitle("Request resource");
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(resourcesGrid.getScene().getStylesheets());
        pane.getStyleClass().add("card");
        Label name = new Label(item.getTitle());
        name.getStyleClass().add("card-title");
        name.setWrapText(true);
        Label college = new Label(item.getCollegeName());
        college.getStyleClass().add("card-subtitle");
        college.setWrapText(true);
        TextField purpose = new TextField();
        purpose.setPromptText("e.g. Prototype testing for a class project");
        DatePicker datePicker = new DatePicker(dates.start());
        datePicker.setMaxWidth(Double.MAX_VALUE);
        datePicker.setEditable(false);
        datePicker.setDayCellFactory(picker -> new DateCell() {
            @Override public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || !dates.includes(date));
            }
        });
        Label purposeLabel = new Label("Purpose");
        purposeLabel.getStyleClass().add("body-text");
        purposeLabel.setLabelFor(purpose);
        Label dateLabel = new Label("Preferred date");
        dateLabel.getStyleClass().add("body-text");
        dateLabel.setLabelFor(datePicker);
        Label range = new Label("Available " + DateFormatter.formatDisplay(dates.start().toString())
                + " – " + DateFormatter.formatDisplay(dates.end().toString()));
        range.getStyleClass().add("card-subtitle");
        Label error = new Label();
        error.getStyleClass().add("badge-danger");
        error.setWrapText(true);
        error.setVisible(false);
        error.managedProperty().bind(error.visibleProperty());
        VBox form = new VBox(10, name, college, purposeLabel, purpose, dateLabel, datePicker, range, error);
        form.setPrefWidth(400);
        pane.setContent(form);
        ButtonType submit = new ButtonType("Send request", ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(submit, ButtonType.CANCEL);
        var sendButton = pane.lookupButton(submit);
        sendButton.getStyleClass().add("primary-button");
        pane.lookupButton(ButtonType.CANCEL).getStyleClass().add("secondary-button");
        sendButton.addEventFilter(ActionEvent.ACTION, event -> {
            LocalDate date = datePicker.getValue();
            String problem = null;
            if (purpose.getText().isBlank()) {
                problem = "Describe what you need this resource for.";
                purpose.requestFocus();
            } else if (!dates.includes(date) || date.isBefore(LocalDate.now())) {
                problem = "Choose a date in the available range.";
            } else {
                try {
                    boolean duplicate = AppContext.resources().getAllRequests().stream().anyMatch(req ->
                            req.getResourceId() == item.getId() && req.getRequesterId() == user.getId()
                                    && date.toString().equals(req.getRequestedDate()) && !"REJECTED".equals(req.getStatus()));
                    if (duplicate) problem = "You already have a request for this date.";
                    else AppContext.resources().requestResource(item.getId(), user.getId(), purpose.getText().trim(), date.toString());
                } catch (RuntimeException ex) {
                    problem = "Could not save your request. Please try again.";
                }
            }
            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                event.consume();
            }
        });
        if (dialog.showAndWait().orElse(null) == submit) {
            feedback("Request sent for " + item.getTitle() + ". Awaiting approval.", "badge-success");
            if (MainController.getInstance() != null) MainController.getInstance().showToast("Resource request sent");
            loadRequests();
        }
    }

    private void loadRequests() {
        requestPanel.setVisible(signedIn());
        requestPanel.setManaged(signedIn());
        if (!signedIn()) return;
        boolean admin = AppContext.auth().isAdmin();
        int userId = AppContext.auth().getCurrentUser().getId();
        requestsBox.getChildren().clear();
        List<ResourceRequest> requests = AppContext.resources().getAllRequests().stream()
                .filter(req -> admin || req.getRequesterId() == userId).toList();
        requestHeading.setText((admin ? "Approval queue" : "My requests") + " (" + requests.size() + ")");
        if (requests.isEmpty()) {
            Label empty = new Label("No resource requests yet.");
            empty.getStyleClass().add("card-subtitle");
            requestsBox.getChildren().add(empty);
        }
        for (ResourceRequest req : requests) {
            HBox row = new HBox(12);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("soft-box");
            VBox info = new VBox(4);
            HBox.setHgrow(info, Priority.ALWAYS);
            info.setMinWidth(0);
            Label title = new Label(req.getResourceTitle() + " • " + req.getCollegeName());
            title.setWrapText(true);
            title.getStyleClass().add("body-text");
            Label meta = new Label((admin ? req.getRequesterName() + " • " : "")
                    + DateFormatter.formatDisplay(req.getRequestedDate()) + " • " + req.getPurpose());
            meta.setWrapText(true);
            meta.getStyleClass().add("card-subtitle");
            info.getChildren().addAll(title, meta);

            Label status = new Label(req.getStatus());
            status.setMinWidth(Region.USE_PREF_SIZE);
            status.getStyleClass().add("APPROVED".equals(req.getStatus()) ? "badge-success"
                    : ("REJECTED".equals(req.getStatus()) ? "badge-danger" : "badge-warning"));
            row.getChildren().addAll(info, status);
            if (admin && "PENDING".equals(req.getStatus())) {
                Button approve = new Button("Approve");
                approve.getStyleClass().add("primary-button");
                approve.setOnAction(e -> reviewRequest(req, true));
                Button reject = new Button("Reject");
                reject.getStyleClass().add("secondary-button");
                reject.setOnAction(e -> reviewRequest(req, false));
                row.getChildren().addAll(approve, reject);
            }
            requestsBox.getChildren().add(row);
        }
    }

    private void reviewRequest(ResourceRequest request, boolean approve) {
        if (!signedIn() || !AppContext.auth().isAdmin()) return;
        try {
            if (approve) AppContext.resources().approveRequest(request.getId());
            else AppContext.resources().rejectRequest(request.getId());
        } catch (RuntimeException ex) {
            Label error = new Label("Could not update this request. Please try again.");
            error.getStyleClass().add("badge-danger");
            requestsBox.getChildren().addFirst(error);
            return;
        }
        loadRequests();
        if (MainController.getInstance() != null) {
            MainController.getInstance().showToast(approve ? "Resource request approved" : "Resource request rejected");
        }
    }
}
