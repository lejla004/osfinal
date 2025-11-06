package osproj;

import java.util.Random;
import javafx.application.Platform;

public class ReservationAgent implements Runnable {

    private final int threadId;
    private final SeatMap seatMap;
    private final ReservationApp gui;
    private final int targetSeatId;
    private final DelayControl delayControl;
    private final PauseController pauseController;

    public ReservationAgent(int threadId, SeatMap seatMap, ReservationApp gui,
                            int targetSeatId, DelayControl delayControl, PauseController pauseController) {
        this.threadId = threadId;
        this.seatMap = seatMap;
        this.gui = gui;
        this.targetSeatId = targetSeatId;
        this.delayControl = delayControl;
        this.pauseController = pauseController;
    }

    @Override

public void run() {
    try {
        // optional: small random delay to simulate real-world race
        Thread.sleep(new Random().nextInt(50));

        // Pause support
        pauseController.waitIfPaused();

        long start = System.currentTimeMillis();

        // Step 1: Check seat
        gui.logCheck(threadId, targetSeatId);

        // Step 2: Try to reserve seat using SpinLock
        boolean success = false;
        while (!success) {
            success = seatMap.tryReserve(targetSeatId, threadId);
            if (!success) {
                // Optionally: yield CPU to avoid busy waiting
                Thread.yield();
            }
            // Check pause inside spin
            pauseController.waitIfPaused();
            // Optional delay between attempts
            Thread.sleep(delayControl.getDelayMs());
        }

        long elapsed = System.currentTimeMillis() - start;

        // Step 3: Log outcome
        if (success) {
            gui.logReserveSuccess(threadId, targetSeatId, elapsed);
            gui.incrementThreadSuccess(threadId);
        } else {
            int winnerThread = seatMap.getCurrentHolder(targetSeatId);
            gui.logReserveFail(threadId, targetSeatId, elapsed, winnerThread);
            gui.incrementThreadFailure(threadId);
        }

        // Step 4: Update seat button in real-time (always show current owner)
        Platform.runLater(() -> gui.updateSeatButton(targetSeatId, seatMap.getCurrentHolder(targetSeatId)));

    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        gui.logInfo("Thread " + threadId + " interrupted.");
    }
}

    
}
