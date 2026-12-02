
package service;

import exception.*;
import model.Animal;
import model.AnimalCondition;
import model.Equipment;
import model.IncidentStatus;
import model.PriorityLevel;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import util.AppLogger;
import util.CsvUtil;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class FileManager {

    private static final Logger log = AppLogger.get();

    private final String teamsFile;
    private final String incidentsFile;

    public FileManager(String teamsFile, String incidentsFile) {
        this.teamsFile = teamsFile;
        this.incidentsFile = incidentsFile;
    }

    // Teams

    public List<RescueTeam> loadTeams()
            throws FileOperationException, InvalidCSVDataException {

        Path path = Paths.get(teamsFile);

        if (!Files.exists(path)) {
            log.severe("File not found: " + teamsFile);
            throw new FileOperationException("File not found: " + teamsFile);
        }

        List<RescueTeam> teams = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            reader.readLine(); // Skip the header line

            String line;
            int lineNo = 1;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isBlank()) {
                    continue;
                }

                teams.add(parseTeam(line, lineNo));
            }

        } catch (IOException e) {
            log.severe("Could not read " + teamsFile);
            throw new FileOperationException("Could not read " + teamsFile);
        }

        log.info("Loaded " + teams.size() + " team(s) from " + teamsFile);

        return teams;
    }

    private RescueTeam parseTeam(String line, int lineNo)
            throws InvalidCSVDataException {

        List<String> p = CsvUtil.split(line);

        if (p.size() != 8) {
            log.warning("Bad team row at line " + lineNo
                    + ": expected 8 columns but found " + p.size());

            throw new InvalidCSVDataException(
                    "Line " + lineNo + ": expected 8 columns but found " + p.size());
        }

        try {
            List<Equipment> equipment = new ArrayList<>();

            for (String name : CsvUtil.splitList(p.get(4))) {
                equipment.add(new Equipment(name, name));
            }

            RescueTeam team = new RescueTeam(
                    p.get(0),
                    CsvUtil.splitList(p.get(1)),
                    CsvUtil.splitList(p.get(2)),
                    CsvUtil.splitList(p.get(3)),
                    equipment,
                    Integer.parseInt(p.get(6))
            );

            team.setStatus(TeamStatus.valueOf(p.get(5)));

            int workload = Integer.parseInt(p.get(7));

            for (int i = 0; i < workload; i++) {
                team.incrementWorkload();
            }

            return team;

        } catch (IllegalArgumentException e) {
            log.warning("Bad team row at line " + lineNo
                    + ": invalid number or status");

            throw new InvalidCSVDataException(
                    "Line " + lineNo + ": invalid number or status");

        } catch (InvalidTeamException e) {
            log.warning("Bad team row at line " + lineNo + ": " + e.getMessage());

            throw new InvalidCSVDataException(
                    "Line " + lineNo + ": " + e.getMessage());
        }
    }

    public void saveTeams(List<RescueTeam> teams)
            throws FileOperationException {

        try (BufferedWriter writer =
                     Files.newBufferedWriter(Paths.get(teamsFile))) {

            writer.write(
                    "teamId,members,animalCategories,skills,equipment,status,maxIncidents,currentWorkload"
            );
            writer.newLine();

            for (RescueTeam team : teams) {
                writer.write(team.toCSV());
                writer.newLine();
            }

        } catch (IOException e) {
            log.severe("Could not write " + teamsFile);
            throw new FileOperationException("Could not write " + teamsFile);
        }
    }

    // Incidents

    public List<RescueIncident> loadIncidents(List<RescueTeam> teams)
            throws FileOperationException, InvalidCSVDataException {

        Path path = Paths.get(incidentsFile);

        if (!Files.exists(path)) {
            log.severe("File not found: " + incidentsFile);
            throw new FileOperationException("File not found: " + incidentsFile);
        }

        List<RescueIncident> incidents = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            reader.readLine(); // Skip the header

            String line;
            int lineNo = 1;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isBlank()) {
                    continue;
                }

                incidents.add(parseIncident(line, lineNo, teams));
            }

        } catch (IOException e) {
            log.severe("Could not read " + incidentsFile);
            throw new FileOperationException("Could not read " + incidentsFile);
        }

        log.info("Loaded " + incidents.size()
                + " incident(s) from " + incidentsFile);

        return incidents;
    }

    private RescueIncident parseIncident(
            String line, int lineNo, List<RescueTeam> teams)
            throws InvalidCSVDataException {

        List<String> p = CsvUtil.split(line);

        // Accept both the original 17-column format and the new 18-column format
        if (p.size() != 17 && p.size() != 18) {
            log.warning("Bad incident row at line " + lineNo
                    + ": expected 17 or 18 columns but found " + p.size());

            throw new InvalidCSVDataException(
                    "Line " + lineNo
                            + ": expected 17 or 18 columns but found " + p.size());
        }

        try {
            Reporter reporter = new Reporter(
                    p.get(1),
                    p.get(2),
                    p.get(3),
                    p.get(4)
            );

            Animal animal = Animal.create(
                    p.get(5),
                    p.get(6),
                    AnimalCondition.valueOf(p.get(7)),
                    p.get(8)
            );

            RescueIncident incident = new RescueIncident(
                    p.get(0),
                    reporter,
                    animal,
                    p.get(9),
                    Integer.parseInt(p.get(10)),
                    Boolean.parseBoolean(p.get(11))
            );

            for (String req : CsvUtil.splitList(p.get(12))) {
                incident.addRequirement(req);
            }

            if (!p.get(14).isBlank()) {
                incident.setPriority(
                        Integer.parseInt(p.get(13)),
                        PriorityLevel.valueOf(p.get(14))
                );
            }

            incident.setStatus(IncidentStatus.valueOf(p.get(15)));

            // Restore the assigned team
            if (!p.get(16).isBlank()) {
                for (RescueTeam team : teams) {
                    if (team.getTeamId().equals(p.get(16))) {

                        // Restore the coordinator ID if this is a new-format record
                        if (p.size() == 18 && !p.get(17).isBlank()) {
                            incident.assignTeam(team, p.get(17));
                        } else {
                            // Support older records without a coordinator ID
                            incident.assignTeam(team);
                        }

                        break;
                    }
                }
            }

            return incident;

        } catch (IllegalArgumentException
                 | InvalidAnimalTypeException
                 | MissingLocationException e) {

            log.warning("Bad incident row at line " + lineNo
                    + ": " + e.getMessage());

            throw new InvalidCSVDataException(
                    "Line " + lineNo + ": " + e.getMessage());
        }
    }

    public void saveIncidents(List<RescueIncident> incidents)
            throws FileOperationException {

        try (BufferedWriter writer =
                     Files.newBufferedWriter(Paths.get(incidentsFile))) {

            writer.write(
                    "incidentId,reporterId,reporterName,reporterContact,reporterType,animalType,"
                            + "species,condition,detail,location,numberOfAnimals,immediateDanger,"
                            + "specialRequirements,priorityScore,priority,status,teamId,assignedBy"
            );

            writer.newLine();

            for (RescueIncident incident : incidents) {
                writer.write(incident.toCSV());
                writer.newLine();
            }

        } catch (IOException e) {
            log.severe("Could not write " + incidentsFile);
            throw new FileOperationException("Could not write " + incidentsFile);
        }
    }

    // Report

    public void writeReport(String text) throws FileOperationException {
        try {
            Path folder = Paths.get("reports");

            Files.createDirectories(folder);

            Files.writeString(folder.resolve("rescue_report.txt"), text);

        } catch (IOException e) {
            log.severe("Could not write the rescue report");
            throw new FileOperationException("Could not write the rescue report");
        }
    }
}
