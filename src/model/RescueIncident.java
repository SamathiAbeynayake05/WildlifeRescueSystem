
package model;

import java.util.ArrayList;
import java.util.List;

public class RescueIncident {

    private String incidentId;
    private List<Animal> animals;
    private String location;
    private boolean immediateDanger;
    private String specialRequirements;
    private String reporterName;
    private String reporterContact;
    private PriorityLevel priority;
    private IncidentStatus status;

    public RescueIncident(String incidentId, List<Animal> animals,
                          String location, boolean immediateDanger,
                          String specialRequirements, String reporterName,
                          String reporterContact) {

        this.incidentId = incidentId;
        this.animals = new ArrayList<>(animals);
        this.location = location;
        this.immediateDanger = immediateDanger;
        this.specialRequirements = specialRequirements;
        this.reporterName = reporterName;
        this.reporterContact = reporterContact;
        this.priority = PriorityLevel.LOW;
        this.status = IncidentStatus.REPORTED;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public List<Animal> getAnimals() {
        return new ArrayList<>(animals);
    }

    public String getLocation() {
        return location;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public String getSpecialRequirements() {
        return specialRequirements;
    }

    public String getReporterName() {
        return reporterName;
    }

    public String getReporterContact() {
        return reporterContact;
    }

    public PriorityLevel getPriority() {
        return priority;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setPriority(PriorityLevel priority) {
        this.priority = priority;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }
}
