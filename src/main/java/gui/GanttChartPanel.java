package gui;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import model.ScheduleResult;
import model.ScheduleResult.GanttBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class GanttChartPanel extends VBox {
  private final Label titleLabel = new Label();
  private static final double CHART_HEIGHT = 180;
  private final Canvas canvas = new Canvas(900, CHART_HEIGHT);
  private ScheduleResult scheduleResult;
  private final String defaultTitle;

  public GanttChartPanel(String defaultTitle) {
    this.defaultTitle = Objects.requireNonNull(defaultTitle, "defaultTitle");
    setSpacing(8);
    setPadding(new Insets(8, 8, 8, 8));
    titleLabel.setText(defaultTitle);
    titleLabel.setStyle("-fx-font-weight: bold;");

    BorderPane frame = new BorderPane();
    frame.setPadding(new Insets(0));
    frame.setMinHeight(CHART_HEIGHT);
    frame.setPrefHeight(CHART_HEIGHT);
    frame.setCenter(canvas);
    VBox.setVgrow(frame, Priority.NEVER);

    // Keep a guaranteed visible chart height; only width is responsive.
    canvas.widthProperty().bind(frame.widthProperty());
    getChildren().addAll(titleLabel, frame);

    // Redraw on resize to satisfy "scale dynamically"
    ChangeListener<Number> sizeListener = (obs, oldV, newV) -> draw();
    canvas.widthProperty().addListener(sizeListener);
    canvas.heightProperty().addListener(sizeListener);
  }

  public void setScheduleResult(ScheduleResult scheduleResult) {
    this.scheduleResult = scheduleResult;
    titleLabel.setText(scheduleResult == null ? defaultTitle : scheduleResult.getAlgorithmName() + " Gantt Chart");
    draw();
  }

  private void draw() {
    GraphicsContext g = canvas.getGraphicsContext2D();
    double w = canvas.getWidth();
    double h = canvas.getHeight();

    g.clearRect(0, 0, w, h);

    if (scheduleResult == null) {
      g.setFill(Color.DIMGRAY);
      g.setFont(javafx.scene.text.Font.font(13));
      g.fillText("Run simulation to render Gantt chart.", 10, 24);
      return;
    }

    List<GanttBlock> blocks = scheduleResult.getGanttBlocks();
    int totalTime = scheduleResult.getTotalTime();
    if (blocks.isEmpty() || totalTime <= 0) {
      g.fillText("No schedule to display.", 10, 20);
      return;
    }

    double leftPadding = 20;
    double rightPadding = 20;
    double topPadding = 24;
    double bottomPadding = 44;

    double availableWidth = Math.max(1, w - leftPadding - rightPadding);
    double pxPerTime = availableWidth / totalTime;

    double barTop = topPadding;
    double barHeight = Math.max(56, h - topPadding - bottomPadding);
    double timelineY = barTop + barHeight + 18;

    g.setFill(Color.WHITE);
    g.fillRect(0, 0, w, h);

    // Time markers at each block boundary
    List<Integer> boundaries = new ArrayList<>();
    boundaries.add(0);
    for (GanttBlock b : blocks) {
      boundaries.add(b.getStartTime());
      boundaries.add(b.getEndTime());
    }
    boundaries.sort(Comparator.naturalOrder());
    boundaries = boundaries.stream().distinct().toList();

    g.setFill(Color.web("#2d2d2d"));
    g.setFont(javafx.scene.text.Font.font(13));
    for (int t : boundaries) {
      double x = leftPadding + t * pxPerTime;
      g.setStroke(Color.web("#8f8f8f"));
      g.setLineWidth(1);
      g.strokeLine(x, barTop + barHeight, x, timelineY - 6);
      g.setFill(Color.web("#2d2d2d"));
      g.fillText(String.valueOf(t), x - 6, timelineY + 12);
    }

    // Draw bordered blocks with centered labels (clear style like classic Gantt chart).
    for (GanttBlock b : blocks) {
      int start = b.getStartTime();
      int end = b.getEndTime();
      double x = leftPadding + start * pxPerTime;
      double blockW = Math.max(1, (end - start) * pxPerTime);

      Color fill = b.isIdle() ? Color.web("#e2e2e2") : Color.web("#dce3e6");
      Color stroke = Color.web("#3a3a3a");

      g.setFill(fill);
      g.setStroke(stroke);
      g.setLineWidth(1.2);
      g.fillRect(x, barTop, blockW, barHeight);
      g.strokeRect(x, barTop, blockW, barHeight);

      String label = b.getDisplayLabel();
      if (blockW >= 22) {
        g.setFill(Color.web("#202020"));
        g.setFont(javafx.scene.text.Font.font(22));
        double textW = label.length() * 12.0;
        double textX = x + (blockW - textW) / 2.0;
        double textY = barTop + (barHeight / 2.0) + 8;
        g.fillText(label, Math.max(x + 4, textX), textY);
      }
    }
  }
}
