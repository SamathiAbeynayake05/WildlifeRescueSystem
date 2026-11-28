package app;

import model.*;
import service.PriorityCalculator;

public class Main {
    public static void main(String[] args) throws Exception {
        Reporter r = new Reporter("P1", "Sam", "0771234567", "Public");
        Animal dog = new Mammal("Dog", AnimalCondition.INJURED, "short");
        RescueIncident inc = new RescueIncident("INC001", r, dog, "Galle Road highway", 2, true);

        PriorityCalculator calc = new PriorityCalculator();
        int score = calc.calculateScore(inc);
        System.out.println(score + " -> " + calc.classify(score));   // 85 -> CRITICAL
    }
}