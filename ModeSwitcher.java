package osproj;

/**
 * Factory class that creates the appropriate SeatMap implementation
 * based on the selected mode.
 */


public class ModeSwitcher {

    public static SeatMap createSeatMap(String mode, int totalSeats) {
        switch (mode) {
            case "Locked":
                return new LockedSeatMap(totalSeats);
            case "LockFree":
                return new LockFreeSeatMap(totalSeats);
            case "Synchronized":
                return new SynchronizedSeatMap(totalSeats);
            case "ReadWriteLock":
                return new ReadWriteLockSeatMap(totalSeats);
            case "SpinLock":
                return new SpinLockSeatMap(totalSeats);
            default:
                throw new IllegalArgumentException("Unknown mode: " + mode);
        }
    }
}
