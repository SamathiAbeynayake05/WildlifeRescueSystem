package service;

import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class TeamMatcher {

    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        List<RescueTeam> result = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (team.isAvailable() && team.canHandle(incident)) {
                result.add(team);
            }
        }
        return rank(result);
    }

    public List<RescueTeam> rank(List<RescueTeam> teams) {
        teams.sort(Comparator.comparingInt(RescueTeam::getCurrentWorkload));
        return teams;
    }
}