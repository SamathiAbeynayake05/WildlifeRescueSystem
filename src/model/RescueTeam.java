
package model;

import java.util.ArrayList;
import java.util.List;

public class RescueTeam {

    private String teamId;
    private List<String> members;
    private List<String> supportedAnimalTypes;
    private List<String> skills;
    private List<String> equipment;
    private TeamStatus status;
    private int maxSimultaneousIncidents;
    private List<RescueIncident> assignedIncidents;

    public RescueTeam(String teamId, List<String> members,
                      List<String> supportedAnimalTypes,
                      List<String> skills, List<String> equipment,
                      int maxSimultaneousIncidents) {

        this.teamId = teamId;
        this.members = new ArrayList<>(members);
        this.supportedAnimalTypes = new ArrayList<>(supportedAnimalTypes);
        this.skills = new ArrayList<>(skills);
        this.equipment = new ArrayList<>(equipment);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
        this.status = TeamStatus.AVAILABLE;
        this.assignedIncidents = new ArrayList<>();
    }

    public String getTeamId() {
        return teamId;
    }

    public List<String> getMembers() {
        return new ArrayList<>(members);
    }

    public List<String> getSupportedAnimalTypes() {
        return new ArrayList<>(supportedAnimalTypes);
    }

    public List<String> getSkills() {
        return new ArrayList<>(skills);
    }

    public List<String> getEquipment() {
        return new ArrayList<>(equipment);
    }

    public TeamStatus getStatus() {
        return status;
    }

    public int getMaxSimultaneousIncidents() {
        return maxSimultaneousIncidents;
    }

    public List<RescueIncident> getAssignedIncidents() {
        return new ArrayList<>(assignedIncidents);
    }

    public void setStatus(TeamStatus status) {
        this.status = status;
    }
}
