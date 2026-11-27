package model;

public class Equipment {
    private final String equipmentId;
    private final String name;

    public Equipment(String equipmentId, String name) {
        this.equipmentId = equipmentId;
        this.name = name;
    }

    public String getEquipmentId() {
        return equipmentId;
    }

    public String getName() {
        return name;
    }

    public boolean matches(String requirement) {
        return requirement != null && name.equalsIgnoreCase(requirement.trim());
    }
}
