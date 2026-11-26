
package model;

public class Reptile extends Animal {

    public Reptile(String animalId, String species, AnimalCondition condition) {
        super(animalId, species, condition);
    }

    @Override
    public String getAnimalType() {
        return "Reptile";
    }
}
