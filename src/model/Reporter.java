package model;

public class Reporter extends Person {
    private final String reporterType;

    public Reporter(String personId, String name, String contactNumber, String reporterType) {
        super(personId, name, contactNumber);
        this.reporterType = reporterType;
    }

    public String getReporterType() { return reporterType; }

    @Override
    public String getRole() {
        return "Reporter - " + reporterType;
    }
}