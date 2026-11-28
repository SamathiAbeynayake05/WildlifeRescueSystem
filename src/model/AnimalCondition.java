package model;

public enum AnimalCondition {
    INJURED(30), TRAPPED(25), ABANDONED(15), DISPLACED(10);

    private final int weight;

    AnimalCondition(int weight) {
        this.weight = weight;
    }

    public int getWeight() {
        return weight;
    }
}