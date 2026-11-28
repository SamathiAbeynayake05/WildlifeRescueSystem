package service;

import exception.InvalidPriorityException;
import model.PriorityLevel;
import model.RescueIncident;

public class PriorityCalculator {
    private static final int HIGH_THRESHOLD = 50;
    private static final int MEDIUM_THRESHOLD = 30;
    private static final String[] RISKY_PLACES = {
            "highway", "road", "railway", "river", "canal", "lake", "flood", "fire", "cliff", "industrial"
    };

    private final int criticalThreshold;

    public PriorityCalculator() {
        this(70);
    }

    public PriorityCalculator(int criticalThreshold) {
        this.criticalThreshold = criticalThreshold;
    }

    public int calculateScore(RescueIncident incident) throws InvalidPriorityException {
        if (incident == null || incident.getAnimal() == null || incident.getAnimal().getCondition() == null) {
            throw new InvalidPriorityException("Cannot calculate priority without the animal condition");
        }
        if (incident.getNumberOfAnimals() < 1) {
            throw new InvalidPriorityException("Number of animals must be at least 1");
        }

        int score = incident.getAnimal().getCondition().getWeight();
        if (incident.isImmediateDanger()) {
            score += 30;
        }
        score += Math.min(incident.getNumberOfAnimals(), 5) * 5;
        score += locationRisk(incident.getLocation());
        return score;
    }

    public PriorityLevel classify(int score) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative: " + score);
        }
        if (score >= criticalThreshold) {
            return PriorityLevel.CRITICAL;
        }
        if (score >= HIGH_THRESHOLD) {
            return PriorityLevel.HIGH;
        }
        if (score >= MEDIUM_THRESHOLD) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }

    private int locationRisk(String location) {
        String text = location.toLowerCase();
        for (String place : RISKY_PLACES) {
            if (text.contains(place)) {
                return 15;
            }
        }
        return 0;
    }
}
