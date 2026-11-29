package app;

import model.*;
import service.FileManager;
import service.PriorityCalculator;
import service.TeamMatcher;

import java.util.List;

public class Main {
    public static void main(String[] args) throws Exception {
        Reporter r = new Reporter("P1", "Sam", "0771234567", "Public");
        Animal dog = new Mammal("Dog", AnimalCondition.INJURED, "short");
        RescueIncident inc = new RescueIncident("INC001", r, dog, "Galle Road highway", 2, true);

        PriorityCalculator calc = new PriorityCalculator();
        int score = calc.calculateScore(inc);
        System.out.println(score + " -> " + calc.classify(score));

        RescueTeam t1 = new RescueTeam("T1",
                List.of("Sam"), List.of("Mammal"), List.of("mammal handling"),
                List.of(), 3);

        RescueTeam t2 = new RescueTeam("T2",           // wrong skill
                List.of("Kamal"), List.of("Mammal"), List.of("bird handling"),
                List.of(), 3);

        RescueTeam t3 = new RescueTeam("T3",           // right skill, but unavailable
                List.of("Nimal"), List.of("Mammal"), List.of("mammal handling"),
                List.of(), 3);
        t3.setStatus(TeamStatus.UNAVAILABLE);

        TeamMatcher matcher = new TeamMatcher();
        List<RescueTeam> found = matcher.findSuitableTeams(inc, List.of(t1, t2, t3));
        System.out.println(found.size() + " team(s): " + found.get(0).getTeamId());

        FileManager fm = new FileManager("data/teams.csv", "data/incidents.csv");
        List<RescueTeam> loaded = fm.loadTeams();
        List<RescueIncident> incidents = fm.loadIncidents(loaded);
        System.out.println("Loaded " + loaded.size() + " teams, " + incidents.size() + " incidents");
        for (RescueIncident i : incidents) {
            System.out.println(i.toCSV());
        }
        fm.saveTeams(loaded);
        fm.saveIncidents(incidents);
    }
}