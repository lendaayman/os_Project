package gui;

import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import model.Process;
import model.ScheduleResult;
import scheduler.RoundRobinScheduler;
import scheduler.SRTFScheduler;
import scheduler.SJFScheduler;
import util.InputValidator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;

import static util.InputValidator.ProcessDraft;

public final class MainController {

  /** Table body grows with row count; cap height so many processes still scroll inside the table. */
  private static final double PROCESS_TABLE_ROW_HEIGHT = 27.0;
  private static final double PROCESS_TABLE_HEADER_HEIGHT = 32.0;
  private static final int PROCESS_TABLE_MIN_VISIBLE_ROWS = 4;
  private static final double PROCESS_TABLE_MAX_VIEW_HEIGHT = 720.0;

  private final TextField processIdField = new TextField();
  private final TextField arrivalTimeField = new TextField();
  private final TextField burstTimeField = new TextField();
  private final TextField timeQuantumField = new TextField();
  private final ComboBox<String> scenarioCombo = new ComboBox<>();

  private final ObservableList<ProcessRow> processRows = FXCollections.observableArrayList();
  private final TableView<ProcessRow> processTable = new TableView<>(processRows);

  private final ObservableList<ReadyQueueRow> readyQueueRows = FXCollections.observableArrayList();
  private final TableView<ReadyQueueRow> readyQueueTable = new TableView<>(readyQueueRows);

  private final GanttChartPanel ganttPanelRR = new GanttChartPanel("Round Robin Gantt Chart");
  private final GanttChartPanel ganttPanelSJF = new GanttChartPanel("SJF Gantt Chart");
  private final GanttChartPanel ganttPanelSRTF = new GanttChartPanel("SRTF Gantt Chart");
  private final ResultsTable resultsTableRR = new ResultsTable("Results Table - Round Robin");
  private final ResultsTable resultsTableSJF = new ResultsTable("Results Table - SJF");
  private final ResultsTable resultsTableSRTF = new ResultsTable("Results Table - SRTF");

  private final TextArea finalConclusionArea = new TextArea();
  private final TextArea finalAnalysisArea = new TextArea();
  private final Button generateConclusionBtn = new Button("Generate Required Conclusion");
  private final Button generateAnalysisBtn = new Button("Generate Required Analysis");
  private final Button addToWordBtn = new Button("Add to Word");
  private final GridPane comparisonGrid = new GridPane();
  private final AveragesComparisonChart averagesComparisonChart = new AveragesComparisonChart();
  private final Map<String, ScheduleResult> lastResultsByAlgorithm = new HashMap<>();

  private final RoundRobinScheduler rrScheduler = new RoundRobinScheduler();
  private final SJFScheduler sjfScheduler = new SJFScheduler();
  private final SRTFScheduler srtfScheduler = new SRTFScheduler();

  private final Parent root;

  public MainController() {
    this.root = buildView();
  }

  public Parent getView() {
    return root;
  }

  public Parent buildView() {
    BorderPane rootPane = new BorderPane();
    rootPane.setStyle("-fx-background-color: #f0f0f0;");

    Label appTitle = new Label("CPU Scheduling Comparator — Round Robin / SJF / SRTF");
    appTitle.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
    HBox titleBar = new HBox(appTitle);
    titleBar.setAlignment(Pos.CENTER_LEFT);
    titleBar.setPadding(new Insets(10, 14, 10, 14));
    titleBar.setStyle(
        "-fx-background-color: #e6e6e6; -fx-border-color: #cccccc; -fx-border-width: 0 0 1 0;");
    rootPane.setTop(titleBar);

    VBox left = new VBox(12);
    left.setPadding(new Insets(14));
    left.setFillWidth(true);
    left.setMaxWidth(Double.MAX_VALUE);
    left.setStyle(
        "-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #d0d0d0; "
            + "-fx-border-radius: 10; -fx-border-width: 1;");

    left.getChildren().add(buildInputPanel());
    left.getChildren().add(buildProcessTablePanel());
    left.getChildren().add(buildActionButtonsPanel());

    // Right side sections in vertical order (better readability)
    SplitPane ganttSplit = new SplitPane();
    ganttSplit.setOrientation(Orientation.HORIZONTAL);
    ganttSplit.setDividerPositions(0.33, 0.66);
    ganttSplit.getItems().addAll(ganttPanelRR, ganttPanelSJF, ganttPanelSRTF);
    ganttSplit.setPrefHeight(320);
    for (GanttChartPanel p : List.of(ganttPanelRR, ganttPanelSJF, ganttPanelSRTF)) {
      p.setMinWidth(300);
    }

    VBox rrQueueBox = new VBox(8);
    configureReadyQueueTable();
    readyQueueTable.setMinHeight(320);
    readyQueueTable.setPrefHeight(320);
    rrQueueBox
        .getChildren()
        .addAll(wrapSectionTitle("RR ready queue (tick timeline)"), readyQueueTable);

    SplitPane resultsSplit = new SplitPane();
    resultsSplit.setOrientation(Orientation.HORIZONTAL);
    resultsSplit.setDividerPositions(0.33, 0.66);
    resultsSplit.getItems().addAll(resultsTableRR, resultsTableSJF, resultsTableSRTF);
    resultsSplit.setPrefHeight(260);

    VBox comparisonCard = new VBox(8);
    comparisonCard
        .getChildren()
        .addAll(wrapSectionTitle("Comparison summary"), buildComparisonSummaryPanel());
    comparisonCard.setStyle(
        "-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #d0d0d0; "
            + "-fx-border-radius: 10; -fx-border-width: 1; -fx-padding: 12;");

    VBox rightContent =
        new VBox(
            14,
            rrQueueBox,
            ganttSplit,
            resultsSplit,
            comparisonCard,
            buildConclusionAndAnalysisPanel());
    rightContent.setPadding(new Insets(8));
    rightContent.setFillWidth(true);

    // Full-width column: inputs on top, then all visualizations below (scroll top → bottom).
    VBox simulationColumn = new VBox(16, left, rightContent);
    simulationColumn.setPadding(new Insets(8, 12, 12, 12));
    simulationColumn.setFillWidth(true);

    ScrollPane simulationScroll = new ScrollPane(simulationColumn);
    simulationScroll.setFitToWidth(true);
    simulationScroll.setFitToHeight(false);
    simulationScroll.setPannable(true);
    simulationScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    simulationScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    simulationScroll.setStyle("-fx-background: #f0f0f0; -fx-background-color: #f0f0f0;");

    TabPane tabPane = new TabPane();
    tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
    tabPane.setStyle("-fx-background-color: #f0f0f0;");

    Tab simulationTab = new Tab("Simulation", simulationScroll);
    simulationTab.setStyle("-fx-font-weight: bold;");

    Label compHint =
        new Label(
            "Visual comparison of average WT, TAT, and RT across algorithms (same workload).");
    compHint.setWrapText(true);
    compHint.setStyle("-fx-text-fill: #555555; -fx-font-size: 12px;");
    VBox comparisonTabRoot = new VBox(12, averagesComparisonChart, compHint);
    comparisonTabRoot.setPadding(new Insets(8));
    ScrollPane comparisonScroll = new ScrollPane(comparisonTabRoot);
    comparisonScroll.setFitToWidth(true);
    comparisonScroll.setStyle("-fx-background: #f0f0f0; -fx-background-color: #f0f0f0;");
    Tab comparisonTab = new Tab("Comparison chart", comparisonScroll);

    tabPane.getTabs().addAll(simulationTab, comparisonTab);
    tabPane
        .getSelectionModel()
        .selectedItemProperty()
        .addListener(
            (obs, prev, sel) -> {
              if (sel == comparisonTab && lastResultsByAlgorithm.containsKey("Round Robin")) {
                averagesComparisonChart.update(
                    lastResultsByAlgorithm.get("Round Robin"),
                    lastResultsByAlgorithm.get("SJF"),
                    lastResultsByAlgorithm.get("SRTF"));
              }
            });
    BorderPane.setMargin(tabPane, Insets.EMPTY);
    rootPane.setCenter(tabPane);

    finalConclusionArea.setEditable(false);
    finalConclusionArea.setWrapText(true);
    finalAnalysisArea.setEditable(false);
    finalAnalysisArea.setWrapText(true);

    return rootPane;
  }

  private static Label wrapSectionTitle(String text) {
    Label l = new Label(text);
    l.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #333333;");
    return l;
  }

  private GridPane buildComparisonSummaryPanel() {
    comparisonGrid.getChildren().clear();
    comparisonGrid.getColumnConstraints().clear();
    comparisonGrid.setHgap(12);
    comparisonGrid.setVgap(8);
    comparisonGrid.setPadding(new Insets(4, 0, 0, 0));

    comparisonGrid.add(new Label("Metric"), 0, 0);
    comparisonGrid.add(new Label("Round Robin"), 1, 0);
    comparisonGrid.add(new Label("SJF"), 2, 0);
    comparisonGrid.add(new Label("SRTF"), 3, 0);

    comparisonGrid.add(new Label("Average WT"), 0, 1);
    comparisonGrid.add(new Label("-"), 1, 1);
    comparisonGrid.add(new Label("-"), 2, 1);
    comparisonGrid.add(new Label("-"), 3, 1);

    comparisonGrid.add(new Label("Average TAT"), 0, 2);
    comparisonGrid.add(new Label("-"), 1, 2);
    comparisonGrid.add(new Label("-"), 2, 2);
    comparisonGrid.add(new Label("-"), 3, 2);

    comparisonGrid.add(new Label("Average RT"), 0, 3);
    comparisonGrid.add(new Label("-"), 1, 3);
    comparisonGrid.add(new Label("-"), 2, 3);
    comparisonGrid.add(new Label("-"), 3, 3);

    for (int i = 0; i < 4; i++) {
      comparisonGrid.getColumnConstraints().add(new ColumnConstraints());
    }

    VBox box = new VBox(8, comparisonGrid);
    return (GridPane) box.getChildren().get(0);
  }

  private VBox buildConclusionAndAnalysisPanel() {
    Label conclusionTitle = new Label("Final Conclusion");
    conclusionTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
    finalConclusionArea.setPrefRowCount(9);
    finalConclusionArea.setPrefHeight(280);
    finalConclusionArea.setText("Run simulation, then press the button to generate required conclusion.");
    generateConclusionBtn.setOnAction(e -> onGenerateRequiredConclusion());
    generateConclusionBtn.setDisable(true);
    VBox.setVgrow(finalConclusionArea, Priority.ALWAYS);
    VBox conclusionBox = new VBox(8, conclusionTitle, finalConclusionArea, generateConclusionBtn);
    conclusionBox.setPadding(new Insets(12));
    conclusionBox.setStyle(
        "-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #d0d0d0; "
            + "-fx-border-radius: 10; -fx-border-width: 1;");

    Label analysisTitle = new Label("Final Analysis");
    analysisTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
    finalAnalysisArea.setPrefRowCount(10);
    finalAnalysisArea.setPrefHeight(320);
    finalAnalysisArea.setText("Run simulation, then press the button to generate required analysis.");
    generateAnalysisBtn.setOnAction(e -> onGenerateRequiredAnalysis());
    generateAnalysisBtn.setDisable(true);
    addToWordBtn.setOnAction(e -> onAddToWord());
    addToWordBtn.setDisable(true);
    VBox.setVgrow(finalAnalysisArea, Priority.ALWAYS);
    HBox analysisButtons = new HBox(10, generateAnalysisBtn, addToWordBtn);
    VBox analysisBox = new VBox(8, analysisTitle, finalAnalysisArea, analysisButtons);
    analysisBox.setPadding(new Insets(12));
    analysisBox.setStyle(
        "-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #d0d0d0; "
            + "-fx-border-radius: 10; -fx-border-width: 1;");

    return new VBox(12, conclusionBox, analysisBox);
  }

  private VBox buildInputPanel() {
    Label title = new Label("Input Panel");
    title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

    GridPane form = new GridPane();
    form.setHgap(10);
    form.setVgap(10);

    processIdField.setPromptText("e.g., P1");
    arrivalTimeField.setPromptText("e.g., 0");
    burstTimeField.setPromptText("e.g., 6");
    timeQuantumField.setPromptText("e.g., 3");

    form.add(new Label("Process ID:"), 0, 0);
    form.add(processIdField, 1, 0);

    form.add(new Label("Arrival Time:"), 0, 1);
    form.add(arrivalTimeField, 1, 1);

    form.add(new Label("Burst Time:"), 0, 2);
    form.add(burstTimeField, 1, 2);

    form.add(new Label("Time Quantum (RR):"), 0, 3);
    form.add(timeQuantumField, 1, 3);

    scenarioCombo.getItems().setAll(
        "Scenario A - Basic mixed workload",
        "Scenario B - Short-job-heavy case",
        "Scenario C - Burst vs priority conflict",
        "Scenario D - Fairness/starvation sensitive",
        "Scenario E - Validation case"
    );
    scenarioCombo.setPromptText("Choose scenario...");

    Button loadScenarioBtn = new Button("Load Scenario");
    loadScenarioBtn.setOnAction(e -> applySelectedScenario());

    form.add(new Label("Preset Scenario:"), 0, 4);
    form.add(scenarioCombo, 1, 4);
    form.add(loadScenarioBtn, 1, 5);

    VBox box = new VBox(10, title, form);
    box.setPadding(new Insets(8));
    box.setMaxWidth(350);
    return box;
  }

  private void applySelectedScenario() {
    String selected = scenarioCombo.getValue();
    if (selected == null || selected.isBlank()) {
      Alert alert = new Alert(Alert.AlertType.INFORMATION);
      alert.setTitle("Scenario Selection");
      alert.setHeaderText("No scenario selected");
      alert.setContentText("Please choose a scenario first.");
      alert.showAndWait();
      return;
    }

    clearAll();

    if (selected.startsWith("Scenario A")) {
      // Basic mixed workload
      processRows.add(new ProcessRow("P1", "0", "6"));
      processRows.add(new ProcessRow("P2", "1", "4"));
      processRows.add(new ProcessRow("P3", "2", "2"));
      processRows.add(new ProcessRow("P4", "3", "5"));
      timeQuantumField.setText("3");
      return;
    }

    if (selected.startsWith("Scenario B")) {
      // Short-job-heavy case
      processRows.add(new ProcessRow("P1", "0", "1"));
      processRows.add(new ProcessRow("P2", "0", "2"));
      processRows.add(new ProcessRow("P3", "1", "1"));
      processRows.add(new ProcessRow("P4", "2", "3"));
      processRows.add(new ProcessRow("P5", "3", "1"));
      timeQuantumField.setText("2");
      return;
    }

    if (selected.startsWith("Scenario C")) {
      // Burst/priority conflict style setup (priority not implemented in this simulator).
      processRows.add(new ProcessRow("P1", "0", "12")); // long burst (would be high priority in priority schedulers)
      processRows.add(new ProcessRow("P2", "1", "2"));  // short burst (would be low priority in priority schedulers)
      processRows.add(new ProcessRow("P3", "2", "3"));
      processRows.add(new ProcessRow("P4", "3", "4"));
      timeQuantumField.setText("3");
      return;
    }

    if (selected.startsWith("Scenario D")) {
      // Starvation/fairness sensitive case
      processRows.add(new ProcessRow("P1", "0", "20"));
      processRows.add(new ProcessRow("P2", "1", "2"));
      processRows.add(new ProcessRow("P3", "2", "3"));
      processRows.add(new ProcessRow("P4", "3", "1"));
      timeQuantumField.setText("4");
      return;
    }

    if (selected.startsWith("Scenario E")) {
      // Validation case with intentionally invalid inputs.
      processRows.add(new ProcessRow("", "0", "5"));      // invalid: missing process id
      processRows.add(new ProcessRow("P2", "-1", "3"));   // invalid: negative arrival
      processRows.add(new ProcessRow("P3", "2", "0"));    // invalid: non-positive burst
      timeQuantumField.setText("0");                      // invalid: non-positive quantum
      Alert alert = new Alert(Alert.AlertType.INFORMATION);
      alert.setTitle("Scenario D Loaded");
      alert.setHeaderText("Validation case is ready");
      alert.setContentText("Press Run Simulation to see validation behavior.");
      alert.showAndWait();
    }
  }

  private VBox buildProcessTablePanel() {
    Label title = new Label("Process input table");
    title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

    processTable.setEditable(true);
    processTable.setStyle("-fx-border-color: #d0d0d0; -fx-background-radius: 6;");

    TableColumn<ProcessRow, String> idCol = new TableColumn<>("Process ID");
    idCol.setCellValueFactory(cell -> cell.getValue().processIdProperty());
    idCol.setCellFactory(TextFieldTableCell.forTableColumn());
    idCol.setPrefWidth(120);

    TableColumn<ProcessRow, String> arrivalCol = new TableColumn<>("Arrival Time");
    arrivalCol.setCellValueFactory(cell -> cell.getValue().arrivalTimeProperty());
    arrivalCol.setCellFactory(TextFieldTableCell.forTableColumn());
    arrivalCol.setPrefWidth(120);

    TableColumn<ProcessRow, String> burstCol = new TableColumn<>("Burst Time");
    burstCol.setCellValueFactory(cell -> cell.getValue().burstTimeProperty());
    burstCol.setCellFactory(TextFieldTableCell.forTableColumn());
    burstCol.setPrefWidth(120);

    processTable.getColumns().addAll(idCol, arrivalCol, burstCol);
    processTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

    attachProcessTableDynamicHeight();

    VBox box = new VBox(8, title, processTable);
    box.setPadding(new Insets(8));
    box.setMaxWidth(Double.MAX_VALUE);
    return box;
  }

  /**
   * Keeps the process input table height in sync with {@link #processRows}: more rows ⇒ taller
   * table (like a spreadsheet), up to {@link #PROCESS_TABLE_MAX_VIEW_HEIGHT} then internal scroll.
   */
  private void attachProcessTableDynamicHeight() {
    processTable.setFixedCellSize(PROCESS_TABLE_ROW_HEIGHT);
    InvalidationListener syncHeight =
        o -> {
          int n = processRows.size();
          int bodyRows = Math.max(PROCESS_TABLE_MIN_VISIBLE_ROWS, n);
          double h =
              PROCESS_TABLE_HEADER_HEIGHT + bodyRows * PROCESS_TABLE_ROW_HEIGHT + 10;
          h = Math.min(h, PROCESS_TABLE_MAX_VIEW_HEIGHT);
          processTable.setMinHeight(h);
          processTable.setPrefHeight(h);
          processTable.setMaxHeight(h);
        };
    processRows.addListener((ListChangeListener<? super ProcessRow>) c -> syncHeight.invalidated(null));
    syncHeight.invalidated(null);
  }

  private void configureReadyQueueTable() {
    readyQueueTable.setEditable(false);
    readyQueueTable.setStyle("-fx-border-color: #d0d0d0; -fx-background-radius: 6;");
    Label ph = new Label("Run simulation to show Round Robin queue state (CPU + waiting line).");
    ph.setStyle("-fx-text-fill: #607d8b;");
    readyQueueTable.setPlaceholder(ph);
    TableColumn<ReadyQueueRow, String> tickCol = new TableColumn<>("Time");
    tickCol.setCellValueFactory(cell -> cell.getValue().timeTickProperty());
    tickCol.setPrefWidth(72);

    TableColumn<ReadyQueueRow, String> queueCol = new TableColumn<>("CPU → Ready queue (in order)");
    queueCol.setCellValueFactory(
        cell -> {
          ReadyQueueRow r = cell.getValue();
          return new ReadOnlyStringWrapper(r == null ? "" : r.getQueueSummaryText());
        });
    queueCol.setPrefWidth(720);
    queueCol.setCellFactory(
        col ->
            new TableCell<ReadyQueueRow, String>() {
              @Override
              protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                if (empty || getTableRow() == null) {
                  setGraphic(null);
                  setText(null);
                  return;
                }
                ReadyQueueRow row = getTableRow().getItem();
                if (row == null) {
                  setGraphic(null);
                  return;
                }
                setText(null);
                setGraphic(buildQueueStateGraphic(row.getQueueOrder()));
              }
            });

    readyQueueTable.getColumns().setAll(tickCol, queueCol);
    readyQueueTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
  }

  /** Visual row: left = process on CPU, then arrows to waiting processes (same colors as Gantt). */
  private static HBox buildQueueStateGraphic(List<String> order) {
    HBox box = new HBox(6);
    box.setAlignment(Pos.CENTER_LEFT);

    if (order.isEmpty()) {
      Label idle = new Label("CPU idle · ready queue empty");
      idle.setStyle("-fx-text-fill: #78909c; -fx-font-style: italic;");
      box.getChildren().add(idle);
      return box;
    }

    for (int i = 0; i < order.size(); i++) {
      if (i > 0) {
        Label arrow = new Label("→");
        arrow.setStyle("-fx-text-fill: #90a4ae; -fx-font-weight: bold;");
        box.getChildren().add(arrow);
      }
      String pid = order.get(i);
      Color fill = ProcessColorPalette.fillForBlock(pid);
      Color fg = ProcessColorPalette.textColorForGanttFill(fill);
      Label chip = new Label(pid);
      String border =
          i == 0
              ? "-fx-border-width: 2; -fx-border-color: #37474f;"
              : "-fx-border-width: 1; -fx-border-color: #546e7a;";
      chip.setStyle(
          "-fx-background-color: "
              + ProcessColorPalette.cssRgb(fill)
              + "; -fx-text-fill: "
              + ProcessColorPalette.cssRgb(fg)
              + "; -fx-padding: 4 10; -fx-background-radius: 6; -fx-font-weight: bold; "
              + border);
      box.getChildren().add(chip);
      if (i == 0) {
        Label tag = new Label("on CPU");
        tag.setStyle("-fx-font-size: 10px; -fx-text-fill: #455a64;");
        box.getChildren().add(tag);
      }
    }
    return box;
  }

  private HBox buildActionButtonsPanel() {
    Button addBtn = new Button("Add Process");
    Button removeBtn = new Button("Remove Selected");
    Button runBtn = new Button("Run Simulation");
    Button clearBtn = new Button("Clear All");

    addBtn.setOnAction(e -> addProcessFromForm());
    removeBtn.setOnAction(e -> removeSelected());
    clearBtn.setOnAction(e -> clearAll());
    runBtn.setOnAction(e -> runSimulation());

    String base = "-fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 9 14; -fx-background-radius: 6;";
    String secondary = base + "-fx-background-color: #eceff1; -fx-text-fill: #37474f; -fx-border-color: #b0bec5; -fx-border-radius: 6;";
    addBtn.setStyle(secondary);
    removeBtn.setStyle(secondary);
    runBtn.setStyle(
        base
            + "-fx-background-color: #1976d2; -fx-text-fill: white; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.15), 4, 0, 0, 1);");
    clearBtn.setStyle(base + "-fx-background-color: #c62828; -fx-text-fill: white;");

    addBtn.setMinWidth(150);
    removeBtn.setMinWidth(170);
    runBtn.setMinWidth(170);
    clearBtn.setMinWidth(130);

    HBox box = new HBox(12, addBtn, removeBtn, runBtn, clearBtn);
    box.setAlignment(Pos.CENTER_LEFT);
    box.setPadding(new Insets(8));
    return box;
  }

  private void addProcessFromForm() {
    processRows.add(new ProcessRow(
        processIdField.getText(),
        arrivalTimeField.getText(),
        burstTimeField.getText()
    ));
  }

  private void removeSelected() {
    ProcessRow selected = processTable.getSelectionModel().getSelectedItem();
    if (selected != null) {
      processRows.remove(selected);
    }
  }

  private void clearAll() {
    processRows.clear();
    readyQueueRows.clear();
    resultsTableRR.setScheduleResult(null);
    resultsTableSJF.setScheduleResult(null);
    resultsTableSRTF.setScheduleResult(null);
    ganttPanelRR.setScheduleResult(null);
    ganttPanelSJF.setScheduleResult(null);
    ganttPanelSRTF.setScheduleResult(null);
    lastResultsByAlgorithm.clear();
    generateConclusionBtn.setDisable(true);
    generateAnalysisBtn.setDisable(true);
    addToWordBtn.setDisable(true);
    buildComparisonSummaryPanel();
    averagesComparisonChart.update(null, null, null);
    finalConclusionArea.setText("Run simulation, then press the button to generate required conclusion.");
    finalAnalysisArea.setText("Run simulation, then press the button to generate required analysis.");
  }

  private void runSimulation() {
    try {
      List<ProcessDraft> drafts = new ArrayList<>();
      for (ProcessRow row : processRows) {
        drafts.add(new ProcessDraft(row.getProcessId(), row.getArrivalTime(), row.getBurstTime()));
      }

      InputValidator.ValidationResult validation = InputValidator.validateForSimulation(
          drafts,
          timeQuantumField.getText()
      );

      if (!validation.isValid()) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Input Validation Error");
        alert.setHeaderText("Fix the following issues:");
        alert.setContentText(String.join("\n", validation.getErrors()));
        alert.showAndWait();
        return;
      }

      int quantum = validation.getTimeQuantum();
      List<Process> processes = validation.getProcesses();

      ScheduleResult rr = rrScheduler.schedule(processes, quantum);
      ScheduleResult sjf = sjfScheduler.schedule(processes, quantum);
      ScheduleResult srtf = srtfScheduler.schedule(processes, quantum);
      lastResultsByAlgorithm.clear();
      lastResultsByAlgorithm.put("Round Robin", rr);
      lastResultsByAlgorithm.put("SJF", sjf);
      lastResultsByAlgorithm.put("SRTF", srtf);
      generateConclusionBtn.setDisable(false);
      generateAnalysisBtn.setDisable(false);
      addToWordBtn.setDisable(false);

      ganttPanelRR.setScheduleResult(rr);
      ganttPanelSJF.setScheduleResult(sjf);
      ganttPanelSRTF.setScheduleResult(srtf);

      // RR ready queue view
      readyQueueRows.clear();
      for (ScheduleResult.ReadyQueueSnapshot snap : rr.getReadyQueueSnapshots()) {
        readyQueueRows.add(
            new ReadyQueueRow("t = " + snap.getTimeTick(), snap.getQueueProcessIds()));
      }

      resultsTableRR.setScheduleResult(rr);
      resultsTableSJF.setScheduleResult(sjf);
      resultsTableSRTF.setScheduleResult(srtf);

      updateComparison(rr, sjf, srtf);
      finalConclusionArea.setText("Simulation completed. Press \"Generate Required Conclusion\".");
      finalAnalysisArea.setText("Simulation completed. Press \"Generate Required Analysis\".");

    } catch (Exception ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Simulation Error");
      alert.setHeaderText("The simulation could not be completed.");
      alert.setContentText(ex.getMessage());
      alert.showAndWait();
    }
  }

  private void updateComparison(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    // We placed placeholders in known rows; update the Labels at indices.
    // comparisonGrid layout:
    // row 2: Average WT
    // row 3: Average TAT
    // row 4: Average RT
    for (javafx.scene.Node node : comparisonGrid.getChildren()) {
      if (node instanceof Label label) {
        // no-op; we locate by their grid positions below
      }
    }

    // Grid rows: 1=WT, 2=TAT, 3=RT (after header row 0)
    setGridValue(1, 1, format2(rr.getAverageWaitingTime()));
    setGridValue(2, 1, format2(sjf.getAverageWaitingTime()));
    setGridValue(3, 1, format2(srtf.getAverageWaitingTime()));
    setGridValue(1, 2, format2(rr.getAverageTurnaroundTime()));
    setGridValue(2, 2, format2(sjf.getAverageTurnaroundTime()));
    setGridValue(3, 2, format2(srtf.getAverageTurnaroundTime()));
    setGridValue(1, 3, format2(rr.getAverageResponseTime()));
    setGridValue(2, 3, format2(sjf.getAverageResponseTime()));
    setGridValue(3, 3, format2(srtf.getAverageResponseTime()));

    averagesComparisonChart.update(rr, sjf, srtf);
  }

  private void setGridValue(int col, int row, String value) {
    for (javafx.scene.Node node : comparisonGrid.getChildren()) {
      Integer c = GridPane.getColumnIndex(node);
      Integer r = GridPane.getRowIndex(node);
      if (c != null && r != null && c == col && r == row && node instanceof Label label) {
        label.setText(value);
        return;
      }
    }
  }

  private static String format2(double v) {
    return String.format(Locale.US, "%.2f", v);
  }

  private String generateConclusion(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    double rrAvgWT = rr.getAverageWaitingTime();
    double sjfAvgWT = sjf.getAverageWaitingTime();
    double srtfAvgWT = srtf.getAverageWaitingTime();
    double rrAvgRT = rr.getAverageResponseTime();
    double sjfAvgRT = sjf.getAverageResponseTime();
    double srtfAvgRT = srtf.getAverageResponseTime();

    int rrSpread = wtSpread(rr);
    int sjfSpread = wtSpread(sjf);
    int srtfSpread = wtSpread(srtf);

    String wtWinner = minName(rrAvgWT, "Round Robin", sjfAvgWT, "SJF", srtfAvgWT, "SRTF");
    String rtWinner = minName(rrAvgRT, "Round Robin", sjfAvgRT, "SJF", srtfAvgRT, "SRTF");
    String fairnessWinner = minName(rrSpread, "Round Robin", sjfSpread, "SJF", srtfSpread, "SRTF");
    String recommended = chooseRecommendation(
        rrAvgWT, sjfAvgWT, srtfAvgWT,
        rrAvgRT, sjfAvgRT, srtfAvgRT,
        rrSpread, sjfSpread, srtfSpread
    );

    String reason;
    if ("Round Robin".equals(recommended)) {
      reason = "it balances fairness (waiting-time spread) with good average waiting and response times for this workload";
    } else if ("SRTF".equals(recommended)) {
      reason = "it dynamically preempts longer jobs and usually minimizes waiting and response times for mixed workloads";
    } else {
      reason = "it achieves better efficiency on this workload by reducing average waiting/response time despite its non-preemptive nature";
    }

    StringBuilder sb = new StringBuilder();
    sb.append("Based on the simulation results:\n\n");
    sb.append("Average WT: RR=")
        .append(format2(rrAvgWT))
        .append(" vs SJF=")
        .append(format2(sjfAvgWT))
        .append(" vs SRTF=")
        .append(format2(srtfAvgWT))
        .append(" \u2192 ")
        .append(wtWinner)
        .append(" performed better\n");

    sb.append("Average RT: RR=")
        .append(format2(rrAvgRT))
        .append(" vs SJF=")
        .append(format2(sjfAvgRT))
        .append(" vs SRTF=")
        .append(format2(srtfAvgRT))
        .append(" \u2192 ")
        .append(rtWinner)
        .append(" had faster first response\n");

    sb.append("Fairness (max-min WT spread): RR=")
        .append(rrSpread)
        .append(" vs SJF=")
        .append(sjfSpread)
        .append(" vs SRTF=")
        .append(srtfSpread)
        .append(" \u2192 ")
        .append(fairnessWinner)
        .append(" was more fair\n");

    sb.append("Recommendation: ")
        .append(recommended)
        .append(" is recommended for this workload because ")
        .append(reason)
        .append(".\n");

    return sb.toString();
  }

  private void onGenerateRequiredConclusion() {
    if (lastResultsByAlgorithm.isEmpty()) {
      finalConclusionArea.setText("Please run simulation first.");
      return;
    }
    ScheduleResult rr = lastResultsByAlgorithm.get("Round Robin");
    ScheduleResult sjf = lastResultsByAlgorithm.get("SJF");
    ScheduleResult srtf = lastResultsByAlgorithm.get("SRTF");
    finalConclusionArea.setText(generateRequiredConclusion(rr, sjf, srtf));
  }

  private void onGenerateRequiredAnalysis() {
    if (lastResultsByAlgorithm.isEmpty()) {
      finalAnalysisArea.setText("Please run simulation first.");
      return;
    }
    ScheduleResult rr = lastResultsByAlgorithm.get("Round Robin");
    ScheduleResult sjf = lastResultsByAlgorithm.get("SJF");
    ScheduleResult srtf = lastResultsByAlgorithm.get("SRTF");
    finalAnalysisArea.setText(generateRequiredAnalysis(rr, sjf, srtf));
  }

  private String generateRequiredConclusion(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    String bestOverall = chooseRecommendation(
        rr.getAverageWaitingTime(), sjf.getAverageWaitingTime(), srtf.getAverageWaitingTime(),
        rr.getAverageResponseTime(), sjf.getAverageResponseTime(), srtf.getAverageResponseTime(),
        wtSpread(rr), wtSpread(sjf), wtSpread(srtf)
    );

    String bestWt = minName(rr.getAverageWaitingTime(), "Round Robin", sjf.getAverageWaitingTime(), "SJF", srtf.getAverageWaitingTime(), "SRTF");
    String bestTat = minName(rr.getAverageTurnaroundTime(), "Round Robin", sjf.getAverageTurnaroundTime(), "SJF", srtf.getAverageTurnaroundTime(), "SRTF");
    String bestRt = minName(rr.getAverageResponseTime(), "Round Robin", sjf.getAverageResponseTime(), "SJF", srtf.getAverageResponseTime(), "SRTF");
    String fairest = minName(wtSpread(rr), "Round Robin", wtSpread(sjf), "SJF", wtSpread(srtf), "SRTF");

    String tradeOff = "Efficiency prefers lower average waiting/turnaround/response times, while urgency prefers faster reaction to newly arrived or short jobs. "
        + "In this workload, SRTF usually improves urgency by preempting long CPU bursts, but Round Robin can still be preferred when balanced fairness is needed.";

    return "Required Conclusion:\n\n"
        + "- Better overall algorithm on this dataset: " + bestOverall + ".\n"
        + "- Metric winners: WT -> " + bestWt + ", TAT -> " + bestTat + ", RT -> " + bestRt + ".\n"
        + "- Trade-off between efficiency and urgency: " + tradeOff + "\n"
        + "- Fairer in practice (lower WT spread): " + fairest + ".";
  }

  private String generateRequiredAnalysis(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    String lowerWt = minName(rr.getAverageWaitingTime(), "Round Robin", sjf.getAverageWaitingTime(), "SJF", srtf.getAverageWaitingTime(), "SRTF");
    String lowerTat = minName(rr.getAverageTurnaroundTime(), "Round Robin", sjf.getAverageTurnaroundTime(), "SJF", srtf.getAverageTurnaroundTime(), "SRTF");
    boolean sjfShortJobs = sjf.getAverageWaitingTime() <= rr.getAverageWaitingTime() || sjf.getAverageWaitingTime() <= srtf.getAverageWaitingTime();

    int maxSpread = Math.max(wtSpread(rr), Math.max(wtSpread(sjf), wtSpread(srtf)));
    String starvationNote = maxSpread > 20
        ? "Noticeable unfair delay appeared for some processes (high waiting-time spread)."
        : "No severe starvation appeared in this run, but some delay differences still exist.";

    String recommendation = chooseRecommendation(
        rr.getAverageWaitingTime(), sjf.getAverageWaitingTime(), srtf.getAverageWaitingTime(),
        rr.getAverageResponseTime(), sjf.getAverageResponseTime(), srtf.getAverageResponseTime(),
        wtSpread(rr), wtSpread(sjf), wtSpread(srtf)
    );

    return "Required Analysis Questions:\n\n"
        + "1) Which algorithm gave lower average waiting time?\n"
        + "-> " + lowerWt + ".\n\n"
        + "2) Which algorithm gave lower average turnaround time?\n"
        + "-> " + lowerTat + ".\n\n"
        + "3) Did SJF favor short jobs more strongly?\n"
        + "-> " + (sjfShortJobs ? "Yes, SJF behavior indicates stronger short-job preference." : "Not strongly in this dataset.") + "\n\n"
        + "4) Did Priority Scheduling favor urgent processes more strongly?\n"
        + "-> Priority Scheduling is not implemented in this simulator run, so this cannot be measured directly.\n\n"
        + "5) Was any starvation or unfair delay observed?\n"
        + "-> " + starvationNote + "\n\n"
        + "6) Which algorithm would you recommend for the tested workload, and why?\n"
        + "-> " + recommendation + ", because it gave the best balance between efficiency metrics and fairness for this dataset.";
  }

  private void onAddToWord() {
    if (lastResultsByAlgorithm.isEmpty()) {
      Alert alert = new Alert(Alert.AlertType.INFORMATION);
      alert.setTitle("No Data");
      alert.setHeaderText("Run simulation first");
      alert.setContentText("Please run the simulation before exporting to Word.");
      alert.showAndWait();
      return;
    }

    FileChooser chooser = new FileChooser();
    chooser.setTitle("Save Report to Word");
    chooser.setInitialFileName("scheduling-report.docx");
    chooser.getExtensionFilters().add(
        new FileChooser.ExtensionFilter("Word Document (*.docx)", "*.docx")
    );
    Window window = root.getScene() == null ? null : root.getScene().getWindow();
    java.io.File selected = chooser.showSaveDialog(window);
    if (selected == null) return;

    try {
      exportWordReport(Path.of(selected.toURI()));
      Alert ok = new Alert(Alert.AlertType.INFORMATION);
      ok.setTitle("Export Complete");
      ok.setHeaderText("Report exported successfully");
      ok.setContentText("Saved to: " + selected.getAbsolutePath());
      ok.showAndWait();
    } catch (IOException ex) {
      Alert err = new Alert(Alert.AlertType.ERROR);
      err.setTitle("Export Failed");
      err.setHeaderText("Could not save the Word file");
      err.setContentText(ex.getMessage());
      err.showAndWait();
    }
  }

  private void exportWordReport(java.nio.file.Path outputPath) throws IOException {
    ScheduleResult rr = lastResultsByAlgorithm.get("Round Robin");
    ScheduleResult sjf = lastResultsByAlgorithm.get("SJF");
    ScheduleResult srtf = lastResultsByAlgorithm.get("SRTF");

    String conclusionText = getConclusionForExport(rr, sjf, srtf);
    String analysisText = getAnalysisForExport(rr, sjf, srtf);

    try (XWPFDocument doc = new XWPFDocument()) {
      addHeading(doc, "Scheduling Comparison Report", 20, true);
      addParagraph(doc, "Scenario: " + (scenarioCombo.getValue() == null ? "Custom" : scenarioCombo.getValue()), true);
      addParagraph(doc, "Time Quantum (RR): " + timeQuantumField.getText(), false);

      addHeading(doc, "Input Processes", 14, false);
      XWPFTable inputTable = doc.createTable(processRows.size() + 1, 3);
      setCell(inputTable.getRow(0), 0, "Process ID", true);
      setCell(inputTable.getRow(0), 1, "Arrival", true);
      setCell(inputTable.getRow(0), 2, "Burst", true);
      for (int i = 0; i < processRows.size(); i++) {
        ProcessRow row = processRows.get(i);
        XWPFTableRow tableRow = inputTable.getRow(i + 1);
        setCell(tableRow, 0, row.getProcessId(), false);
        setCell(tableRow, 1, row.getArrivalTime(), false);
        setCell(tableRow, 2, row.getBurstTime(), false);
      }

      addHeading(doc, "Per-Algorithm Metrics", 14, false);
      addAlgorithmTable(doc, "Round Robin", rr);
      addAlgorithmTable(doc, "SJF", sjf);
      addAlgorithmTable(doc, "SRTF", srtf);

      addHeading(doc, "Comparison Summary", 14, false);
      XWPFTable summary = doc.createTable(4, 4);
      setCell(summary.getRow(0), 0, "Metric", true);
      setCell(summary.getRow(0), 1, "RR", true);
      setCell(summary.getRow(0), 2, "SJF", true);
      setCell(summary.getRow(0), 3, "SRTF", true);
      setCell(summary.getRow(1), 0, "Average WT", false);
      setCell(summary.getRow(1), 1, format2(rr.getAverageWaitingTime()), false);
      setCell(summary.getRow(1), 2, format2(sjf.getAverageWaitingTime()), false);
      setCell(summary.getRow(1), 3, format2(srtf.getAverageWaitingTime()), false);
      setCell(summary.getRow(2), 0, "Average TAT", false);
      setCell(summary.getRow(2), 1, format2(rr.getAverageTurnaroundTime()), false);
      setCell(summary.getRow(2), 2, format2(sjf.getAverageTurnaroundTime()), false);
      setCell(summary.getRow(2), 3, format2(srtf.getAverageTurnaroundTime()), false);
      setCell(summary.getRow(3), 0, "Average RT", false);
      setCell(summary.getRow(3), 1, format2(rr.getAverageResponseTime()), false);
      setCell(summary.getRow(3), 2, format2(sjf.getAverageResponseTime()), false);
      setCell(summary.getRow(3), 3, format2(srtf.getAverageResponseTime()), false);

      addHeading(doc, "Technical Explanation", 14, false);
      addParagraph(doc, "Round Robin (RR): preemptive time-slice scheduling that improves responsiveness and fairness by rotating processes.", false);
      addParagraph(doc, "SJF: non-preemptive shortest-job-first policy that is highly efficient for short-job-heavy workloads but may delay long jobs.", false);
      addParagraph(doc, "SRTF: preemptive variant of SJF that always runs the smallest remaining burst, usually minimizing average waiting and response time.", false);
      addParagraph(doc, "Efficiency is interpreted by lower averages (WT/TAT/RT); fairness is interpreted by smaller waiting-time spread across processes.", false);

      addHeading(doc, "Final Conclusion (From GUI)", 14, false);
      addMultiline(doc, conclusionText);

      addHeading(doc, "Final Analysis (From GUI)", 14, false);
      addMultiline(doc, analysisText);

      try (OutputStream os = java.nio.file.Files.newOutputStream(outputPath)) {
        doc.write(os);
      }
    }
  }

  private String getConclusionForExport(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    String current = finalConclusionArea.getText();
    if (current == null || current.isBlank() || current.startsWith("Simulation completed.") || current.startsWith("Run simulation")) {
      return generateRequiredConclusion(rr, sjf, srtf);
    }
    return current;
  }

  private String getAnalysisForExport(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    String current = finalAnalysisArea.getText();
    if (current == null || current.isBlank() || current.startsWith("Simulation completed.") || current.startsWith("Run simulation")) {
      return generateRequiredAnalysis(rr, sjf, srtf);
    }
    return current;
  }

  private void addHeading(XWPFDocument doc, String text, int size, boolean centered) {
    XWPFParagraph p = doc.createParagraph();
    p.setAlignment(centered ? ParagraphAlignment.CENTER : ParagraphAlignment.LEFT);
    XWPFRun r = p.createRun();
    r.setBold(true);
    r.setFontSize(size);
    r.setText(text);
  }

  private void addParagraph(XWPFDocument doc, String text, boolean bold) {
    XWPFParagraph p = doc.createParagraph();
    XWPFRun r = p.createRun();
    r.setBold(bold);
    r.setFontSize(11);
    r.setText(text);
  }

  private void addMultiline(XWPFDocument doc, String text) {
    String[] lines = text.split("\\R");
    for (String line : lines) {
      addParagraph(doc, line, false);
    }
  }

  private void setCell(XWPFTableRow row, int idx, String text, boolean bold) {
    XWPFTableCell cell = row.getCell(idx);
    cell.removeParagraph(0);
    XWPFParagraph p = cell.addParagraph();
    XWPFRun r = p.createRun();
    r.setBold(bold);
    r.setText(text == null ? "" : text);
  }

  private void addAlgorithmTable(XWPFDocument doc, String title, ScheduleResult result) {
    addParagraph(doc, title + " Metrics", true);
    List<ScheduleResult.ProcessMetrics> metrics = result.getProcessMetrics().entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .map(Map.Entry::getValue)
        .toList();
    XWPFTable table = doc.createTable(metrics.size() + 2, 4);
    setCell(table.getRow(0), 0, "Process ID", true);
    setCell(table.getRow(0), 1, "WT", true);
    setCell(table.getRow(0), 2, "TAT", true);
    setCell(table.getRow(0), 3, "RT", true);
    for (int i = 0; i < metrics.size(); i++) {
      ScheduleResult.ProcessMetrics m = metrics.get(i);
      XWPFTableRow row = table.getRow(i + 1);
      setCell(row, 0, m.getProcessId(), false);
      setCell(row, 1, String.valueOf(m.getWaitingTime()), false);
      setCell(row, 2, String.valueOf(m.getTurnaroundTime()), false);
      setCell(row, 3, String.valueOf(m.getResponseTime()), false);
    }
    XWPFTableRow avg = table.getRow(metrics.size() + 1);
    setCell(avg, 0, "Average", true);
    setCell(avg, 1, format2(result.getAverageWaitingTime()), true);
    setCell(avg, 2, format2(result.getAverageTurnaroundTime()), true);
    setCell(avg, 3, format2(result.getAverageResponseTime()), true);
  }

  private static String minName(double v1, String n1, double v2, String n2, double v3, String n3) {
    double min = Math.min(v1, Math.min(v2, v3));
    boolean b1 = Math.abs(v1 - min) < 1e-9;
    boolean b2 = Math.abs(v2 - min) < 1e-9;
    boolean b3 = Math.abs(v3 - min) < 1e-9;
    if (b1 && b2 && b3) return "All algorithms";
    if (b1 && b2) return n1 + " and " + n2;
    if (b1 && b3) return n1 + " and " + n3;
    if (b2 && b3) return n2 + " and " + n3;
    return b1 ? n1 : (b2 ? n2 : n3);
  }

  private static String minName(int v1, String n1, int v2, String n2, int v3, String n3) {
    int min = Math.min(v1, Math.min(v2, v3));
    boolean b1 = v1 == min;
    boolean b2 = v2 == min;
    boolean b3 = v3 == min;
    if (b1 && b2 && b3) return "All algorithms";
    if (b1 && b2) return n1 + " and " + n2;
    if (b1 && b3) return n1 + " and " + n3;
    if (b2 && b3) return n2 + " and " + n3;
    return b1 ? n1 : (b2 ? n2 : n3);
  }

  private static String chooseRecommendation(
      double rrWt, double sjfWt, double srtfWt,
      double rrRt, double sjfRt, double srtfRt,
      int rrSpread, int sjfSpread, int srtfSpread
  ) {
    int minSpread = Math.min(rrSpread, Math.min(sjfSpread, srtfSpread));
    if (srtfSpread == minSpread) return "SRTF";
    if (rrSpread == minSpread && rrWt <= sjfWt && rrWt <= srtfWt) return "Round Robin";
    if (sjfSpread == minSpread && sjfWt <= rrWt && sjfWt <= srtfWt) return "SJF";

    double minWt = Math.min(rrWt, Math.min(sjfWt, srtfWt));
    if (Math.abs(srtfWt - minWt) < 1e-9) return "SRTF";
    if (Math.abs(rrWt - minWt) < 1e-9 && rrRt <= sjfRt && rrRt <= srtfRt) return "Round Robin";
    if (Math.abs(sjfWt - minWt) < 1e-9 && sjfRt <= rrRt && sjfRt <= srtfRt) return "SJF";

    double minRt = Math.min(rrRt, Math.min(sjfRt, srtfRt));
    if (Math.abs(srtfRt - minRt) < 1e-9) return "SRTF";
    if (Math.abs(rrRt - minRt) < 1e-9) return "Round Robin";
    return "SJF";
  }

  private static int wtSpread(ScheduleResult result) {
    int min = Integer.MAX_VALUE;
    int max = Integer.MIN_VALUE;
    for (ScheduleResult.ProcessMetrics pm : result.getProcessMetrics().values()) {
      int wt = pm.getWaitingTime();
      min = Math.min(min, wt);
      max = Math.max(max, wt);
    }
    return max - min;
  }

  public static final class ProcessRow {
    private final SimpleStringProperty processId = new SimpleStringProperty();
    private final SimpleStringProperty arrivalTime = new SimpleStringProperty();
    private final SimpleStringProperty burstTime = new SimpleStringProperty();

    public ProcessRow(String processId, String arrivalTime, String burstTime) {
      this.processId.set(processId);
      this.arrivalTime.set(arrivalTime);
      this.burstTime.set(burstTime);
    }

    public String getProcessId() {
      return processId.get();
    }

    public String getArrivalTime() {
      return arrivalTime.get();
    }

    public String getBurstTime() {
      return burstTime.get();
    }

    public SimpleStringProperty processIdProperty() {
      return processId;
    }

    public SimpleStringProperty arrivalTimeProperty() {
      return arrivalTime;
    }

    public SimpleStringProperty burstTimeProperty() {
      return burstTime;
    }
  }

  public static final class ReadyQueueRow {
    private final SimpleStringProperty timeTick = new SimpleStringProperty();
    private final List<String> queueOrder;

    public ReadyQueueRow(String timeTick, List<String> queueOrder) {
      this.timeTick.set(timeTick);
      this.queueOrder = List.copyOf(queueOrder);
    }

    public List<String> getQueueOrder() {
      return queueOrder;
    }

    /** Plain text for sorting / accessibility. */
    public String getQueueSummaryText() {
      return queueOrder.isEmpty() ? "(idle)" : String.join(" → ", queueOrder);
    }

    public SimpleStringProperty timeTickProperty() {
      return timeTick;
    }
  }
}
