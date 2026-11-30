package model;

import exception.InvalidTeamException;
import util.CsvUtil;

import java.util.ArrayList;
import java.util.List;

public class RescueTeam {

    private final String teamId;
    private final List<String> members;
    private final List<String> animalCategories;
    private final List<String> skills;
    private final List<Equipment> equipment;
    private final int maxIncidents;

    private TeamStatus status;
    private int currentWorkload;

    public RescueTeam(String teamId,
                      List<String> members,
                      List<String> animalCategories,
                      List<String> skills,
                      List<Equipment> equipment,
                      int maxIncidents) throws InvalidTeamException {

        if (teamId == null || teamId.isBlank()) {
            throw new InvalidTeamException("Team ID is required");
        }
        if (members == null || members.isEmpty()) {
            throw new InvalidTeamException("A team needs at least one member");
        }
        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new InvalidTeamException("A team needs at least one animal category");
        }
        if (skills == null || skills.isEmpty()) {
            throw new InvalidTeamException("A team needs at least one skill");
        }
        if (maxIncidents < 1) {
            throw new InvalidTeamException("Maximum incidents must be at least 1");
        }

        this.teamId = teamId;
        this.members = new ArrayList<>(members);
        this.animalCategories = new ArrayList<>(animalCategories);
        this.skills = new ArrayList<>(skills);
        this.equipment = equipment == null ? new ArrayList<>() : new ArrayList<>(equipment);
        this.maxIncidents = maxIncidents;

        this.status = TeamStatus.AVAILABLE;
        this.currentWorkload = 0;
    }

    public String getTeamId() { return teamId; }
    public List<String> getMembers() { return members; }
    public List<String> getAnimalCategories() { return animalCategories; }
    public List<String> getSkills() { return skills; }
    public List<Equipment> getEquipment() { return equipment; }
    public int getMaxIncidents() { return maxIncidents; }

    public synchronized TeamStatus getStatus() { return status; }
    public synchronized void setStatus(TeamStatus status) { this.status = status; }
    public synchronized int getCurrentWorkload() { return currentWorkload; }

    public synchronized boolean isAvailable() {
        return status == TeamStatus.AVAILABLE && currentWorkload < maxIncidents;
    }

    public synchronized void incrementWorkload() { currentWorkload++; }
    public synchronized void decrementWorkload() { if (currentWorkload > 0) currentWorkload--; }

    public boolean canHandle(RescueIncident incident) {
        String type = incident.getAnimal().getAnimalType();
        boolean categoryOk = animalCategories.stream().anyMatch(c -> c.equalsIgnoreCase(type));

        boolean skillOk = false;
        for (String needed : incident.getAnimal().getRequiredSkills()) {
            for (String have : skills) {
                if (have.equalsIgnoreCase(needed)) skillOk = true;
            }
        }

        boolean equipmentOk = true;
        for (String req : incident.getSpecialRequirements()) {
            boolean found = false;
            for (Equipment e : equipment) {
                if (e.matches(req)) found = true;
            }
            if (!found) equipmentOk = false;
        }
        return categoryOk && skillOk && equipmentOk;
    }

    public List<String> missingEquipment(List<String> required) {
        List<String> missing = new ArrayList<>();
        for (String req : required) {
            boolean found = false;
            for (Equipment e : equipment) {
                if (e.matches(req)) found = true;
            }
            if (!found) missing.add(req);
        }
        return missing;
    }

    public synchronized String toCSV() {
        List<String> equipmentNames = new ArrayList<>();
        for (Equipment e : equipment) {
            equipmentNames.add(e.getName());
        }
        return CsvUtil.join(teamId,
                CsvUtil.joinList(members),
                CsvUtil.joinList(animalCategories),
                CsvUtil.joinList(skills),
                CsvUtil.joinList(equipmentNames),
                status, maxIncidents, currentWorkload);
    }
}