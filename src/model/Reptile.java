package model;

public class Reptile extends Animal {
    private final boolean venomous;

    public Reptile(String species, AnimalCondition condition, boolean venomous) {
        super(species, condition);
        this.venomous = venomous;
    }

    public boolean isVenomous() { return venomous; }

    @Override
    public String getAnimalType() { return "Reptile"; }

    @Override
    public String getDetail() { return String.valueOf(venomous); }
}