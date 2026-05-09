package gui;

import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import model.ScheduleResult;

import java.util.Locale;

/**
 * Grouped bar chart for average WT / TAT / RT across RR, SJF, SRTF (Comparison tab).
 */
public final class AveragesComparisonChart extends VBox {

  private static final Color RR = Color.web("#4A90E2");
  private static final Color SJF = Color.web("#F5A623");
  private static final Color SRTF = Color.web("#27AE60");

  private final Canvas canvas = new Canvas(800, 300);

  private ScheduleResult rrResult;
  private ScheduleResult sjfResult;
  private ScheduleResult srtfResult;

  public AveragesComparisonChart() {
    setMinWidth(360);
    setSpacing(10);
    setPadding(new Insets(12));
    setStyle(
        "-fx-background-color: #ffffff; -fx-background-radius: 10; -fx-border-color: #d0d0d0; "
            + "-fx-border-radius: 10; -fx-border-width: 1;");

    Label title = new Label("Averages chart — RR vs SJF vs SRTF");
    title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
    Label subtitle = new Label("Average Time (scheduling units)");
    subtitle.setStyle("-fx-text-fill: #555555; -fx-font-size: 12px;");

    VBox legend = new VBox(6);
    legend.getChildren()
        .addAll(legendRow("Round Robin", RR), legendRow("SJF", SJF), legendRow("SRTF", SRTF));

    widthProperty().addListener((o, a, b) -> {
      double cw = Math.max(200, getWidth() - 48);
      canvas.setWidth(cw);
    });
    canvas.heightProperty().addListener((o, a, b) -> redraw());
    canvas.widthProperty().addListener((o, a, b) -> redraw());
    canvas.setHeight(300);

    getChildren().addAll(title, subtitle, legend, canvas);
    VBox.setVgrow(canvas, Priority.NEVER);
  }

  private static javafx.scene.layout.HBox legendRow(String name, Color c) {
    javafx.scene.layout.Region swatch = new javafx.scene.layout.Region();
    swatch.setMinSize(14, 14);
    swatch.setMaxSize(14, 14);
    swatch.setStyle(
        String.format(
            Locale.US,
            "-fx-background-color: rgb(%d,%d,%d); -fx-background-radius: 2; -fx-border-color: #333; -fx-border-radius: 2; -fx-border-width: 0.5;",
            (int) (c.getRed() * 255),
            (int) (c.getGreen() * 255),
            (int) (c.getBlue() * 255)));
    Label l = new Label(name);
    l.setStyle("-fx-font-size: 12px;");
    javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(8, swatch, l);
    row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
    return row;
  }

  public void update(ScheduleResult rr, ScheduleResult sjf, ScheduleResult srtf) {
    this.rrResult = rr;
    this.sjfResult = sjf;
    this.srtfResult = srtf;
    redraw();
  }

  private void redraw() {
    double w = canvas.getWidth();
    double h = canvas.getHeight();
    GraphicsContext g = canvas.getGraphicsContext2D();
    g.clearRect(0, 0, w, h);
    if (rrResult == null || sjfResult == null || srtfResult == null) {
      g.setFill(Color.web("#888888"));
      g.setFont(Font.font(14));
      g.fillText("Run simulation to show comparison chart.", 16, 28);
      return;
    }

    double[] rrVals = {
      rrResult.getAverageWaitingTime(),
      rrResult.getAverageTurnaroundTime(),
      rrResult.getAverageResponseTime()
    };
    double[] sjfVals = {
      sjfResult.getAverageWaitingTime(),
      sjfResult.getAverageTurnaroundTime(),
      sjfResult.getAverageResponseTime()
    };
    double[] srtfVals = {
      srtfResult.getAverageWaitingTime(),
      srtfResult.getAverageTurnaroundTime(),
      srtfResult.getAverageResponseTime()
    };

    double max = 1e-9;
    for (double v : rrVals) {
      max = Math.max(max, v);
    }
    for (double v : sjfVals) {
      max = Math.max(max, v);
    }
    for (double v : srtfVals) {
      max = Math.max(max, v);
    }

    double padL = 48;
    double padR = 24;
    double padT = 8;
    double padB = 40;
    double chartH = Math.max(80, h - padT - padB);
    double chartW = Math.max(200, w - padL - padR);

    String[] cats = {"Avg WT", "Avg TAT", "Avg RT"};
    int groups = 3;
    int bars = 3;
    double groupW = chartW / groups;
    double barW = (groupW * 0.72) / bars;
    double gap = (groupW - barW * bars) / (bars + 1);

    g.setStroke(Color.web("#cccccc"));
    g.setLineWidth(1);
    double baselineY = padT + chartH;
    g.strokeLine(padL, baselineY, padL + chartW, baselineY);

    for (int gi = 0; gi < groups; gi++) {
      double gx = padL + gi * groupW;
      double[] vals = {rrVals[gi], sjfVals[gi], srtfVals[gi]};
      Color[] cols = {RR, SJF, SRTF};
      for (int bi = 0; bi < bars; bi++) {
        double v = vals[bi];
        double bh = (v / max) * chartH;
        double x = gx + gap + bi * (barW + gap);
        double y = baselineY - bh;
        g.setFill(cols[bi]);
        g.fillRect(x, y, barW, bh);
        g.setStroke(Color.web("#222222"));
        g.setLineWidth(0.8);
        g.strokeRect(x, y, barW, bh);
        g.setFill(Color.web("#333333"));
        g.setFont(Font.font(10));
        String txt = String.format(Locale.US, "%.2f", v);
        g.fillText(txt, x, y - 4);
      }
      g.setFill(Color.web("#333333"));
      g.setFont(Font.font(12));
      double cx = gx + groupW / 2 - 22;
      g.fillText(cats[gi], cx, baselineY + 22);
    }
  }

  public Canvas getCanvas() {
    return canvas;
  }
}
