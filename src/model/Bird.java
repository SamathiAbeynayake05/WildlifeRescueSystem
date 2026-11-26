
package model;

public class Bird extends Animal {

    public Bird(String animalId, String species, AnimalCondition condition) {
        super(animalId, species, condition);
    }

    @Override
    public String getAnimalType() {
        return "Bird";
    }
}
