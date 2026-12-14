package com.belka.petitplanettracker;

final class TrackerStatus {
    static volatile String status = "No modes selected";
    static volatile String details = "select one or more modes";
    static volatile boolean serviceRunning = false;

    private TrackerStatus() {
    }
}
