package app;

import model.*;
import service.FileManager;
import service.IncidentManager;

import java.util.List;

public class Main {
    public static void main(String[] args) throws Exception {
        FileManager fm = new FileManager("data/teams.csv", "data/incidents.csv");
        IncidentManager manager = new IncidentManager(fm);

        Reporter r = new Reporter("P9", "Tharindu", "0701112233", "Public");
        Animal eagle = new Bird("Eagle", AnimalCondition.INJURED, 1.8);
        RescueIncident inc = new RescueIncident("INC010", r, eagle, "River bank", 1, false);

        manager.addIncident(inc);
        System.out.println("Priority: " + inc.getPriority() + " (" + inc.getPriorityScore() + ")");

        List<RescueTeam> suitable = manager.findSuitableTeams(inc);
        System.out.println("Suitable teams: " + suitable.size());

        manager.assignTeam("INC010", suitable.get(0).getTeamId());
        System.out.println("Status: " + inc.getStatus());

        manager.updateStatus("INC010", IncidentStatus.IN_PROGRESS);
        manager.updateStatus("INC010", IncidentStatus.RESOLVED);

        System.out.println(manager.generateReport());
    }
}