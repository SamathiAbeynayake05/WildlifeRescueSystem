package model;

import java.util.List;

public class Bird extends Animal {
    private final double wingSpan;

    public Bird(String species, AnimalCondition condition, double wingSpan) {
        super(species, condition);
        this.wingSpan = wingSpan;
    }

    public double getWingSpan() { return wingSpan; }

    @Override
    public String getAnimalType() { return "Bird"; }

    @Override
    public String getDetail() { return String.valueOf(wingSpan); }
    @Override
    public List<String> getRequiredSkills() { return List.of("bird handling"); }

}