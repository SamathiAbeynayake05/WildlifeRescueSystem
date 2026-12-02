
package app;

import exception.RescueException;
import model.*;
import service.FileManager;
import service.IncidentManager;
import util.AppLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static final String ID_REGEX = "[A-Za-z]{1,3}\\d{1,6}";
    private static final String INCIDENT_ID_REGEX = "(?i)INC\\d{3,6}";
    private static final String NAME_REGEX = "[A-Za-z][A-Za-z .'-]{1,49}";
    private static final String WORD_REGEX = "[A-Za-z][A-Za-z -]{1,29}";
    private static final String LOCATION_REGEX = "(?=.*[A-Za-z])[A-Za-z0-9 ,.'/\\-]{3,80}";
    private static final String CATEGORY_REGEX = "(?i)bird|reptile|mammal";

    private static final Scanner in = new Scanner(System.in);
    private static IncidentManager manager;

    private enum Role {
        REPORTER("Reporter"),
        COORDINATOR("Rescue Coordinator"),
        RESCUE_TEAM("Rescue Team");

        private final String label;

        Role(String label) {
            this.label = label;
        }

        String getLabel() {
            return label;
        }
    }

    private static Role role;
    private static RescueCoordinator currentCoordinator;

    private static final String[] OPTIONS = {
            "",
            "Report incident",
            "Assess incident priority",
            "View incident",
            "Register rescue team",
            "Assign rescue team",
            "Search available teams",
            "Update incident status",
            "Generate rescue report"
    };

    public static void main(String[] args) {

        try {
            manager = new IncidentManager(
                    new FileManager("data/teams.csv", "data/incidents.csv")
            );

        } catch (RescueException e) {
            System.out.println("Could not start the system: " + e.getMessage());
            AppLogger.get().severe("Startup failed: " + e.getMessage());
            return;
        }

        System.out.println("=== Urban Wildlife Rescue Coordination System ===");

        role = chooseRole();

        boolean running = true;

        while (running) {
            printMenu();

            String choice = ask("Choose an option: ");

            if (choice.matches("[1-8]") && !isAllowed(choice)) {
                System.out.println("That option is not available for your role.");
                continue;
            }

            try {
                switch (choice) {
                    case "1":
                        reportIncident();
                        break;

                    case "2":
                        assessPriority();
                        break;

                    case "3":
                        viewIncident();
                        break;

                    case "4":
                        registerTeam();
                        break;

                    case "5":
                        assignTeam();
                        break;

                    case "6":
                        searchTeams();
                        break;

                    case "7":
                        updateStatus();
                        break;

                    case "8":
                        generateReport();
                        break;

                    case "9":
                        role = chooseRole();
                        break;

                    case "0":
                        running = false;
                        break;

                    default:
                        System.out.println("Please choose a number from the menu.");
                }

            } catch (RescueException e) {
                AppLogger.get().warning(
                        "Menu error [" + e.getErrorCode() + "]: " + e.getMessage()
                );

                System.out.println(
                        "Error [" + e.getErrorCode() + "]: " + e.getMessage()
                );
            }
        }

        System.out.println("Goodbye.");
    }

    // Role-based menu

    private static void printMenu() {

        System.out.println();
        System.out.println("--- " + role.getLabel() + " menu ---");

        for (int i = 1; i <= 8; i++) {
            if (isAllowed(String.valueOf(i))) {
                System.out.println(i + ". " + OPTIONS[i]);
            }
        }

        System.out.println("9. Switch user");
        System.out.println("0. Exit");
    }

    private static boolean isAllowed(String choice) {

        switch (role) {
            case REPORTER:
                return choice.equals("1") || choice.equals("3");

            case RESCUE_TEAM:
                return choice.equals("3") || choice.equals("7");

            default:
                return true;
        }
    }

    private static Role chooseRole() {

        System.out.println();
        System.out.println("Who are you?");
        System.out.println("1. Reporter (public or organisation staff)");
        System.out.println("2. Rescue Coordinator");
        System.out.println("3. Rescue Team member");

        while (true) {

            String c = ask("Choose your role: ");

            switch (c) {

                case "1":
                    currentCoordinator = null;
                    return Role.REPORTER;

                case "2":
                    System.out.println("--- Coordinator details ---");

                    String coordinatorId = askPattern(
                            "Coordinator ID (e.g. C001): ",
                            ID_REGEX,
                            "Invalid ID. Use 1-3 letters followed by numbers."
                    );

                    String name = askPattern(
                            "Coordinator name: ",
                            NAME_REGEX,
                            "Invalid name. Use letters, spaces, . ' or - only."
                    );

                    String contact = askPhone("Contact number: ");

                    String department = askPattern(
                            "Department: ",
                            WORD_REGEX,
                            "Invalid department. Use letters only."
                    );

                    currentCoordinator = new RescueCoordinator(
                            coordinatorId.toUpperCase(),
                            name,
                            contact,
                            department
                    );

                    return Role.COORDINATOR;

                case "3":
                    currentCoordinator = null;
                    return Role.RESCUE_TEAM;

                default:
                    System.out.println("Please choose 1, 2 or 3.");
            }
        }
    }

    // Reporter details

    private static Reporter askReporter() {

        String reporterId = askPattern(
                "Reporter ID (e.g. R001): ",
                ID_REGEX,
                "Invalid ID. Use 1-3 letters followed by numbers, e.g. R001."
        );

        String reporterName = askPattern(
                "Reporter name: ",
                NAME_REGEX,
                "Invalid name. Use letters, spaces, . ' or - only (at least 2 characters)."
        );

        String contact = askPhone("Contact number: ");

        String reporterType = askPattern(
                "Reporter type (e.g. Public, Police): ",
                WORD_REGEX,
                "Invalid reporter type. Use letters only."
        );

        return new Reporter(
                reporterId.toUpperCase(),
                reporterName,
                contact,
                reporterType
        );
    }

    // The 8 use cases

    private static void reportIncident() throws RescueException {

        System.out.println("--- Report incident ---");

        Reporter reporter = askReporter();

        String type = askAnimalType();

        String species = askPattern(
                "Species: ",
                WORD_REGEX,
                "Invalid species. Use letters only."
        );

        AnimalCondition condition = askCondition();

        String detail = askNote(
                "Extra notes, e.g. venomous, wingspan (optional): "
        );

        Animal animal = Animal.create(type, species, condition, detail);

        String location = askPattern(
                "Location: ",
                LOCATION_REGEX,
                "Invalid location. Use letters, numbers, spaces and , . ' / - only."
        );

        int count = askInt("Number of animals (1-100): ", 1, 100);

        boolean danger = askYesNo("Immediate danger? (y/n): ");

        List<String> requirements = askList(
                "Special equipment needed (separate with ; or leave blank): ",
                WORD_REGEX,
                "Invalid equipment. Use letters only, separated by ;",
                false
        );

        String id = manager.nextIncidentId();

        RescueIncident incident = new RescueIncident(
                id, reporter, animal, location, count, danger
        );

        for (String req : requirements) {
            incident.addRequirement(req);
        }

        manager.addIncident(incident);

        System.out.println(
                "Incident " + id + " recorded. Priority: "
                        + incident.getPriority()
                        + " (" + incident.getPriorityScore() + ")"
        );

        List<RescueTeam> suitable = manager.findSuitableTeams(incident);

        if (suitable.isEmpty()) {
            System.out.println(
                    "No suitable team is free. Status: " + incident.getStatus()
            );

        } else {
            System.out.println(
                    "Suggested team: " + suitable.get(0).getTeamId()
                            + " (" + suitable.size() + " suitable). Use option 5 to assign."
            );
        }
    }

    private static void assessPriority() throws RescueException {

        RescueIncident incident = manager.getIncident(askIncidentId());

        PriorityLevel level = manager.assessPriority(incident);

        System.out.println(
                incident.getIncidentId() + " -> " + level
                        + " (score " + incident.getPriorityScore() + ")"
        );
    }

    private static void viewIncident() throws RescueException {

        String id = ask(
                "Incident ID" + (role == Role.COORDINATOR
                        ? " (press Enter to list all): " : ": ")
        );

        if (id.isEmpty()) {

            if (role != Role.COORDINATOR) {
                System.out.println("Please enter an incident ID.");
                return;
            }

            List<RescueIncident> all = manager.getIncidents();

            if (all.isEmpty()) {
                System.out.println("No incidents recorded.");
            }

            for (RescueIncident i : all) {

                String team = i.getAssignedTeam() == null
                        ? "none"
                        : i.getAssignedTeam().getTeamId();

                String assignedBy = i.getAssignedBy() == null
                        ? "unknown"
                        : i.getAssignedBy();

                System.out.println(
                        i.getIncidentId() + " | "
                                + i.getAnimal().getSpecies() + " | "
                                + i.getLocation() + " | "
                                + i.getPriority() + " | "
                                + i.getStatus() + " | Team: "
                                + team + " | Assigned by: " + assignedBy
                );
            }

            return;
        }

        if (!id.matches(INCIDENT_ID_REGEX)) {
            System.out.println("Invalid incident ID. Use the format INC001.");
            return;
        }

        RescueIncident i = manager.getIncident(id.toUpperCase());

        System.out.println("Incident:  " + i.getIncidentId());

        System.out.println(
                "Reporter:  " + i.getReporter().getName()
                        + " (" + i.getReporter().getContactNumber() + ")"
        );

        System.out.println(
                "Animal:    " + i.getAnimal().getAnimalType()
                        + " - " + i.getAnimal().getSpecies()
                        + " (" + i.getAnimal().getCondition() + ")"
        );

        System.out.println("Location:  " + i.getLocation());
        System.out.println("Animals:   " + i.getNumberOfAnimals());
        System.out.println("Danger:    " + (i.isImmediateDanger() ? "yes" : "no"));

        System.out.println(
                "Priority:  " + i.getPriority()
                        + " (" + i.getPriorityScore() + ")"
        );

        System.out.println("Status:    " + i.getStatus());

        System.out.println(
                "Team:      " + (i.getAssignedTeam() == null
                        ? "none"
                        : i.getAssignedTeam().getTeamId())
        );

        System.out.println(
                "Assigned by: " + (i.getAssignedBy() == null
                        ? "unknown"
                        : i.getAssignedBy())
        );
    }

    private static void registerTeam() throws RescueException {

        System.out.println("--- Register rescue team ---");

        String id = askTeamId();

        List<String> members = askList(
                "Members (separate with ;): ",
                NAME_REGEX,
                "Invalid member name. Use letters only, separated by ;",
                true
        );

        List<String> rawCategories = askList(
                "Animal categories (Bird;Reptile;Mammal): ",
                CATEGORY_REGEX,
                "Invalid category. Use only Bird, Reptile or Mammal, separated by ;",
                true
        );

        List<String> categories = new ArrayList<>();

        for (String c : rawCategories) {
            categories.add(
                    c.substring(0, 1).toUpperCase()
                            + c.substring(1).toLowerCase()
            );
        }

        List<String> skills = askList(
                "Skills (e.g. bird handling;first aid): ",
                WORD_REGEX,
                "Invalid skill. Use letters only, separated by ;",
                true
        );

        List<Equipment> equipment = new ArrayList<>();

        for (String name : askList(
                "Equipment (separate with ; or leave blank): ",
                WORD_REGEX,
                "Invalid equipment. Use letters only, separated by ;",
                false
        )) {
            equipment.add(new Equipment(name, name));
        }

        int max = askInt(
                "Maximum incidents at one time (1-20): ", 1, 20
        );

        manager.registerTeam(
                new RescueTeam(id, members, categories, skills, equipment, max)
        );

        System.out.println("Team " + id + " registered.");
    }

    private static void assignTeam() throws RescueException {

        if (currentCoordinator == null) {
            System.out.println("Coordinator details are missing. Please switch user and select the coordinator role again.");
            return;
        }

        String incidentId = askIncidentId();

        String teamId = askTeamId();

        String coordinatorId = currentCoordinator.getPersonId();

        manager.assignTeam(incidentId, teamId, coordinatorId);

        System.out.println(
                "Team " + teamId + " assigned to " + incidentId
                        + " by coordinator " + coordinatorId + "."
        );
    }

    private static void searchTeams() throws RescueException {

        RescueIncident incident = manager.getIncident(askIncidentId());

        IncidentStatus s = incident.getStatus();

        if (s != IncidentStatus.REPORTED
                && s != IncidentStatus.PENDING_ASSIGNMENT) {

            System.out.println(
                    "Incident " + incident.getIncidentId()
                            + " is already " + s + ", no search needed."
            );

            return;
        }

        List<RescueTeam> suitable = manager.findSuitableTeams(incident);

        if (suitable.isEmpty()) {
            System.out.println(
                    "No suitable team available. Status: " + incident.getStatus()
            );
            return;
        }

        System.out.println("Suitable teams (least busy first):");

        for (RescueTeam t : suitable) {
            System.out.println(
                    "  " + t.getTeamId()
                            + " - workload " + t.getCurrentWorkload()
            );
        }
    }

    private static void updateStatus() throws RescueException {

        String id = askIncidentId();

        if (role == Role.RESCUE_TEAM) {

            String teamId = askTeamId();

            RescueIncident target = manager.getIncident(id);

            if (target.getAssignedTeam() == null
                    || !target.getAssignedTeam().getTeamId()
                    .equalsIgnoreCase(teamId)) {

                System.out.println(
                        "Incident " + id + " is not assigned to team " + teamId + "."
                );

                return;
            }
        }

        while (true) {

            String text = askRequired(
                    "New status (REPORTED/PENDING_ASSIGNMENT/ASSIGNED/IN_PROGRESS/RESOLVED): "
            );

            try {
                IncidentStatus status = IncidentStatus.valueOf(text.toUpperCase());

                manager.updateStatus(id, status);

                System.out.println(id + " is now " + status + ".");

                return;

            } catch (IllegalArgumentException e) {
                System.out.println("Invalid status. Choose one from the list.");
            }
        }
    }

    private static void generateReport() throws RescueException {

        System.out.println(manager.generateReport());

        System.out.println("(saved to reports/rescue_report.txt)");
    }

    // Input helpers

    private static String ask(String prompt) {

        System.out.print(prompt);

        if (!in.hasNextLine()) {
            System.out.println();
            System.exit(0);
        }

        return in.nextLine().trim();
    }

    private static String askRequired(String prompt) {

        while (true) {

            String value = ask(prompt);

            if (!value.isEmpty()) {
                return value;
            }

            System.out.println("This cannot be empty.");
        }
    }

    private static String askPattern(
            String prompt, String regex, String errorMessage) {

        while (true) {

            String value = askRequired(prompt);

            if (value.matches(regex)) {
                return value;
            }

            System.out.println(errorMessage);
        }
    }

    private static List<String> askList(
            String prompt,
            String itemRegex,
            String errorMessage,
            boolean required) {

        while (true) {

            String line = required ? askRequired(prompt) : ask(prompt);

            List<String> items = new ArrayList<>();

            for (String part : line.split(";")) {
                if (!part.isBlank()) {
                    items.add(part.trim());
                }
            }

            boolean valid = true;

            for (String item : items) {
                if (!item.matches(itemRegex)) {
                    valid = false;
                }
            }

            if (valid && (!required || !items.isEmpty())) {
                return items;
            }

            System.out.println(errorMessage);
        }
    }

    private static String askIncidentId() {

        return askPattern(
                "Incident ID (e.g. INC001): ",
                INCIDENT_ID_REGEX,
                "Invalid incident ID. Use the format INC001."
        ).toUpperCase();
    }

    private static String askTeamId() {

        return askPattern(
                "Team ID (e.g. T1): ",
                ID_REGEX,
                "Invalid team ID. Use 1-3 letters followed by numbers, e.g. T1."
        ).toUpperCase();
    }

    private static String askPhone(String prompt) {

        while (true) {

            String value = askRequired(prompt);

            if (value.matches("0[0-9]{9}")) {
                return value;
            }

            System.out.println(
                    "Invalid phone number. Enter 10 digits starting with 0, e.g. 0771234567."
            );
        }
    }

    private static int askInt(String prompt, int min, int max) {

        while (true) {

            String value = ask(prompt);

            try {
                int number = Integer.parseInt(value);

                if (number >= min && number <= max) {
                    return number;
                }

                System.out.println(
                        "Enter a number between " + min + " and " + max + "."
                );

            } catch (NumberFormatException e) {
                System.out.println("Invalid number. Enter a whole number.");
            }
        }
    }

    private static double askPositiveDouble(String prompt) {

        while (true) {

            String value = ask(prompt);

            try {
                double number = Double.parseDouble(value);

                if (number > 0 && number < 20) {
                    return number;
                }

                System.out.println("Enter a number between 0 and 20.");

            } catch (NumberFormatException e) {
                System.out.println("Invalid number, for example 1.5.");
            }
        }
    }

    private static boolean askYesNo(String prompt) {

        while (true) {

            String value = ask(prompt).toLowerCase();

            if (value.equals("y") || value.equals("yes")) {
                return true;
            }

            if (value.equals("n") || value.equals("no")) {
                return false;
            }

            System.out.println("Please answer yes(y) or no(n).");
        }
    }

    private static String askAnimalType() {

        while (true) {

            String type = askRequired(
                    "Animal type (bird/reptile/mammal): "
            ).toLowerCase();

            if (type.equals("bird")
                    || type.equals("reptile")
                    || type.equals("mammal")) {
                return type;
            }

            System.out.println(
                    "Invalid animal type. Choose bird, reptile or mammal."
            );
        }
    }

    private static String askNote(String prompt) {

        while (true) {

            String value = ask(prompt);

            if (value.matches("[A-Za-z0-9 ,.'-]{0,60}")) {
                return value;
            }

            System.out.println(
                    "Invalid note. Use letters, numbers, spaces and , . ' - only (max 60 characters)."
            );
        }
    }

    private static AnimalCondition askCondition() {

        while (true) {

            String text = askRequired(
                    "Condition (INJURED/TRAPPED/ABANDONED/DISPLACED): "
            ).toUpperCase();

            try {
                return AnimalCondition.valueOf(text);

            } catch (IllegalArgumentException e) {
                System.out.println("Invalid condition, try again.");
            }
        }
    }
}
