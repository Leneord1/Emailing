package app.sentinel.presentation;

import app.sentinel.composition.CompositionRoot;
import app.sentinel.domain.AuditEvent;
import app.sentinel.domain.Compartment;
import app.sentinel.domain.EmailSummary;
import app.sentinel.domain.Rule;
import app.sentinel.domain.RuleField;
import app.sentinel.domain.RuleOperator;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public final class MainWindow extends BorderPane {
    private final MainViewModel viewModel;

    public MainWindow(CompositionRoot root) {
        this.viewModel = new MainViewModel(root);
        getStyleClass().add("root");
        setLeft(sidebar());
        setCenter(content());
        setBottom(statusBar());
    }

    private VBox sidebar() {
        Label brand = new Label("Sentinel");
        brand.getStyleClass().add("brand");
        Label provider = new Label(viewModel.providerLabel());
        provider.getStyleClass().add("muted");
        Button sync = new Button("Synchronize");
        sync.getStyleClass().add("nav-button");
        sync.setMaxWidth(Double.MAX_VALUE);
        sync.setOnAction(event -> viewModel.synchronize());
        Button connect = new Button("Connect Gmail");
        connect.getStyleClass().add("nav-button");
        connect.setMaxWidth(Double.MAX_VALUE);
        connect.setOnAction(event -> viewModel.connectGmail());
        VBox box = new VBox(10, brand, provider, sync, connect);
        box.getStyleClass().add("sidebar");
        return box;
    }

    private TabPane content() {
        TabPane tabs = new TabPane(
                tab("Inbox", inboxPane()),
                tab("Review", reviewPane()),
                tab("Compartments", compartmentsPane()),
                tab("Audit", auditPane()),
                tab("Settings", settingsPane())
        );
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return tabs;
    }

    private Tab tab(String title, javafx.scene.Node node) {
        return new Tab(title, node);
    }

    private BorderPane inboxPane() {
        TextField search = new TextField();
        search.setPromptText("Search sender, subject, or body");
        search.textProperty().bindBidirectional(viewModel.queryProperty());
        Button apply = new Button("Search");
        apply.setOnAction(event -> viewModel.refreshAll());
        HBox toolbar = new HBox(8, search, apply);
        HBox.setHgrow(search, Priority.ALWAYS);

        TableView<EmailSummary> table = emailTable(viewModel.emails());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            viewModel.selectedProperty().set(selected);
            if (selected != null) {
                viewModel.showDetail(selected.emailId());
            }
        });

        TextArea detail = new TextArea();
        detail.setEditable(false);
        detail.setWrapText(true);
        detail.textProperty().bind(viewModel.detailProperty());

        ComboBox<Compartment> compartmentBox = compartmentCombo();
        CheckBox createRule = new CheckBox("Create sender rule");
        Button approve = new Button("Approve");
        approve.setOnAction(event -> withSelection(table, summary -> viewModel.approve(summary.emailId())));
        Button correct = new Button("Correct");
        correct.setOnAction(event -> withSelection(table, summary -> {
            Compartment selected = compartmentBox.getValue();
            if (selected != null) {
                viewModel.correct(summary.emailId(), selected.id(), createRule.isSelected());
            }
        }));
        Button reclassify = new Button("Reclassify");
        reclassify.setOnAction(event -> withSelection(table, summary -> viewModel.reclassify(summary.emailId())));
        HBox actions = new HBox(8, approve, compartmentBox, correct, createRule, reclassify);

        VBox right = new VBox(8, detail, actions);
        VBox.setVgrow(detail, Priority.ALWAYS);
        SplitPane split = new SplitPane(table, right);
        split.setDividerPositions(0.55);

        BorderPane pane = new BorderPane();
        pane.setPadding(new Insets(12));
        pane.setTop(toolbar);
        pane.setCenter(split);
        BorderPane.setMargin(toolbar, new Insets(0, 0, 8, 0));
        return pane;
    }

    private BorderPane reviewPane() {
        TableView<EmailSummary> table = emailTable(viewModel.reviewQueue());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null) {
                viewModel.showDetail(selected.emailId());
            }
        });
        TextArea detail = new TextArea();
        detail.setEditable(false);
        detail.setWrapText(true);
        detail.textProperty().bind(viewModel.detailProperty());
        ComboBox<Compartment> compartmentBox = compartmentCombo();
        CheckBox createRule = new CheckBox("Create sender rule");
        Button approve = new Button("Approve");
        approve.setOnAction(event -> withSelection(table, summary -> viewModel.approve(summary.emailId())));
        Button correct = new Button("Correct");
        correct.setOnAction(event -> withSelection(table, summary -> {
            Compartment selected = compartmentBox.getValue();
            if (selected != null) {
                viewModel.correct(summary.emailId(), selected.id(), createRule.isSelected());
            }
        }));
        HBox actions = new HBox(8, approve, compartmentBox, correct, createRule);
        VBox right = new VBox(8, new Label("Review required"), detail, actions);
        VBox.setVgrow(detail, Priority.ALWAYS);
        SplitPane split = new SplitPane(table, right);
        split.setDividerPositions(0.5);
        BorderPane pane = new BorderPane(split);
        pane.setPadding(new Insets(12));
        return pane;
    }

    private VBox compartmentsPane() {
        TableView<Compartment> compartmentTable = new TableView<>(viewModel.compartments());
        TableColumn<Compartment, String> name = new TableColumn<>("Name");
        name.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().name()));
        TableColumn<Compartment, String> description = new TableColumn<>("Description");
        description.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().description()));
        compartmentTable.getColumns().addAll(name, description);
        compartmentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TextField newName = new TextField();
        newName.setPromptText("Compartment name");
        TextField newDescription = new TextField();
        newDescription.setPromptText("Description");
        Button addCompartment = new Button("Add compartment");
        addCompartment.setOnAction(event -> viewModel.createCompartment(newName.getText(), newDescription.getText()));

        TableView<Rule> ruleTable = new TableView<>(viewModel.rules());
        TableColumn<Rule, String> ruleName = new TableColumn<>("Rule");
        ruleName.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().name()));
        TableColumn<Rule, String> ruleValue = new TableColumn<>("Value");
        ruleValue.setCellValueFactory(data -> new ReadOnlyStringWrapper(
                data.getValue().field() + " " + data.getValue().operator() + " " + data.getValue().value()));
        ruleTable.getColumns().addAll(ruleName, ruleValue);
        ruleTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        ComboBox<Compartment> compartmentBox = compartmentCombo();
        ComboBox<RuleField> fieldBox = new ComboBox<>();
        fieldBox.getItems().addAll(RuleField.values());
        fieldBox.setValue(RuleField.SUBJECT);
        ComboBox<RuleOperator> operatorBox = new ComboBox<>();
        operatorBox.getItems().addAll(RuleOperator.values());
        operatorBox.setValue(RuleOperator.CONTAINS);
        TextField ruleValueField = new TextField();
        ruleValueField.setPromptText("Match value");
        Button addRule = new Button("Add rule");
        addRule.setOnAction(event -> {
            Compartment selected = compartmentBox.getValue();
            if (selected != null) {
                viewModel.addRule(selected.id(), ruleValueField.getText(), fieldBox.getValue(),
                        operatorBox.getValue(), ruleValueField.getText(), 50);
            }
        });

        VBox box = new VBox(10,
                new Label("Compartments"),
                compartmentTable,
                new HBox(8, newName, newDescription, addCompartment),
                new Label("Rules"),
                ruleTable,
                new HBox(8, compartmentBox, fieldBox, operatorBox, ruleValueField, addRule));
        box.setPadding(new Insets(12));
        VBox.setVgrow(compartmentTable, Priority.ALWAYS);
        VBox.setVgrow(ruleTable, Priority.ALWAYS);
        return box;
    }

    private VBox auditPane() {
        TableView<AuditEvent> table = new TableView<>();
        TableColumn<AuditEvent, String> time = new TableColumn<>("Time");
        time.setCellValueFactory(data -> new ReadOnlyStringWrapper(String.valueOf(data.getValue().timestamp())));
        TableColumn<AuditEvent, String> type = new TableColumn<>("Event");
        type.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().eventType()));
        TableColumn<AuditEvent, String> detail = new TableColumn<>("Detail");
        detail.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().detail()));
        table.getColumns().addAll(time, type, detail);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Button refresh = new Button("Refresh");
        refresh.setOnAction(event -> table.getItems().setAll(viewModel.recentAudit()));
        table.getItems().setAll(viewModel.recentAudit());
        VBox box = new VBox(8, refresh, table);
        box.setPadding(new Insets(12));
        VBox.setVgrow(table, Priority.ALWAYS);
        return box;
    }

    private VBox settingsPane() {
        CheckBox consent = new CheckBox("Allow external AI classification");
        consent.setSelected(viewModel.consentEnabled());
        CheckBox redact = new CheckBox("Redact sensitive data before external AI requests");
        redact.setSelected(viewModel.redactEnabled());
        PasswordField apiKey = new PasswordField();
        apiKey.setPromptText("API key (stored locally, encrypted)");
        TextField baseUrl = new TextField(viewModel.aiBaseUrl());
        TextField model = new TextField(viewModel.aiModel());
        Button save = new Button("Save AI settings");
        save.setOnAction(event -> viewModel.saveAiSettings(consent.isSelected(), redact.isSelected(),
                apiKey.getText(), baseUrl.getText(), model.getText()));
        Label help = new Label("Gmail uses read-only OAuth. Copy a Google desktop client_secret.json into %LOCALAPPDATA%\\Sentinel\\credentials. Demo mailbox is used until Gmail is connected.");
        help.setWrapText(true);
        help.getStyleClass().add("muted");
        VBox box = new VBox(10, help, consent, redact, new Label("API base URL"), baseUrl, new Label("Model"), model, apiKey, save);
        box.setPadding(new Insets(12));
        box.getStyleClass().add("content");
        return box;
    }

    private TableView<EmailSummary> emailTable(javafx.collections.ObservableList<EmailSummary> items) {
        TableView<EmailSummary> table = new TableView<>(items);
        TableColumn<EmailSummary, String> sender = new TableColumn<>("Sender");
        sender.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().sender()));
        TableColumn<EmailSummary, String> subject = new TableColumn<>("Subject");
        subject.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().subject()));
        TableColumn<EmailSummary, String> status = new TableColumn<>("Status");
        status.setCellValueFactory(data -> new ReadOnlyStringWrapper(String.valueOf(data.getValue().status())));
        TableColumn<EmailSummary, String> compartment = new TableColumn<>("Compartment");
        compartment.setCellValueFactory(data -> new ReadOnlyStringWrapper(
                data.getValue().compartmentName() == null ? "" : data.getValue().compartmentName()));
        table.getColumns().addAll(sender, subject, status, compartment);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        return table;
    }

    private ComboBox<Compartment> compartmentCombo() {
        ComboBox<Compartment> box = new ComboBox<>(viewModel.compartments());
        box.setPromptText("Compartment");
        box.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Compartment compartment) {
                return compartment == null ? "" : compartment.name();
            }

            @Override
            public Compartment fromString(String string) {
                return null;
            }
        });
        return box;
    }

    private void withSelection(TableView<EmailSummary> table, java.util.function.Consumer<EmailSummary> action) {
        EmailSummary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION, "Select an email first");
            alert.showAndWait();
            return;
        }
        action.accept(selected);
    }

    private HBox statusBar() {
        Label status = new Label();
        status.textProperty().bind(viewModel.statusProperty());
        HBox bar = new HBox(status);
        bar.getStyleClass().add("status-bar");
        return bar;
    }
}
