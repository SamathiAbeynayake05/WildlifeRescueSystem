
package model;

import java.util.ArrayList;
import java.util.List;

public class RescueTeam {

    private final String teamId;
    private final List<String> members;
    private final List<String> animalCategories;
    private final List<String> skills;
    private final List<Equipment> equipment;
    private final int maxIncidents;

    private TeamStatus status;
    private int currentWorkload;

    public RescueTeam(String teamId,
                      List<String> members,
                      List<String> animalCategories,
                      List<String> skills,
                      List<Equipment> equipment,
                      int maxIncidents) {

        this.teamId = teamId;
        this.members = new ArrayList<>(members);
        this.animalCategories = new ArrayList<>(animalCategories);
        this.skills = new ArrayList<>(skills);
        this.equipment = new ArrayList<>(equipment);
        this.maxIncidents = maxIncidents;

        this.status = TeamStatus.AVAILABLE;
        this.currentWorkload = 0;
    }

    public String getTeamId() {
        return teamId;
    }
}
