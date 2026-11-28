package model;

public class Mammal extends Animal {
    private final String furType;

    public Mammal(String species, AnimalCondition condition, String furType) {
        super(species, condition);
        this.furType = furType;
    }

    public String getFurType() { return furType; }

    @Override
    public String getAnimalType() { return "Mammal"; }

    @Override
    public String getDetail() { return furType; }
}