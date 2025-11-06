package osproj;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.util.HashMap;
import java.util.Map;

public class ThreadSuccessChart extends Application {

    private BarChart<String, Number> barChart;
    private Map<String, XYChart.Data<String, Number>> threadDataMap = new HashMap<>();

    @Override
    public void start(Stage stage) {
        stage.setTitle("Thread Success Statistics");

        // --- Define axes ---
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Thread ID");

        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Successful Reservations");

        // --- Create BarChart ---
        barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle("Thread Success Overview");
        barChart.setLegendVisible(false);

        XYChart.Series<String, Number> series = new XYChart.Series<>();

        // --- Initialize with some threads ---
        for (int i = 1; i <= 3; i++) {
            String threadName = "T" + i;
            XYChart.Data<String, Number> data = new XYChart.Data<>(threadName, 0);
            threadDataMap.put(threadName, data);
            series.getData().add(data);
        }

        barChart.getData().add(series);

        // --- Layout ---
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(15));
        root.setCenter(barChart);

        Scene scene = new Scene(root, 600, 400);
        stage.setScene(scene);
        stage.show();

        // --- Simulate updates (like from seat reservations) ---
        new Thread(this::simulateThreadUpdates).start();
    }

    /**
     * Simulates success updates like a running reservation simulation.
     * In your real project, you'll call `updateSuccessCount(threadId)`
     * from inside your simulation manager when a thread reserves a seat.
     */
    private void simulateThreadUpdates() {
        try {
            for (int i = 0; i < 10; i++) {
                String thread = "T" + ((i % 3) + 1);
                updateSuccessCount(thread);
                Thread.sleep(500);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Updates the chart for a specific thread.
     */
    public void updateSuccessCount(String threadId) {
        Platform.runLater(() -> {
            XYChart.Data<String, Number> data = threadDataMap.get(threadId);
            if (data != null) {
                int current = data.getYValue().intValue();
                data.setYValue(current + 1);
            }
        });
    }

    public static void main(String[] args) {
        launch(args);
    }
}
