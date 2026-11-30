package tasks;

import exception.RescueException;
import model.RescueIncident;
import service.IncidentManager;
import util.AppLogger;

import java.util.Queue;

public class IncidentProcessor implements Runnable {

    private final Queue<RescueIncident> reportQueue;
    private final IncidentManager manager;

    public IncidentProcessor(Queue<RescueIncident> reportQueue, IncidentManager manager) {
        this.reportQueue = reportQueue;
        this.manager = manager;
    }

    @Override
    public void run() {
        String thread = Thread.currentThread().getName();
        RescueIncident incident;
        while ((incident = reportQueue.poll()) != null) {
            try {
                manager.addIncident(incident);
                AppLogger.get().info("Processed report " + incident.getIncidentId());
                System.out.println(thread + ": processed " + incident.getIncidentId());
            } catch (RescueException e) {
                AppLogger.get().warning("Rejected report " + incident.getIncidentId() + ": " + e.getMessage());
                System.out.println(thread + ": rejected " + incident.getIncidentId() + " - " + e.getMessage());
            }
        }
    }
}