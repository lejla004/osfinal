/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package osproj;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SeatMap implementation using spin locks per seat.
 * Demonstrates lock-free checking with busy-waiting.
 */
public class SpinLockSeatMap implements SeatMap {

    private final int totalSeats;
    private final AtomicBoolean[] locks;    // spin lock per seat
    private final int[] owners;             // threadId owning each seat

    public SpinLockSeatMap(int totalSeats) {
        this.totalSeats = totalSeats;
        this.locks = new AtomicBoolean[totalSeats];
        this.owners = new int[totalSeats];

        for (int i = 0; i < totalSeats; i++) {
            locks[i] = new AtomicBoolean(false);
            owners[i] = 0; // 0 = free
        }
    }

    @Override
    public boolean isAvailable(int seatId) {
        return owners[seatId] == 0;
    }

    @Override
    public boolean tryReserve(int seatId, int threadId) {
        // Spin until lock acquired
        while (!locks[seatId].compareAndSet(false, true)) {
            Thread.yield(); // prevent CPU hogging
        }

        try {
            if (owners[seatId] == 0) {
                owners[seatId] = threadId;
                return true;
            } else {
                return false;
            }
        } finally {
            locks[seatId].set(false);
        }
    }

    @Override
    public int getCurrentHolder(int seatId) {
        return owners[seatId];
    }

    @Override
    public int getTotalSeats() {
        return totalSeats;
    }

   
    public void reset() {
        for (int i = 0; i < totalSeats; i++) {
            owners[i] = 0;
            locks[i].set(false);
        }
    }
}
