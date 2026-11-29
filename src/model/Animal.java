package model;

import exception.InvalidAnimalTypeException;

import java.util.List;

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
    public abstract List<String> getRequiredSkills();
    public static Animal create(String type, String species, AnimalCondition condition, String detail)
            throws InvalidAnimalTypeException {
        if (type == null) {
            throw new InvalidAnimalTypeException("Animal type is missing");
        }
        switch (type.trim().toLowerCase()) {
            case "bird":
                return new Bird(species, condition, parseDouble(detail));
            case "reptile":
                return new Reptile(species, condition, Boolean.parseBoolean(detail));
            case "mammal":
                return new Mammal(species, condition, detail);
            default:
                throw new InvalidAnimalTypeException("Invalid animal type '" + type + "' (use bird, reptile or mammal)");
        }
    }

    private static double parseDouble(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}