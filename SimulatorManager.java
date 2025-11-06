package osproj;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * SimulatorManager: starts reservation agents for assignments and watches completion.
 */
public class SimulatorManager {

    private final List<Assignment> assignments;
    private final SeatMap seatMap;
    private final ReservationApp gui;
    private final long delayMs;
    private ExecutorService executor;

    public SimulatorManager(List<Assignment> assignments, SeatMap seatMap, ReservationApp gui, long delayMs) {
        if (assignments == null) throw new IllegalArgumentException("assignments required");
        if (seatMap == null) throw new IllegalArgumentException("seatMap required");
        this.assignments = assignments;
        this.seatMap = seatMap;
        this.gui = gui;
        this.delayMs = Math.max(0, delayMs);
    }

    public void startSimulation() {
        stopSimulation();

        if (assignments.isEmpty()) {
            if (gui != null) gui.log("SimulationManager: no assignments to run.");
            return;
        }

        // notify gui start time
        if (gui != null) gui.notifySimulationStarted();

        executor = Executors.newFixedThreadPool(assignments.size());

        for (Assignment a : assignments) {
            // Create one agent per assignment (submit once)
            ReservationAgent agent = new ReservationAgent(
                    a.getThreadId(),
                    seatMap,
                    gui,
                    a.getSeatId(),
                    gui.getDelayControl(),
                    gui.getPauseController()
            );
            executor.submit(agent);
        }

        executor.shutdown();

        // watcher thread to log completion
        new Thread(() -> {
            try {
                boolean finished = executor.awaitTermination(60, TimeUnit.SECONDS);
                if (finished) {
                    if (gui != null) gui.log("Simulation completed.");
                } else {
                    if (gui != null) gui.log("Simulation did not finish within timeout.");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                if (gui != null) gui.log("Simulation watcher interrupted.");
            }
        }, "Simulation-Watcher").start();
    }

    public void stopSimulation() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdownNow();
            if (gui != null) gui.log("SimulationManager: requested shutdownNow.");
        }
    }
}
