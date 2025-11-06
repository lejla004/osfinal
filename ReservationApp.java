package osproj;

import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enhanced ReservationApp with bigger yellow folder emoji seats and real-time
 * charts & colored log.
 */
public class ReservationApp extends Application {

    private static final int ROWS = 5;
    private static final int COLS = 10;
    private static final int MAX_THREADS = 10;

    private Button[][] seatButtons = new Button[ROWS][COLS];
    private int[] seatOwners = new int[ROWS * COLS];

    public SeatMap seatMap;
    private SimulatorManager simManager;

    // helpers
    private SimulationConfig config = new SimulationConfig();
    private DelayControl delayControl = new DelayControl(150);
    private PauseController pauseController = new PauseController();
    private LegendPanel legendPanel = new LegendPanel();
    private TooltipManager tooltipManager = new TooltipManager();

    // UI controls
    private TextField assignmentInput = new TextField();

    // Log (colored)
    private ListView<Label> logList = new ListView<>();
    private final int LOG_MAX = 1000;

    // Stats
    private final int[] threadSuccesses = new int[MAX_THREADS + 1];
    private final int[] threadFailures = new int[MAX_THREADS + 1];

    // Charts
    private BarChart<String, Number> successBar;
    private BarChart<String, Number> failureBar;
    private XYChart.Series<String, Number> successSeries = new XYChart.Series<>();
    private XYChart.Series<String, Number> failureSeries = new XYChart.Series<>();

    private LineChart<Number, Number> lineChart;
    private Map<Integer, XYChart.Series<Number, Number>> threadLineSeries = new HashMap<>();

    private PieChart pieChart;
    private PieChart.Data pieSuccessData = new PieChart.Data("Success", 0);
    private PieChart.Data pieFailureData = new PieChart.Data("Failure", 0);

    // time tracking
    private final AtomicLong simStartMillis = new AtomicLong(0);

    // UI styles
    private final String cardStyle = "-fx-background-color: white; -fx-border-color: #d0d7de; -fx-border-radius: 6; -fx-background-radius: 6;";
    private final String accent = "#2b9cff";

    @Override
    public void start(Stage primaryStage) {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setStyle("-fx-background-color: linear-gradient(#f6f9fc, #eef3f7);");

        // Top controls
        root.setTop(buildTopControls());

        // Main center: split pane (left grid, right charts)
        SplitPane center = buildCenterSplit();
        root.setCenter(center);

        // Bottom: log pane
        root.setBottom(buildLogPane());

        Scene scene = new Scene(root, 1300, 820);
        primaryStage.setScene(scene);
        primaryStage.setTitle("Race Condition Simulator — Visual Dashboard");
        primaryStage.show();

        initializeChartsData();
    }

    /* ----------------- UI BUILDERS ----------------- */
    private HBox buildTopControls() {
        HBox top = new HBox(10);
        top.setPadding(new Insets(10));
        top.setAlignment(Pos.CENTER_LEFT);
        top.setStyle("-fx-background-color: #ffffff; -fx-border-color: #d0d7de; -fx-border-radius:8; -fx-background-radius:8;");

        Button startBtn = new Button("▶ Start");
        Button resetBtn = new Button("⟲ Reset");
        Button pauseBtn = new Button("⏸ Pause");
        Button stepBtn = new Button("⏭ Step");
        startBtn.setFont(Font.font(13));
        resetBtn.setFont(Font.font(13));
        pauseBtn.setFont(Font.font(13));
        stepBtn.setFont(Font.font(13));

        ChoiceBox<String> modeChoice = new ChoiceBox<>(FXCollections.observableArrayList(
    "Locked", "LockFree", "Synchronized", "ReadWriteLock", "SpinLock"
));
modeChoice.setValue("Locked"); // default


        Slider delaySlider = new Slider(50, 1000, delayControl.getDelayMs());
        delaySlider.setShowTickLabels(true);
        delaySlider.setShowTickMarks(true);
        delaySlider.setMajorTickUnit(300);
        delaySlider.valueProperty().addListener((obs, o, n) -> delayControl.setDelayMs(n.longValue()));

        assignmentInput.setPromptText("T:Seat (e.g. 1:9,2:9,3:10)");
        assignmentInput.setPrefWidth(320);
        assignmentInput.setText("1:9, 2:9, 3:10");

        startBtn.setOnAction(e -> startRace(modeChoice.getValue(), assignmentInput.getText()));
        resetBtn.setOnAction(e -> resetSimulation());
        pauseBtn.setOnAction(e -> pauseController.pause());
        stepBtn.setOnAction(e -> pauseController.step());

        top.getChildren().addAll(startBtn, resetBtn, pauseBtn, stepBtn,
                new Label("Mode:"), modeChoice,
                new Label("Delay (ms):"), delaySlider,
                new Label("Assignments:"), assignmentInput);

        return top;
    }

    private SplitPane buildCenterSplit() {
        SplitPane split = new SplitPane();
        split.setDividerPositions(0.56);

        // Left: seat grid in a card
        VBox leftCard = new VBox(8);
        leftCard.setPadding(new Insets(12));
        leftCard.setStyle(cardStyle);
        Label title = new Label("📂 Seat Grid (Folder View)");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 14;");
        GridPane grid = buildSeatGrid();
        leftCard.getChildren().addAll(title, grid);

        // Right: charts
        VBox rightCard = new VBox(12);
        rightCard.setPadding(new Insets(12));
        rightCard.setStyle(cardStyle);

        HBox row1 = new HBox(12);
        successBar = createBarChart("Thread Successes");
        failureBar = createBarChart("Thread Failures");
        row1.getChildren().addAll(successBar, failureBar);

        HBox row2 = new HBox(12);
        lineChart = createLineChart("Reservations over time (s)");
        pieChart = createPieChart();
        pieChart.setPrefSize(400, 240);
        row2.getChildren().addAll(pieChart);

        Label statsLabel = new Label("Live Statistics");
        statsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13;");
        rightCard.getChildren().addAll(statsLabel, row1, row2);

        split.getItems().addAll(leftCard, rightCard);
        return split;
    }

    private GridPane buildSeatGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(8));
        grid.setAlignment(Pos.CENTER);

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int seatId = r * COLS + c;
                // Using bigger folder emoji with yellow background
                Button btn = new Button("📁\nS" + seatId);
                btn.setPrefSize(90, 70);
                btn.setStyle(
                        "-fx-background-color: #ffd966; "
                        + // Yellow folder color
                        "-fx-border-color: #d4a017; "
                        + // Golden border
                        "-fx-border-width: 2; "
                        + "-fx-border-radius: 6; "
                        + "-fx-background-radius: 6; "
                        + "-fx-font-size: 18; "
                        + // Bigger emoji size
                        "-fx-font-weight: bold; "
                        + "-fx-text-fill: #5c4220;" // Brown text
                );
                seatButtons[r][c] = btn;
                btn.setOnAction(ev -> handleManualClick(seatId));
                grid.add(btn, c, r);
            }
        }
        return grid;
    }

    private VBox buildLogPane() {
        VBox box = new VBox(6);
        box.setPadding(new Insets(10));
        Label lbl = new Label("📋 Simulation Log");
        lbl.setStyle("-fx-font-weight: bold;");
        logList.setPrefHeight(160);
        logList.setFocusTraversable(false);
        box.getChildren().addAll(lbl, logList);
        return box;
    }

    /* ----------------- Chart builders ----------------- */
    private BarChart<String, Number> createBarChart(String title) {
        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        x.setLabel("Thread");
        y.setLabel("Count");

        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setTitle(title);
        chart.setLegendVisible(false);
        chart.setAnimated(true);
        chart.setPrefWidth(430);
        chart.setPrefHeight(260);
        return chart;
    }

    private LineChart<Number, Number> createLineChart(String title) {
        NumberAxis x = new NumberAxis();
        NumberAxis y = new NumberAxis();
        x.setLabel("Time (s)");
        y.setLabel("Events");

        LineChart<Number, Number> lc = new LineChart<>(x, y);
        lc.setTitle(title);
        lc.setAnimated(false);
        lc.setPrefWidth(760);
        lc.setPrefHeight(240);
        lc.setCreateSymbols(false);
        return lc;
    }

    private PieChart createPieChart() {
        pieChart = new PieChart(FXCollections.observableArrayList(pieSuccessData, pieFailureData));
        pieChart.setTitle("Overall Success vs Failure");
        pieChart.setClockwise(true);
        pieChart.setLabelsVisible(true);
        pieChart.setLegendVisible(true);
        return pieChart;
    }

    private void initializeChartsData() {
        successSeries = new XYChart.Series<>();
        failureSeries = new XYChart.Series<>();
        for (int i = 1; i <= MAX_THREADS; i++) {
            successSeries.getData().add(new XYChart.Data<>("T" + i, 0));
            failureSeries.getData().add(new XYChart.Data<>("T" + i, 0));
        }
        successBar.getData().clear();
        successBar.getData().add(successSeries);
        failureBar.getData().clear();
        failureBar.getData().add(failureSeries);

        lineChart.getData().clear();
        threadLineSeries.clear();
        for (int i = 1; i <= MAX_THREADS; i++) {
            XYChart.Series<Number, Number> s = new XYChart.Series<>();
            s.setName("T" + i);
            threadLineSeries.put(i, s);
        }

        pieSuccessData.setPieValue(0);
        pieFailureData.setPieValue(0);
    }

    /* ----------------- Simulation control ----------------- */
    private void startRace(String mode, String assignmentStr) {
        if (simManager != null) {
            simManager.stopSimulation();
        }

        List<Assignment> assignments = AssignmentParser.parse(assignmentStr, ROWS * COLS);
        if (assignments.isEmpty()) {
            logInfo("⚠️ No valid assignments found!");
            return;
        }

        config.setAssignments(assignments);
        seatMap = ModeSwitcher.createSeatMap(mode, ROWS * COLS);
        legendPanel.assignColors(assignments);

        resetSeats();
        resetStats();
        initializeChartsData();
        simStartMillis.set(System.currentTimeMillis());

        // notify GUI (optional) that simulation is starting
        notifySimulationStarted();

        simManager = new SimulatorManager(assignments, seatMap, this, delayControl.getDelayMs());
        simManager.startSimulation();

        logInfo("▶️ Simulation started in mode: " + mode);
    }

    private void resetSimulation() {
        if (simManager != null) {
            simManager.stopSimulation();
        }
        resetSeats();
        resetStats();
        initializeChartsData();
        logInfo("🔄 Simulation reset.");
    }

    /* ----------------- Manual seat click ----------------- */
   private void handleManualClick(int seatId) {
       Random random = new Random();
       int number = random.nextInt(10);
    if (seatMap == null) {
        logInfo("⚠️ Seat map not initialized. Start simulation to allow manual reservations.");
        return;
    }

    // -1 indicates manual reservation
    boolean success = seatMap.tryReserve(seatId, -1); 
    seatOwners[seatId] = success ? -1 : seatMap.getCurrentHolder(seatId);
    updateSeatButton(seatId, seatOwners[seatId]);
    tooltipManager.updateTooltip(seatId, seatOwners[seatId]);

    logInfo("👆 Manual click seat " + (seatId + 1) + " → " 
            + (success ? "Reserved (manual)" : "Already taken"));

    // Update assignment input field
    if (success) {
        String currentText = assignmentInput.getText().trim();
        if (!currentText.isEmpty()) currentText += ", ";
        assignmentInput.setText(currentText + number+":"+ seatId ); // M for Manual
    }
}



    public void flashSeatButton(int seatId) {
        int r = seatId / COLS;
        int c = seatId % COLS;
        Platform.runLater(() -> {
            Button btn = seatButtons[r][c];
            btn.setStyle(
                    "-fx-background-color: #ffeb3b; "
                    + // Bright yellow flash
                    "-fx-border-color: red; "
                    + "-fx-border-width: 3; "
                    + "-fx-border-radius: 6; "
                    + "-fx-background-radius: 6; "
                    + "-fx-font-size: 18; "
                    + "-fx-font-weight: bold; "
                    + "-fx-text-fill: #5c4220;"
            );
        });
        new Thread(() -> {
            try {
                Thread.sleep(220);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            int owner = seatOwners[seatId];
            Platform.runLater(() -> updateSeatButton(seatId, owner));
        }).start();
    }

    public void updateSeatButton(int seatId, int threadId) {
        seatOwners[seatId] = threadId;
        int r = seatId / COLS;
        int c = seatId % COLS;
        Platform.runLater(() -> {
            Button btn = seatButtons[r][c];
            Color color;
            String emoji;

            if (threadId > 0) {
                color = legendPanel.getColor(threadId);
                emoji = "📂"; // Closed folder for reserved
            } else if (threadId == -1) {
                color = Color.web("#a0a0a0"); // Gray for manual
                emoji = "📂"; // Closed folder for manual
            } else {
                color = Color.web("#ffd966"); // Yellow for available
                emoji = "📁"; // Open folder for available
            }

            btn.setText(emoji + "\nS" + seatId );
            btn.setStyle(
                    "-fx-background-color: " + toRgbString(color) + "; "
                    + "-fx-border-color: #d4a017; "
                    + "-fx-border-width: 2; "
                    + "-fx-border-radius: 6; "
                    + "-fx-background-radius: 6; "
                    + "-fx-font-size: 18; "
                    + // Bigger emoji
                    "-fx-font-weight: bold; "
                    + "-fx-text-fill: #5c4220;"
            );

            // small animation to highlight change
            FadeTransition ft = new FadeTransition(Duration.millis(220), btn);
            ft.setFromValue(0.6);
            ft.setToValue(1.0);
            ft.play();
        });
    }

    /* ----------------- Stats hooks (called by ReservationAgent) ----------------- */
    public void notifySimulationStarted() {
        simStartMillis.set(System.currentTimeMillis());
    }

    public void incrementThreadSuccess(int threadId) {
        if (threadId <= 0 || threadId > MAX_THREADS) {
            return;
        }
        threadSuccesses[threadId]++;
        Platform.runLater(() -> {
            successSeries.getData().get(threadId - 1).setYValue(threadSuccesses[threadId]);
            pieSuccessData.setPieValue(pieSuccessData.getPieValue() + 1);
            updatePieTitle();
            addLogLabel("✅ Thread " + threadId + " RESERVED (SUCCESS)", LogType.SUCCESS);
        });
        recordThreadEvent(threadId, true);
    }

    public void incrementThreadFailure(int threadId) {
        if (threadId <= 0 || threadId > MAX_THREADS) {
            return;
        }
        threadFailures[threadId]++;
        Platform.runLater(() -> {
            failureSeries.getData().get(threadId - 1).setYValue(threadFailures[threadId]);
            pieFailureData.setPieValue(pieFailureData.getPieValue() + 1);
            updatePieTitle();
            addLogLabel("❌ Thread " + threadId + " FAILED (lost race)", LogType.FAIL);
        });
        recordThreadEvent(threadId, false);
    }

    private void updatePieTitle() {
        double s = pieSuccessData.getPieValue();
        double f = pieFailureData.getPieValue();
        double total = s + f;
        if (total > 0) {
            pieChart.setTitle(String.format("Success vs Failure (%.0f%% success)", (s * 100.0 / total)));
        } else {
            pieChart.setTitle("Success vs Failure");
        }
    }

    private void recordThreadEvent(int threadId, boolean success) {
        long now = System.currentTimeMillis();
        double xSec = (now - simStartMillis.get()) / 1000.0;

        Platform.runLater(() -> {
            XYChart.Series<Number, Number> series = threadLineSeries.get(threadId);
            if (series == null) {
                series = new XYChart.Series<>();
                series.setName("T" + threadId);
                threadLineSeries.put(threadId, series);
                lineChart.getData().add(series);
            }
            int cum = threadSuccesses[threadId] + threadFailures[threadId];
            series.getData().add(new XYChart.Data<>(xSec, cum));

            if (series.getData().size() > 200) {
                series.getData().remove(0, series.getData().size() - 200);
            }
        });
    }

    private void resetStats() {
        Arrays.fill(threadSuccesses, 0);
        Arrays.fill(threadFailures, 0);
        pieSuccessData.setPieValue(0);
        pieFailureData.setPieValue(0);
        updatePieTitle();
    }

    private void updateCharts() {
        Platform.runLater(() -> {
            for (int i = 1; i <= MAX_THREADS; i++) {
                successSeries.getData().get(i - 1).setYValue(threadSuccesses[i]);
                failureSeries.getData().get(i - 1).setYValue(threadFailures[i]);
            }
            updatePieTitle();
        });
    }

    /* ----------------- reset seats ----------------- */
    private void resetSeats() {
        Arrays.fill(seatOwners, 0);
        Platform.runLater(() -> {
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int seatId = r * COLS + c;
                    Button btn = seatButtons[r][c];
                    if (btn != null) {
                        btn.setText("📁\nS" + seatId);
                        btn.setStyle(
                                "-fx-background-color: #ffd966; "
                                + // Yellow
                                "-fx-border-color: #d4a017; "
                                + // Golden border
                                "-fx-border-width: 2; "
                                + "-fx-border-radius: 6; "
                                + "-fx-background-radius: 6; "
                                + "-fx-font-size: 18; "
                                + "-fx-font-weight: bold; "
                                + "-fx-text-fill: #5c4220;"
                        );
                    }
                }
            }
            logList.getItems().clear();
        });
    }

    /* ----------------- Logging (colored list) ----------------- */
    private enum LogType {
        INFO, SUCCESS, FAIL
    }

    public void logInfo(String msg) {
        addLogLabel(msg, LogType.INFO);
    }

    public void log(String msg) {
        // kept for backward compatibility - treat as INFO
        addLogLabel(msg, LogType.INFO);
    }

    private void addLogLabel(String text, LogType type) {
        Platform.runLater(() -> {
            Label lbl = new Label(text);
            lbl.setWrapText(true);
            lbl.setMaxWidth(1200);
            lbl.setFont(Font.font(12));
            switch (type) {
                case SUCCESS:
                    lbl.setTextFill(Color.web("#0b6623")); // dark green
                    break;
                case FAIL:
                    lbl.setTextFill(Color.web("#b00020")); // red
                    break;
                default:
                    lbl.setTextFill(Color.web("#333333")); // gray/black
            }
            logList.getItems().add(lbl);
            if (logList.getItems().size() > LOG_MAX) {
                logList.getItems().remove(0, logList.getItems().size() - LOG_MAX);
            }
            logList.scrollTo(logList.getItems().size() - 1);
        });
    }

    /* ----------------- Utilities ----------------- */
    private String toRgbString(Color c) {
        return "rgb(" + (int) (c.getRed() * 255) + ","
                + (int) (c.getGreen() * 255) + ","
                + (int) (c.getBlue() * 255) + ")";
    }

    public DelayControl getDelayControl() {
        return delayControl;
    }

    public PauseController getPauseController() {
        return pauseController;
    }
    public void logCheck(int threadId, int seatId) {
    logInfo("Thread " + threadId + " checked seat " + (seatId + 1));
}

public void logReserveSuccess(int threadId, int seatId, long timeMs) {
    logInfo("Thread " + threadId + " RESERVED seat " + (seatId + 1) + " (SUCCESS) - Time: " + timeMs + "ms");
}

public void logReserveFail(int threadId, int seatId, long timeMs, int winnerThread) {
    logInfo("Thread " + threadId + " FAILED to reserve seat " + (seatId + 1)
            + " (Lost race to T" + winnerThread + ") - Time: " + timeMs + "ms");
}


    public static void main(String[] args) {
        launch(args);
    }
}
