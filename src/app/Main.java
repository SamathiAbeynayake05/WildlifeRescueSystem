package app;

import model.*;
import service.FileManager;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;
import tasks.IncidentProcessor;
import tasks.PriorityTask;
import tasks.TeamSearchTask;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) throws Exception {
        FileManager fm = new FileManager("data/teams.csv", "data/incidents.csv");
        IncidentManager manager = new IncidentManager(fm);

        Reporter r = new Reporter("P9", "Tharindu", "0701112233", "Public");
        Queue<RescueIncident> queue = new ConcurrentLinkedQueue<>();
        queue.add(new RescueIncident("INC101", r, new Mammal("Dog", AnimalCondition.INJURED, "short"), "Galle Road", 1, true));
        queue.add(new RescueIncident("INC102", r, new Bird("Crow", AnimalCondition.TRAPPED, 0.5), "Kandy lake", 1, false));
        queue.add(new RescueIncident("INC103", r, new Reptile("Cobra", AnimalCondition.DISPLACED, true), "Garden", 1, false));
        queue.add(new RescueIncident("INC104", r, new Mammal("Cat", AnimalCondition.ABANDONED, "long"), "Market", 3, false));
        queue.add(new RescueIncident("INC105", r, new Bird("Owl", AnimalCondition.INJURED, 1.0), "Railway track", 1, true));

        ExecutorService pool = Executors.newFixedThreadPool(3);
        for (int i = 0; i < 3; i++) {
            pool.submit(new IncidentProcessor(queue, manager));
        }
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);
        System.out.println("Incidents now: " + manager.getIncidents().size());

        ExecutorService pool2 = Executors.newFixedThreadPool(3);
        PriorityCalculator calc = new PriorityCalculator();
        TeamMatcher matcher = new TeamMatcher();
        for (RescueIncident inc : manager.getIncidents()) {
            pool2.submit(new PriorityTask(inc, calc));
            pool2.submit(new TeamSearchTask(inc, manager.getTeams(), matcher));
        }
        pool2.shutdown();
        pool2.awaitTermination(10, TimeUnit.SECONDS);
    }
}