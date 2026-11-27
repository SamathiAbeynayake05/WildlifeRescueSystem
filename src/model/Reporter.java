package model;

public class Reporter extends Person {
    private final String reporterType;

    public Reporter(String personId, String name, String contactNumber, String reporterType) {
        super(personId, name, contactNumber);
        this.reporterType = reporterType == null || reporterType.isBlank() ? "Public" : reporterType;
    }

    public String getReporterType() {
        return reporterType;
    }
}
