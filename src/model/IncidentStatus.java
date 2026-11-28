package model;

public enum IncidentStatus {
    REPORTED, PENDING_ASSIGNMENT, ASSIGNED, IN_PROGRESS, RESOLVED;

    public boolean canMoveTo(IncidentStatus next) {
        switch (this) {
            case REPORTED:
                return next == PENDING_ASSIGNMENT || next == ASSIGNED;
            case PENDING_ASSIGNMENT:
                return next == ASSIGNED;
            case ASSIGNED:
                return next == IN_PROGRESS;
            case IN_PROGRESS:
                return next == RESOLVED;
            default:
                return false;
        }
    }
}