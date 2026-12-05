
package service;

import exception.DuplicateIncidentException;
import exception.InvalidPriorityException;
import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.RescueException;
import exception.TeamUnavailableException;
import model.IncidentStatus;
import model.PriorityLevel;
import model.RescueIncident;
import model.RescueTeam;
import util.AppLogger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

public class IncidentManager {

    private static final Logger log = AppLogger.get();

    private final List<RescueIncident> incidents = new ArrayList<>();
    private final List<RescueTeam> teams = new ArrayList<>();
    private final PriorityCalculator priorityCalculator = new PriorityCalculator();
    private final TeamMatcher teamMatcher = new TeamMatcher();
    private final FileManager fileManager;

    public IncidentManager(FileManager fileManager) throws RescueException {
        this.fileManager = fileManager;
        teams.addAll(fileManager.loadTeams());
        incidents.addAll(fileManager.loadIncidents(teams));
    }

    public synchronized void addIncident(RescueIncident incident) throws RescueException {
        for (RescueIncident existing : incidents) {
            if (existing.getIncidentId().equalsIgnoreCase(incident.getIncidentId())) {
                log.warning("Duplicate incident rejected: " + incident.getIncidentId());
                throw new DuplicateIncidentException(
                        "Incident ID already exists: " + incident.getIncidentId());
            }
        }

        assessPriority(incident);
        incidents.add(incident);
        fileManager.saveIncidents(incidents);

        log.info("Incident added: " + incident.getIncidentId()
                + " priority " + incident.getPriority());
    }

    public synchronized PriorityLevel assessPriority(RescueIncident incident)
            throws InvalidPriorityException {

        int score = priorityCalculator.calculateScore(incident);
        PriorityLevel level = priorityCalculator.classify(score);
        incident.setPriority(score, level);

        return level;
    }

    public synchronized List<RescueTeam> findSuitableTeams(RescueIncident incident)
            throws RescueException {

        List<RescueTeam> suitable = teamMatcher.findSuitableTeams(incident, teams);

        if (suitable.isEmpty() && incident.getStatus() == IncidentStatus.REPORTED) {
            incident.setStatus(IncidentStatus.PENDING_ASSIGNMENT);
            fileManager.saveIncidents(incidents);

            log.info("No suitable team for " + incident.getIncidentId()
                    + ", marked PENDING_ASSIGNMENT");
        }

        return suitable;
    }

    // Assigns a rescue team and records the coordinator responsible
    public synchronized void assignTeam(String incidentId, String teamId,
                                        String coordinatorId) throws RescueException {
        if (coordinatorId == null || coordinatorId.isBlank()) {
            throw new RescueException("A coordinator ID is required to assign a team", "E11");
        }
        RescueIncident incident = findIncident(incidentId);
        RescueTeam team = findTeam(teamId);

        if (!incident.getStatus().canMoveTo(IncidentStatus.ASSIGNED)) {
            log.warning("Assignment refused: " + incidentId
                    + " is " + incident.getStatus());

            throw new RescueException(
                    "Incident " + incidentId + " is " + incident.getStatus()
                            + " and cannot be assigned", "E11");
        }

        if (!team.isAvailable()) {
            log.warning("Assignment refused: team " + teamId + " is not available");
            throw new TeamUnavailableException(
                    "Team " + teamId + " is not available");
        }

        List<String> missing =
                team.missingEquipment(incident.getSpecialRequirements());

        if (!missing.isEmpty()) {
            log.warning("Assignment refused: team " + teamId
                    + " is missing " + String.join(", ", missing));

            throw new MissingEquipmentException(
                    "Team " + teamId + " is missing: "
                            + String.join(", ", missing));
        }

        // Assign the team and record the coordinator ID
        incident.assignTeam(team, coordinatorId);

        team.incrementWorkload();
        incident.setStatus(IncidentStatus.ASSIGNED);

        fileManager.saveTeams(teams);
        fileManager.saveIncidents(incidents);

        log.info("Incident " + incidentId + " assigned to team "
                + teamId + " by coordinator " + coordinatorId);
    }

    public synchronized void updateStatus(String incidentId, IncidentStatus newStatus)
            throws RescueException {

        RescueIncident incident = findIncident(incidentId);

        if (incident.getStatus() == newStatus) {
            throw new RescueException(
                    "Incident " + incidentId + " is already " + newStatus, "E11");
        }

        if (newStatus == IncidentStatus.ASSIGNED) {
            log.warning("Status change refused for " + incidentId
                    + ": use team assignment");

            throw new RescueException(
                    "Use 'Assign rescue team' (option 5) to assign a team", "E11");
        }

        if (!incident.getStatus().canMoveTo(newStatus)) {
            log.warning("Status change refused for " + incidentId + ": "
                    + incident.getStatus() + " to " + newStatus);

            throw new RescueException(
                    "Cannot change status from " + incident.getStatus()
                            + " to " + newStatus, "E11");
        }

        incident.setStatus(newStatus);

        if (newStatus == IncidentStatus.RESOLVED
                && incident.getAssignedTeam() != null) {
            incident.getAssignedTeam().decrementWorkload();
        }

        fileManager.saveTeams(teams);
        fileManager.saveIncidents(incidents);

        log.info("Incident " + incidentId + " status changed to " + newStatus);
    }

    public synchronized void registerTeam(RescueTeam team) throws RescueException {
        for (RescueTeam existing : teams) {
            if (existing.getTeamId().equalsIgnoreCase(team.getTeamId())) {
                log.warning("Duplicate team rejected: " + team.getTeamId());

                throw new InvalidTeamException(
                        "Team ID already exists: " + team.getTeamId());
            }
        }

        teams.add(team);
        fileManager.saveTeams(teams);

        log.info("Team registered: " + team.getTeamId());
    }

    public synchronized String generateReport() throws RescueException {
        List<RescueIncident> completed = new ArrayList<>();
        List<RescueIncident> pending = new ArrayList<>();

        for (RescueIncident incident : incidents) {
            if (incident.getStatus() == IncidentStatus.RESOLVED) {
                completed.add(incident);
            } else {
                pending.add(incident);
            }
        }

        pending.sort(
                Comparator.comparingInt(RescueIncident::getPriorityScore).reversed());

        StringBuilder sb = new StringBuilder();

        sb.append("RESCUE REPORT\n");
        sb.append("Total incidents: ").append(incidents.size()).append("\n\n");

        sb.append("Completed (").append(completed.size()).append(")\n");

        for (RescueIncident i : completed) {
            sb.append("  ").append(describe(i)).append("\n");
        }

        sb.append("\nPending (").append(pending.size()).append(")\n");

        for (RescueIncident i : pending) {
            sb.append("  ").append(describe(i)).append("\n");
        }

        String text = sb.toString();

        fileManager.writeReport(text);
        log.info("Rescue report generated");

        return text;
    }

    private String describe(RescueIncident i) {
        String team = i.getAssignedTeam() == null
                ? "no team"
                : i.getAssignedTeam().getTeamId();

        String assignedBy = i.getAssignedBy() == null
                ? "unknown"
                : i.getAssignedBy();

        return i.getIncidentId() + " | " + i.getAnimal().getSpecies()
                + " | " + i.getLocation()
                + " | " + i.getPriority() + " (" + i.getPriorityScore() + ")"
                + " | " + i.getStatus()
                + " | Team: " + team
                + " | Assigned by: " + assignedBy;
    }

    private RescueIncident findIncident(String id) throws RescueException {
        for (RescueIncident i : incidents) {
            if (i.getIncidentId().equalsIgnoreCase(id)) {
                return i;
            }
        }

        throw new RescueException("Incident not found: " + id, "E10");
    }

    private RescueTeam findTeam(String id) throws InvalidTeamException {
        for (RescueTeam t : teams) {
            if (t.getTeamId().equalsIgnoreCase(id)) {
                return t;
            }
        }

        throw new InvalidTeamException("Team not found: " + id);
    }

    public synchronized List<RescueIncident> getIncidents() {
        return new ArrayList<>(incidents);
    }

    public synchronized List<RescueTeam> getTeams() {
        return new ArrayList<>(teams);
    }

    public synchronized RescueIncident getIncident(String id) throws RescueException {
        return findIncident(id);
    }

    public synchronized String nextIncidentId() {
        int max = 0;

        for (RescueIncident i : incidents) {
            String id = i.getIncidentId();

            if (id.toUpperCase().startsWith("INC")) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(3)));
                } catch (NumberFormatException e) {
                    // Ignore IDs that are not in the INC001 style
                }
            }
        }

        return String.format("INC%03d", max + 1);
    }
}
