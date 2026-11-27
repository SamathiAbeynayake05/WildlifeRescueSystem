
package model;

import java.util.ArrayList;
import java.util.List;

public class RescueIncident {

    private final String incidentId;
    private final Reporter reporter;
    private final Animal animal;
    private final String location;
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private final List<String> specialRequirements;

    private int priorityScore;
    private PriorityLevel priority;
    private IncidentStatus status;
    private RescueTeam assignedTeam;

    public RescueIncident(String incidentId,
                          Reporter reporter,
                          Animal animal,
                          String location,
                          int numberOfAnimals,
                          boolean immediateDanger,
                          List<String> specialRequirements) {

        this.incidentId = incidentId;
        this.reporter = reporter;
        this.animal = animal;
        this.location = location;
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
        this.specialRequirements = new ArrayList<>(specialRequirements);

        this.priorityScore = 0;
        this.priority = PriorityLevel.LOW;
        this.status = IncidentStatus.REPORTED;
        this.assignedTeam = null;
    }
}
