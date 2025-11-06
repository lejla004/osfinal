package osproj;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates random assignments for threads to seats.
 * Can optionally allow or disallow overlapping seat assignments.
 */
public class RandomAssignmentGenerator {

    private final Random random = new Random();

    /**
     * Generate a list of assignments.
     *
     * @param threadCount number of threads
     * @param totalSeats total number of seats
     * @param allowOverlap if true, multiple threads may target the same seat
     * @return list of assignments
     */
    public List<Assignment> generate(int threadCount, int totalSeats, boolean allowOverlap) {
        List<Assignment> assignments = new ArrayList<>();
        
        if (allowOverlap) {
            // Allow multiple threads to target the same seat (demonstrates race conditions)
            for (int t = 1; t <= threadCount; t++) {
                int seatId = random.nextInt(totalSeats);
                assignments.add(new Assignment(t, seatId));
            }
        } else {
            // Each thread gets a unique seat (no overlap)
            for (int t = 1; t <= threadCount; t++) {
                int seatId;
                boolean exists;
                do {
                    seatId = random.nextInt(totalSeats);
                    exists = false;
                    for (Assignment a : assignments) {
                        if (a.getSeatId() == seatId) {
                            exists = true;
                            break;
                        }
                    }
                } while (exists);
                
                assignments.add(new Assignment(t, seatId));
            }
        }
        
        return assignments;
    }
    
    /**
     * Generate assignments where all threads compete for the same seat.
     * Perfect for demonstrating race conditions!
     */
    public List<Assignment> generateThunderingHerd(int threadCount, int targetSeatId) {
        List<Assignment> assignments = new ArrayList<>();
        for (int t = 1; t <= threadCount; t++) {
            assignments.add(new Assignment(t, targetSeatId));
        }
        return assignments;
    }
}