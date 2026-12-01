package model;

import exception.InvalidAnimalTypeException;
import java.util.List;

public class Animal {
    private final AnimalType type;
    private final String species;
    private final AnimalCondition condition;
    private final String detail;   // optional note, e.g. "venomous", "wingspan 1.2m"

    public Animal(AnimalType type, String species, AnimalCondition condition, String detail) {
        this.type = type;
        this.species = species;
        this.condition = condition;
        this.detail = detail == null ? "" : detail.trim();
    }

    public static Animal create(String typeText, String species, AnimalCondition condition, String detail)
            throws InvalidAnimalTypeException {
        return new Animal(AnimalType.fromText(typeText), species, condition, detail);
    }

    public AnimalType getType() { return type; }
    public String getAnimalType() { return type.getLabel(); }
    public String getSpecies() { return species; }
    public AnimalCondition getCondition() { return condition; }
    public String getDetail() { return detail; }
    public List<String> getRequiredSkills() { return List.of(type.getRequiredSkill()); }
}