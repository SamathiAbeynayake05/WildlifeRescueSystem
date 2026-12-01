package model;
public class RescueCoordinator extends Person {
    private final String department;

    public RescueCoordinator(String personId, String name, String contactNumber, String department) {
        super(personId, name, contactNumber);
        this.department = department;
    }

    public String getDepartment() { return department; }

    @Override
    public String getRole() {
        return "Coordinator - " + department;
    }
}