package tasks;

import model.RescueIncident;
import model.RescueTeam;
import service.TeamMatcher;
import util.AppLogger;

import java.util.ArrayList;
import java.util.List;

public class TeamSearchTask implements Runnable {

    private final RescueIncident incident;
    private final List<RescueTeam> teams;
    private final TeamMatcher matcher;
    private volatile List<RescueTeam> result = new ArrayList<>();

    public TeamSearchTask(RescueIncident incident, List<RescueTeam> teams, TeamMatcher matcher) {
        this.incident = incident;
        this.teams = teams;
        this.matcher = matcher;
    }

    @Override
    public void run() {
        result = matcher.findSuitableTeams(incident, teams);
        AppLogger.get().info("Team search for " + incident.getIncidentId()
                + ": " + result.size() + " match(es)");
        System.out.println(Thread.currentThread().getName() + ": " + incident.getIncidentId()
                + " -> " + result.size() + " suitable team(s)");
    }

    public List<RescueTeam> getResult() {
        return result;
    }
}