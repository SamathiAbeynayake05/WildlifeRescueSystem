
package model;

public abstract class Animal {

    private String animalId;
    private String species;
    private AnimalCondition condition;

    public Animal(String animalId, String species, AnimalCondition condition) {
        this.animalId = animalId;
        this.species = species;
        this.condition = condition;
    }

    public String getAnimalId() {
        return animalId;
    }

    public String getSpecies() {
        return species;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    public void setCondition(AnimalCondition condition) {
        this.condition = condition;
    }

    public abstract String getAnimalType();
}
