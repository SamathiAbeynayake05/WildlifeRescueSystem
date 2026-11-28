package model;

import exception.MissingLocationException;
import java.util.List;
import java.util.ArrayList;

public class RescueIncident {
    private final String incidentId;
    private final Reporter reporter;
    private final Animal animal;
    private final String location;
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private int priorityScore;
    private PriorityLevel priority;
    private IncidentStatus status = IncidentStatus.REPORTED;

    public RescueIncident(String incidentId, Reporter reporter, Animal animal, String location,
                          int numberOfAnimals, boolean immediateDanger) throws MissingLocationException {
        if (location == null || location.isBlank()) {
            throw new MissingLocationException("Location is required");
        }
        this.incidentId = incidentId;
        this.reporter = reporter;
        this.animal = animal;
        this.location = location.trim();
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
    }

    public String getIncidentId() { return incidentId; }
    public Reporter getReporter() { return reporter; }
    public Animal getAnimal() { return animal; }
    public String getLocation() { return location; }
    public int getNumberOfAnimals() { return numberOfAnimals; }
    public boolean isImmediateDanger() { return immediateDanger; }
    public int getPriorityScore() { return priorityScore; }
    public PriorityLevel getPriority() { return priority; }
    public IncidentStatus getStatus() { return status; }

    public void setPriority(int score, PriorityLevel level) {
        this.priorityScore = score;
        this.priority = level;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }
    private final List<String> specialRequirements = new ArrayList<>();

    public List<String> getSpecialRequirements() { return specialRequirements; }
    public void addRequirement(String item) { specialRequirements.add(item); }
}