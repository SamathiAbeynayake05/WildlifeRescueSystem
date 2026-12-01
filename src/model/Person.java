package model;
public abstract class Person {
    private final String personId;
    private final String name;
    private final String contactNumber;

    public Person(String personId, String name, String contactNumber) {
        this.personId = personId;
        this.name = name;
        this.contactNumber = contactNumber;
    }

    public String getPersonId() { return personId; }
    public String getName() { return name; }
    public String getContactNumber() { return contactNumber; }

    // every kind of person describes their own role
    public abstract String getRole();

    @Override
    public String toString() {
        return name + " (" + getRole() + ")";
    }
}