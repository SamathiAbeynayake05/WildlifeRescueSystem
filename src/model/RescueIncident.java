
package model;

import exception.MissingLocationException;
import util.CsvUtil;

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

    private final List<String> specialRequirements = new ArrayList<>();

    private RescueTeam assignedTeam;
    private String assignedBy;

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

    public String getIncidentId() {
        return incidentId;
    }

    public Reporter getReporter() {
        return reporter;
    }

    public Animal getAnimal() {
        return animal;
    }

    public String getLocation() {
        return location;
    }

    public int getNumberOfAnimals() {
        return numberOfAnimals;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public int getPriorityScore() {
        return priorityScore;
    }

    public PriorityLevel getPriority() {
        return priority;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setPriority(int score, PriorityLevel level) {
        this.priorityScore = score;
        this.priority = level;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public List<String> getSpecialRequirements() {
        return specialRequirements;
    }

    public void addRequirement(String item) {
        specialRequirements.add(item);
    }

    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public String getAssignedBy() {
        return assignedBy;
    }

    // Used when loading existing incidents from CSV
    public void assignTeam(RescueTeam team) {
        this.assignedTeam = team;
    }

    // Used when a coordinator assigns a team
    public void assignTeam(RescueTeam team, String coordinatorId) {
        this.assignedTeam = team;
        this.assignedBy = coordinatorId;
    }

    public String toCSV() {
        String teamId = assignedTeam == null ? "" : assignedTeam.getTeamId();
        String level = priority == null ? "" : priority.name();

        return CsvUtil.join(
                incidentId,
                reporter.getPersonId(),
                reporter.getName(),
                reporter.getContactNumber(),
                reporter.getReporterType(),
                animal.getAnimalType(),
                animal.getSpecies(),
                animal.getCondition(),
                animal.getDetail(),
                location,
                numberOfAnimals,
                immediateDanger,
                CsvUtil.joinList(specialRequirements),
                priorityScore,
                level,
                status,
                teamId,
                assignedBy == null ? "" : assignedBy
        );
    }
}
