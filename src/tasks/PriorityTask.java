package tasks;

import exception.InvalidPriorityException;
import model.RescueIncident;
import service.PriorityCalculator;

public class PriorityTask implements Runnable {

    private final RescueIncident incident;
    private final PriorityCalculator calculator;

    public PriorityTask(RescueIncident incident, PriorityCalculator calculator) {
        this.incident = incident;
        this.calculator = calculator;
    }

    @Override
    public void run() {
        String thread = Thread.currentThread().getName();
        try {
            int score = calculator.calculateScore(incident);
            incident.setPriority(score, calculator.classify(score));
            System.out.println(thread + ": " + incident.getIncidentId() + " -> " + incident.getPriority());
        } catch (InvalidPriorityException e) {
            System.out.println(thread + ": " + incident.getIncidentId() + " failed: " + e.getMessage());
        }
    }
}