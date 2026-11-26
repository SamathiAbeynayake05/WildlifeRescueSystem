
package model;

public class Mammal extends Animal {

    public Mammal(String animalId, String species, AnimalCondition condition) {
        super(animalId, species, condition);
    }

    @Override
    public String getAnimalType() {
        return "Mammal";
    }
}
