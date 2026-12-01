package model;

import exception.InvalidAnimalTypeException;

public enum AnimalType {
    BIRD("Bird", "bird handling"),
    REPTILE("Reptile", "reptile handling"),
    MAMMAL("Mammal", "mammal handling");

    private final String label;
    private final String requiredSkill;

    AnimalType(String label, String requiredSkill) {
        this.label = label;
        this.requiredSkill = requiredSkill;
    }

    public String getLabel() { return label; }
    public String getRequiredSkill() { return requiredSkill; }

    // turns the typed text ("bird", " MAMMAL ") into the enum, or throws E01
    public static AnimalType fromText(String text) throws InvalidAnimalTypeException {
        if (text != null) {
            for (AnimalType t : values()) {
                if (t.label.equalsIgnoreCase(text.trim())) {
                    return t;
                }
            }
        }
        throw new InvalidAnimalTypeException("Invalid animal type: " + text + ". Use bird, reptile or mammal.");
    }
}