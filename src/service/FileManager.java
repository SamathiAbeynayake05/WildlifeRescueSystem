package service;

import exception.FileOperationException;
import exception.InvalidCSVDataException;
import model.Equipment;
import model.RescueTeam;
import model.TeamStatus;
import util.CsvUtil;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class FileManager {

    private final String teamsFile;

    public FileManager(String teamsFile) {
        this.teamsFile = teamsFile;
    }

    public List<RescueTeam> loadTeams() throws FileOperationException, InvalidCSVDataException {
        Path path = Paths.get(teamsFile);
        if (!Files.exists(path)) {
            throw new FileOperationException("File not found: " + teamsFile);
        }

        List<RescueTeam> teams = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            reader.readLine();                       // skip the header line
            String line;
            int lineNo = 1;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                teams.add(parseTeam(line, lineNo));
            }
        } catch (IOException e) {
            throw new FileOperationException("Could not read " + teamsFile);
        }
        return teams;
    }

    private RescueTeam parseTeam(String line, int lineNo) throws InvalidCSVDataException {
        List<String> p = CsvUtil.split(line);
        if (p.size() != 8) {
            throw new InvalidCSVDataException("Line " + lineNo + ": expected 8 columns but found " + p.size());
        }
        try {
            List<Equipment> equipment = new ArrayList<>();
            for (String name : CsvUtil.splitList(p.get(4))) {
                equipment.add(new Equipment(name, name));
            }
            RescueTeam team = new RescueTeam(p.get(0),
                    CsvUtil.splitList(p.get(1)),
                    CsvUtil.splitList(p.get(2)),
                    CsvUtil.splitList(p.get(3)),
                    equipment,
                    Integer.parseInt(p.get(6)));
            team.setStatus(TeamStatus.valueOf(p.get(5)));
            int workload = Integer.parseInt(p.get(7));
            for (int i = 0; i < workload; i++) {
                team.incrementWorkload();
            }
            return team;
        } catch (IllegalArgumentException e) {
            throw new InvalidCSVDataException("Line " + lineNo + ": invalid number or status");
        }
    }

    public void saveTeams(List<RescueTeam> teams) throws FileOperationException {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(teamsFile))) {
            writer.write("teamId,members,animalCategories,skills,equipment,status,maxIncidents,currentWorkload");
            writer.newLine();
            for (RescueTeam team : teams) {
                writer.write(team.toCSV());
                writer.newLine();
            }
        } catch (IOException e) {
            throw new FileOperationException("Could not write " + teamsFile);
        }
    }
}