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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class IncidentManager {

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
                throw new DuplicateIncidentException("Incident ID already exists: " + incident.getIncidentId());
            }
        }
        assessPriority(incident);
        incidents.add(incident);
        fileManager.saveIncidents(incidents);
    }

    public synchronized PriorityLevel assessPriority(RescueIncident incident) throws InvalidPriorityException {
        int score = priorityCalculator.calculateScore(incident);
        PriorityLevel level = priorityCalculator.classify(score);
        incident.setPriority(score, level);
        return level;
    }

    public synchronized List<RescueTeam> findSuitableTeams(RescueIncident incident) throws RescueException {
        List<RescueTeam> suitable = teamMatcher.findSuitableTeams(incident, teams);
        if (suitable.isEmpty() && incident.getStatus() == IncidentStatus.REPORTED) {
            incident.setStatus(IncidentStatus.PENDING_ASSIGNMENT);
            fileManager.saveIncidents(incidents);
        }
        return suitable;
    }

    public synchronized void assignTeam(String incidentId, String teamId) throws RescueException {
        RescueIncident incident = findIncident(incidentId);
        RescueTeam team = findTeam(teamId);

        if (!incident.getStatus().canMoveTo(IncidentStatus.ASSIGNED)) {
            throw new RescueException("Incident " + incidentId + " is " + incident.getStatus()
                    + " and cannot be assigned", "E11");
        }
        if (!team.isAvailable()) {
            throw new TeamUnavailableException("Team " + teamId + " is not available");
        }
        List<String> missing = team.missingEquipment(incident.getSpecialRequirements());
        if (!missing.isEmpty()) {
            throw new MissingEquipmentException("Team " + teamId + " is missing: " + String.join(", ", missing));
        }

        incident.assignTeam(team);
        team.incrementWorkload();
        incident.setStatus(IncidentStatus.ASSIGNED);
        fileManager.saveTeams(teams);
        fileManager.saveIncidents(incidents);
    }

    public synchronized void updateStatus(String incidentId, IncidentStatus newStatus) throws RescueException {
        RescueIncident incident = findIncident(incidentId);
        if (!incident.getStatus().canMoveTo(newStatus)) {
            throw new RescueException("Cannot change status from " + incident.getStatus()
                    + " to " + newStatus, "E11");
        }
        incident.setStatus(newStatus);
        if (newStatus == IncidentStatus.RESOLVED && incident.getAssignedTeam() != null) {
            incident.getAssignedTeam().decrementWorkload();
        }
        fileManager.saveTeams(teams);
        fileManager.saveIncidents(incidents);
    }

    public synchronized void registerTeam(RescueTeam team) throws RescueException {
        for (RescueTeam existing : teams) {
            if (existing.getTeamId().equalsIgnoreCase(team.getTeamId())) {
                throw new InvalidTeamException("Team ID already exists: " + team.getTeamId());
            }
        }
        teams.add(team);
        fileManager.saveTeams(teams);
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
        pending.sort(Comparator.comparingInt(RescueIncident::getPriorityScore).reversed());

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
        return text;
    }

    private   String describe(RescueIncident i) {
        String team = i.getAssignedTeam() == null ? "no team" : i.getAssignedTeam().getTeamId();
        return i.getIncidentId() + " | " + i.getAnimal().getSpecies() + " | " + i.getLocation()
                + " | " + i.getPriority() + " (" + i.getPriorityScore() + ") | "
                + i.getStatus() + " | " + team;
    }

    private RescueIncident findIncident(String id) throws RescueException {
        for (RescueIncident i : incidents) {
            if (i.getIncidentId().equalsIgnoreCase(id)) return i;
        }
        throw new RescueException("Incident not found: " + id, "E10");
    }

    private RescueTeam findTeam(String id) throws InvalidTeamException {
        for (RescueTeam t : teams) {
            if (t.getTeamId().equalsIgnoreCase(id)) return t;
        }
        throw new InvalidTeamException("Team not found: " + id);
    }

    public synchronized List<RescueIncident> getIncidents() { return new ArrayList<>(incidents); }
    public synchronized List<RescueTeam> getTeams() { return new ArrayList<>(teams); }
}