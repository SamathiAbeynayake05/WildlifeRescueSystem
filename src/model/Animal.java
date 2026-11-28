package model;

public abstract class Animal {
    private final String species;
    private final AnimalCondition condition;

    protected Animal(String species, AnimalCondition condition) {
        this.species = species;
        this.condition = condition;
    }

    public String getSpecies() { return species; }
    public AnimalCondition getCondition() { return condition; }

    public abstract String getAnimalType();
    public abstract String getDetail();
}