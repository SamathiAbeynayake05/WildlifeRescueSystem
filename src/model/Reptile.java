package model;

import java.util.List;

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
    @Override
    public List<String> getRequiredSkills() { return List.of("reptile handling"); }

}