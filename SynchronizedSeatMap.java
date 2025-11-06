package osproj;

/**
 * SeatMap implementation using the synchronized keyword for mutual exclusion.
 * This demonstrates Java's built-in monitor locks on object instances.
 * 
 * Each method is synchronized, meaning only one thread can execute any 
 * synchronized method of this object at a time.
 */
public class SynchronizedSeatMap implements SeatMap {

    private final int[] seats;

    /**
     * Create a SynchronizedSeatMap with the given number of seats.
     *
     * @param totalSeats number of seats (must be > 0)
     */
    public SynchronizedSeatMap(int totalSeats) {
        if (totalSeats <= 0) {
            throw new IllegalArgumentException("totalSeats must be > 0");
        }
        seats = new int[totalSeats];
        // all seats default to 0 (available)
    }

    @Override
    public synchronized boolean isAvailable(int seatId) {
        validateSeatId(seatId);
        return seats[seatId] == 0;
    }

    @Override
    public synchronized boolean tryReserve(int seatId, int threadId) {
        validateSeatId(seatId);
        if (seats[seatId] == 0) {
            seats[seatId] = threadId;
            return true;
        }
        return false;
    }

    @Override
    public synchronized int getCurrentHolder(int seatId) {
        validateSeatId(seatId);
        return seats[seatId];
    }

    @Override
    public int getTotalSeats() {
        return seats.length;
    }

    private void validateSeatId(int seatId) {
        if (seatId < 0 || seatId >= seats.length) {
            throw new IndexOutOfBoundsException("seatId out of range: " + seatId);
        }
    }
}