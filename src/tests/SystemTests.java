package tests;

import exception.DuplicateIncidentException;
import exception.FileOperationException;
import exception.InvalidAnimalTypeException;
import exception.InvalidCSVDataException;
import exception.InvalidPriorityException;
import exception.InvalidTeamException;
import exception.MissingEquipmentException;
import exception.MissingLocationException;
import exception.RescueException;
import exception.TeamUnavailableException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalType;
import model.Equipment;
import model.IncidentStatus;
import model.Person;
import model.PriorityLevel;
import model.Reporter;
import model.RescueCoordinator;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import service.FileManager;
import service.IncidentManager;
import service.PriorityCalculator;
import service.TeamMatcher;
import tasks.IncidentProcessor;
import tasks.PriorityTask;
import tasks.TeamSearchTask;
import util.CsvUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;


public class SystemTests {

    private static int passed = 0;
    private static int failed = 0;

    // test framework

    private interface Action {
        void run() throws Exception;
    }

    // The real console. Threads and tasks print their own messages to System.out while the tests run,
    // so System.out is silenced during the run (unless -Dverbose=true) and the results use OUT.
    private static final java.io.PrintStream OUT = System.out;

    private static final List<String> groupNames = new ArrayList<>();
    private static final List<String> groupCodes = new ArrayList<>();
    private static final List<int[]> groupCounts = new ArrayList<>();   // {passed, failed}
    private static String currentCode = "GEN";
    private static int currentNumber = 0;

    private static String codeFor(String title) {
        String[][] codes = {
                {"Enums", "ENM"}, {"Animal", "ANM"}, {"Person", "PER"}, {"Equipment", "EQP"},
                {"RescueTeam", "TEM"}, {"RescueIncident", "INC"}, {"PriorityCalculator", "PRI"},
                {"TeamMatcher", "MAT"}, {"CsvUtil", "CSV"}, {"FileManager", "FIL"},
                {"UC1", "UC1"}, {"UC2", "UC2"}, {"UC3", "UC3"}, {"UC4", "UC4"}, {"UC5", "UC5"},
                {"UC6", "UC6"}, {"UC7", "UC7"}, {"UC8", "UC8"}, {"Concurrency", "CON"},
                {"End-to-end", "E2E"}};
        for (String[] c : codes) {
            if (title.startsWith(c[0])) return c[1];
        }
        return "GEN";
    }

    private static void section(String title) {
        currentCode = codeFor(title);
        currentNumber = 0;
        groupNames.add(title);
        groupCodes.add(currentCode);
        groupCounts.add(new int[]{0, 0});
        OUT.println();
        OUT.println("--- " + currentCode + " | " + title + " " + "-".repeat(Math.max(3, 60 - title.length())));
    }

    private static void check(String name, boolean condition) {
        currentNumber++;
        int[] counts = groupCounts.get(groupCounts.size() - 1);
        String id = String.format("%s-%02d", currentCode, currentNumber);
        if (condition) {
            passed++;
            counts[0]++;
            OUT.println("  [PASS] " + id + "  " + name);
        } else {
            failed++;
            counts[1]++;
            OUT.println("  [FAIL] " + id + "  " + name);
        }
    }

    private static void expectError(String name, Class<? extends Exception> type, Action action) {
        try {
            action.run();
            check(name + " (no exception was thrown)", false);
        } catch (Exception e) {
            boolean ok = type.isInstance(e);
            check(name + " -> " + e.getClass().getSimpleName(), ok);
            if (!ok) {
                OUT.println("         expected " + type.getSimpleName() + " but got " + e);
            }
        }
    }

    // helpers that build test data

    private static Animal animal(String type, String species, AnimalCondition c, String detail) {
        try {
            return Animal.create(type, species, c, detail);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Animal mammal(AnimalCondition c) {
        return animal("mammal", "Dog", c, "short fur");
    }

    private static Animal bird(AnimalCondition c) {
        return animal("bird", "Crow", c, "wingspan 0.5");
    }

    private static Animal reptile(AnimalCondition c) {
        return animal("reptile", "Cobra", c, "venomous");
    }

    private static RescueIncident inc(String id, Animal animal, String location, int count, boolean danger)
            throws Exception {
        Reporter reporter = new Reporter("R001", "Sam", "0771234567", "Public");
        return new RescueIncident(id, reporter, animal, location, count, danger);
    }

    private static RescueTeam team(String id, String categories, String skills, String equipment, int max)
            throws Exception {
        List<Equipment> items = new ArrayList<>();
        for (String name : CsvUtil.splitList(equipment)) {
            items.add(new Equipment(name, name));
        }
        return new RescueTeam(id, List.of("Member"), CsvUtil.splitList(categories),
                CsvUtil.splitList(skills), items, max);
    }

    private static final String TEAM_HEADER =
            "teamId,members,animalCategories,skills,equipment,status,maxIncidents,currentWorkload";
    private static final String INCIDENT_HEADER =
            "incidentId,reporterId,reporterName,reporterContact,reporterType,animalType,species,condition,"
                    + "detail,location,numberOfAnimals,immediateDanger,specialRequirements,priorityScore,"
                    + "priority,status,teamId,assignedBy";

    private static Path tempFile(String prefix, String... lines) throws Exception {
        Path path = Files.createTempFile(prefix, ".csv");
        path.toFile().deleteOnExit();
        Files.writeString(path, String.join(System.lineSeparator(), lines) + System.lineSeparator());
        return path;
    }

    /** A manager that runs on its own temporary CSV files, so the real data folder is never touched. */
    private static class Fixture {
        final Path teams;
        final Path incidents;
        final IncidentManager manager;

        Fixture() throws Exception {
            teams = tempFile("teams", TEAM_HEADER,
                    "T1,Sam;Kamal,Mammal;Bird,mammal handling;bird handling,net;crate,AVAILABLE,2,0",
                    "T2,Nimal,Reptile,reptile handling,snake hook,UNAVAILABLE,2,0",
                    "T3,Isuri,Mammal,mammal handling,,AVAILABLE,1,0");
            incidents = tempFile("incidents", INCIDENT_HEADER);
            manager = new IncidentManager(new FileManager(teams.toString(), incidents.toString()));
        }

        IncidentManager reload() throws Exception {
            return new IncidentManager(new FileManager(teams.toString(), incidents.toString()));
        }
    }

    private static RescueTeam teamById(IncidentManager m, String id) {
        for (RescueTeam t : m.getTeams()) {
            if (t.getTeamId().equals(id)) return t;
        }
        return null;
    }

    private static RescueIncident incidentById(IncidentManager m, String id) {
        for (RescueIncident i : m.getIncidents()) {
            if (i.getIncidentId().equals(id)) return i;
        }
        return null;
    }

    private static int score(PriorityCalculator calc, AnimalCondition c, String location, int count,
                             boolean danger) throws Exception {
        return calc.calculateScore(inc("INC000", mammal(c), location, count, danger));
    }


    // main

    public static void main(String[] args) throws Exception {
        if (!Boolean.getBoolean("verbose")) {
            System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        }
        OUT.println("URBAN WILDLIFE RESCUE SYSTEM - AUTOMATED TEST SUITE");
        OUT.println("Each line: [result] test-id  what is being checked");
        enumTests();
        animalTests();
        personTests();
        equipmentTests();
        teamTests();
        incidentModelTests();
        priorityTests();
        matcherTests();
        csvUtilTests();
        fileManagerTests();
        uc1ReportIncident();
        uc2AssessPriority();
        uc3ViewIncident();
        uc4RegisterTeam();
        uc5AssignTeam();
        uc6SearchTeams();
        uc7UpdateStatus();
        uc8GenerateReport();
        concurrencyTests();
        endToEndScenarios();

        OUT.println();
        OUT.println("================ SUMMARY ================");
        OUT.println(String.format("%-5s %-45s %6s %6s %6s", "ID", "Test group", "Checks", "Pass", "Fail"));
        for (int i = 0; i < groupNames.size(); i++) {
            int[] c = groupCounts.get(i);
            OUT.println(String.format("%-5s %-45s %6d %6d %6d", groupCodes.get(i), groupNames.get(i),
                    c[0] + c[1], c[0], c[1]));
        }
        OUT.println("-".repeat(72));
        OUT.println(String.format("%-51s %6d %6d %6d", "TOTAL", passed + failed, passed, failed));
        OUT.println("RESULT: " + (failed == 0 ? "ALL TESTS PASSED" : failed + " TEST(S) FAILED"));
        if (failed > 0) {
            System.exit(1);
        }
    }

    // 1. enums


    private static void enumTests() {
        section("Enums");

        boolean[][] expected = {
                // REPORTED, PENDING_ASSIGNMENT, ASSIGNED, IN_PROGRESS, RESOLVED
                {false, true, true, false, false},      // from REPORTED
                {false, false, true, false, false},     // from PENDING_ASSIGNMENT
                {false, false, false, true, false},     // from ASSIGNED
                {false, false, false, false, true},     // from IN_PROGRESS
                {false, false, false, false, false}     // from RESOLVED
        };
        IncidentStatus[] all = IncidentStatus.values();
        for (int from = 0; from < all.length; from++) {
            StringBuilder wrong = new StringBuilder();
            for (int to = 0; to < all.length; to++) {
                if (all[from].canMoveTo(all[to]) != expected[from][to]) {
                    wrong.append(" ").append(all[to]);
                }
            }
            check("status transitions from " + all[from] + (wrong.length() == 0 ? "" : " (wrong:" + wrong + ")"),
                    wrong.length() == 0);
        }

        check("INJURED weight is 30", AnimalCondition.INJURED.getWeight() == 30);
        check("TRAPPED weight is 25", AnimalCondition.TRAPPED.getWeight() == 25);
        check("ABANDONED weight is 15", AnimalCondition.ABANDONED.getWeight() == 15);
        check("DISPLACED weight is 10", AnimalCondition.DISPLACED.getWeight() == 10);
        check("four priority levels exist", PriorityLevel.values().length == 4);
        check("three team statuses exist", TeamStatus.values().length == 3);
    }

    // 2. animals (inheritance + polymorphism + factory)


    private static void animalTests() {
        section("Animal and AnimalType (enum)");

        Animal b = bird(AnimalCondition.INJURED);
        Animal r = reptile(AnimalCondition.TRAPPED);
        Animal m = mammal(AnimalCondition.ABANDONED);

        check("three animal types exist", AnimalType.values().length == 3);
        check("BIRD label", AnimalType.BIRD.getLabel().equals("Bird"));
        check("REPTILE label", AnimalType.REPTILE.getLabel().equals("Reptile"));
        check("MAMMAL label", AnimalType.MAMMAL.getLabel().equals("Mammal"));
        check("BIRD skill", AnimalType.BIRD.getRequiredSkill().equals("bird handling"));
        check("REPTILE skill", AnimalType.REPTILE.getRequiredSkill().equals("reptile handling"));
        check("MAMMAL skill", AnimalType.MAMMAL.getRequiredSkill().equals("mammal handling"));

        check("bird type", b.getType() == AnimalType.BIRD && b.getAnimalType().equals("Bird"));
        check("reptile type", r.getType() == AnimalType.REPTILE && r.getAnimalType().equals("Reptile"));
        check("mammal type", m.getType() == AnimalType.MAMMAL && m.getAnimalType().equals("Mammal"));
        check("bird needs bird handling", b.getRequiredSkills().equals(List.of("bird handling")));
        check("reptile needs reptile handling", r.getRequiredSkills().equals(List.of("reptile handling")));
        check("mammal needs mammal handling", m.getRequiredSkills().equals(List.of("mammal handling")));
        check("species and condition are stored", b.getSpecies().equals("Crow")
                && b.getCondition() == AnimalCondition.INJURED);
        check("detail is stored", m.getDetail().equals("short fur"));
        check("null detail becomes empty text", animal("bird", "Crow", AnimalCondition.INJURED, null).getDetail().isEmpty());
        check("detail is trimmed", animal("bird", "Crow", AnimalCondition.INJURED, "  big  ").getDetail().equals("big"));

        check("factory ignores upper case", animal("BIRD", "Crow", AnimalCondition.INJURED, "").getType() == AnimalType.BIRD);
        check("factory ignores spaces", animal("  mammal ", "Cat", AnimalCondition.TRAPPED, "").getType() == AnimalType.MAMMAL);
        check("factory accepts mixed case", animal("ReptiLE", "Gecko", AnimalCondition.TRAPPED, "").getType() == AnimalType.REPTILE);

        try {
            check("fromText finds the enum", AnimalType.fromText("bird") == AnimalType.BIRD);
        } catch (Exception e) {
            check("fromText threw unexpectedly: " + e, false);
        }
        expectError("fromText with unknown text", InvalidAnimalTypeException.class, () -> AnimalType.fromText("dragon"));
        expectError("factory with null type", InvalidAnimalTypeException.class,
                () -> Animal.create(null, "x", AnimalCondition.INJURED, ""));
        expectError("factory with unknown type 'fish'", InvalidAnimalTypeException.class,
                () -> Animal.create("fish", "Carp", AnimalCondition.INJURED, ""));
        expectError("factory with empty type", InvalidAnimalTypeException.class,
                () -> Animal.create("", "x", AnimalCondition.INJURED, ""));
        try {
            Animal.create("fish", "Carp", AnimalCondition.INJURED, "");
        } catch (RescueException e) {
            check("unknown animal type has error code E01", e.getErrorCode().equals("E01"));
        }
    }


    // 2b. inheritance, abstraction and polymorphism (Person)


    private static void personTests() {
        section("Person: inheritance, abstraction, polymorphism");

        Reporter reporter = new Reporter("R001", "Sam", "0771234567", "Public");
        RescueCoordinator coordinator = new RescueCoordinator("C001", "Nimal", "0712345678", "Wildlife Dept");
        List<Person> people = List.of(reporter, coordinator);

        check("Reporter is a Person", ((Object) reporter) instanceof Person);
        check("RescueCoordinator is a Person", ((Object) coordinator) instanceof Person);
        check("Person is abstract", java.lang.reflect.Modifier.isAbstract(Person.class.getModifiers()));
        check("inherited getters work on Reporter", reporter.getPersonId().equals("R001")
                && reporter.getName().equals("Sam") && reporter.getContactNumber().equals("0771234567"));
        check("inherited getters work on RescueCoordinator", coordinator.getName().equals("Nimal"));
        check("Reporter keeps its own field", reporter.getReporterType().equals("Public"));
        check("Coordinator keeps its own field", coordinator.getDepartment().equals("Wildlife Dept"));
        check("Reporter overrides getRole", reporter.getRole().equals("Reporter - Public"));
        check("Coordinator overrides getRole", coordinator.getRole().equals("Coordinator - Wildlife Dept"));

        StringBuilder out = new StringBuilder();
        for (Person p : people) {
            out.append(p.getRole()).append(";");
        }
        check("one call through a Person reference runs the right override (polymorphism)",
                out.toString().equals("Reporter - Public;Coordinator - Wildlife Dept;"));
        check("toString uses the overridden role", reporter.toString().equals("Sam (Reporter - Public)")
                && coordinator.toString().equals("Nimal (Coordinator - Wildlife Dept)"));
    }

    // ======================================================================
    // 3. equipment
    // ======================================================================

    private static void equipmentTests() {
        section("Equipment");
        Equipment net = new Equipment("E1", "Net");
        check("matches ignoring case", net.matches("net"));
        check("matches ignoring spaces", net.matches("  NET "));
        check("does not match another item", !net.matches("crate"));
        check("getters work", net.getEquipmentId().equals("E1") && net.getName().equals("Net"));
    }

    // ======================================================================
    // 4. rescue team
    // ======================================================================

    private static void teamTests() throws Exception {
        section("RescueTeam");

        List<String> one = List.of("x");
        expectError("null team id", InvalidTeamException.class,
                () -> new RescueTeam(null, one, one, one, List.of(), 1));
        expectError("blank team id", InvalidTeamException.class,
                () -> new RescueTeam("  ", one, one, one, List.of(), 1));
        expectError("null members", InvalidTeamException.class,
                () -> new RescueTeam("T9", null, one, one, List.of(), 1));
        expectError("no members", InvalidTeamException.class,
                () -> new RescueTeam("T9", List.of(), one, one, List.of(), 1));
        expectError("no categories", InvalidTeamException.class,
                () -> new RescueTeam("T9", one, List.of(), one, List.of(), 1));
        expectError("no skills", InvalidTeamException.class,
                () -> new RescueTeam("T9", one, one, List.of(), List.of(), 1));
        expectError("max incidents is 0", InvalidTeamException.class,
                () -> new RescueTeam("T9", one, one, one, List.of(), 0));
        expectError("max incidents is negative", InvalidTeamException.class,
                () -> new RescueTeam("T9", one, one, one, List.of(), -3));

        RescueTeam t = team("T1", "Mammal;Bird", "mammal handling;bird handling", "net;crate", 2);
        check("new team is AVAILABLE", t.getStatus() == TeamStatus.AVAILABLE);
        check("new team has workload 0", t.getCurrentWorkload() == 0);
        check("null equipment list is allowed",
                new RescueTeam("T8", one, one, one, null, 1).getEquipment().isEmpty());

        List<String> original = new ArrayList<>(List.of("Sam"));
        RescueTeam copy = new RescueTeam("T7", original, one, one, List.of(), 1);
        original.add("Hacker");
        check("team keeps its own copy of the member list", copy.getMembers().size() == 1);

        check("available team is available", t.isAvailable());
        t.setStatus(TeamStatus.UNAVAILABLE);
        check("UNAVAILABLE team is not available", !t.isAvailable());
        t.setStatus(TeamStatus.ASSIGNED);
        check("ASSIGNED status team is not available", !t.isAvailable());
        t.setStatus(TeamStatus.AVAILABLE);
        t.incrementWorkload();
        check("team below its limit is available", t.isAvailable());
        t.incrementWorkload();
        check("team at its limit is not available", !t.isAvailable());
        t.decrementWorkload();
        t.decrementWorkload();
        t.decrementWorkload();
        check("workload never goes below 0", t.getCurrentWorkload() == 0);

        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Garden", 1, false);
        check("canHandle: right category and skill", t.canHandle(dog));
        check("canHandle: wrong category",
                !team("TX", "Reptile", "mammal handling", "", 1).canHandle(dog));
        check("canHandle: right category, wrong skill",
                !team("TX", "Mammal", "bird handling", "", 1).canHandle(dog));
        check("canHandle ignores upper and lower case",
                team("TX", "MAMMAL", "MAMMAL HANDLING", "", 1).canHandle(dog));
        dog.addRequirement("net");
        check("canHandle: team has the equipment", t.canHandle(dog));
        dog.addRequirement("oxygen tank");
        check("canHandle: team lacks one required item", !t.canHandle(dog));
        check("missingEquipment lists only what is missing",
                t.missingEquipment(dog.getSpecialRequirements()).equals(List.of("oxygen tank")));
        check("missingEquipment is empty when nothing is required", t.missingEquipment(List.of()).isEmpty());

        RescueTeam csv = team("T1", "Mammal;Bird", "mammal handling;bird handling", "net;crate", 2);
        check("toCSV format",
                csv.toCSV().equals("T1,Member,Mammal;Bird,mammal handling;bird handling,net;crate,AVAILABLE,2,0"));
    }


    // 5. incident model

    private static void incidentModelTests() throws Exception {
        section("RescueIncident");

        expectError("null location", MissingLocationException.class,
                () -> inc("INC001", mammal(AnimalCondition.INJURED), null, 1, false));
        expectError("empty location", MissingLocationException.class,
                () -> inc("INC001", mammal(AnimalCondition.INJURED), "", 1, false));
        expectError("whitespace-only location", MissingLocationException.class,
                () -> inc("INC001", mammal(AnimalCondition.INJURED), "   ", 1, false));

        RescueIncident i = inc("INC001", mammal(AnimalCondition.INJURED), "  Galle Road  ", 2, true);
        check("location is trimmed", i.getLocation().equals("Galle Road"));
        check("new incident is REPORTED", i.getStatus() == IncidentStatus.REPORTED);
        check("new incident has no priority yet", i.getPriority() == null && i.getPriorityScore() == 0);
        check("new incident has no team", i.getAssignedTeam() == null);
        check("getters return the constructor values",
                i.getIncidentId().equals("INC001") && i.getNumberOfAnimals() == 2 && i.isImmediateDanger());

        i.setPriority(80, PriorityLevel.CRITICAL);
        check("setPriority stores score and level",
                i.getPriorityScore() == 80 && i.getPriority() == PriorityLevel.CRITICAL);
        i.setStatus(IncidentStatus.IN_PROGRESS);
        check("setStatus stores the status", i.getStatus() == IncidentStatus.IN_PROGRESS);
        i.addRequirement("net");
        check("requirements can be added", i.getSpecialRequirements().equals(List.of("net")));

        RescueTeam t = team("T1", "Mammal", "mammal handling", "", 1);
        i.assignTeam(t);
        check("assigned team is stored", i.getAssignedTeam() == t);

        check("new incident has no assignedBy", inc("INC009", mammal(AnimalCondition.INJURED), "Park", 1, false).getAssignedBy() == null);

        check("toCSV has 18 columns", CsvUtil.split(i.toCSV()).size() == 18);
        check("toCSV contains team id", CsvUtil.split(i.toCSV()).get(16).equals("T1"));

        RescueIncident comma = inc("INC002", mammal(AnimalCondition.TRAPPED), "Galle Road, Colombo", 1, false);
        List<String> parts = CsvUtil.split(comma.toCSV());
        check("a comma inside the location does not break the columns",
                parts.size() == 18 && parts.get(9).equals("Galle Road, Colombo"));
    }

    // ======================================================================
    // 6. priority calculator
    // ======================================================================

    private static void priorityTests() throws Exception {
        section("PriorityCalculator");
        PriorityCalculator calc = new PriorityCalculator();

        check("INJURED, 1 animal, no danger = 35", score(calc, AnimalCondition.INJURED, "Garden", 1, false) == 35);
        check("TRAPPED, 1 animal, no danger = 30", score(calc, AnimalCondition.TRAPPED, "Garden", 1, false) == 30);
        check("ABANDONED, 1 animal, no danger = 20", score(calc, AnimalCondition.ABANDONED, "Garden", 1, false) == 20);
        check("DISPLACED, 1 animal, no danger = 15", score(calc, AnimalCondition.DISPLACED, "Garden", 1, false) == 15);
        check("immediate danger adds 30", score(calc, AnimalCondition.DISPLACED, "Garden", 1, true) == 45);

        check("2 animals add 10", score(calc, AnimalCondition.DISPLACED, "Garden", 2, false) == 20);
        check("5 animals add 25", score(calc, AnimalCondition.DISPLACED, "Garden", 5, false) == 35);
        check("6 animals are capped at 25", score(calc, AnimalCondition.DISPLACED, "Garden", 6, false) == 35);
        check("100 animals are capped at 25", score(calc, AnimalCondition.DISPLACED, "Garden", 100, false) == 35);

        String[] risky = {"highway", "road", "railway", "river", "canal", "lake", "flood", "fire", "cliff", "industrial"};
        for (String place : risky) {
            check("risky place '" + place + "' adds 15",
                    score(calc, AnimalCondition.DISPLACED, "Near the " + place, 1, false) == 30);
        }
        check("risky place is matched in upper case", score(calc, AnimalCondition.DISPLACED, "MAIN ROAD", 1, false) == 30);
        check("two risky words still add only 15", score(calc, AnimalCondition.DISPLACED, "River road", 1, false) == 30);
        check("a safe location adds nothing", score(calc, AnimalCondition.DISPLACED, "Park", 1, false) == 15);

        check("maximum possible score is 100", score(calc, AnimalCondition.INJURED, "Highway", 9, true) == 100);

        check("0 is LOW", calc.classify(0) == PriorityLevel.LOW);
        check("29 is LOW", calc.classify(29) == PriorityLevel.LOW);
        check("30 is MEDIUM", calc.classify(30) == PriorityLevel.MEDIUM);
        check("49 is MEDIUM", calc.classify(49) == PriorityLevel.MEDIUM);
        check("50 is HIGH", calc.classify(50) == PriorityLevel.HIGH);
        check("69 is HIGH", calc.classify(69) == PriorityLevel.HIGH);
        check("70 is CRITICAL", calc.classify(70) == PriorityLevel.CRITICAL);
        check("100 is CRITICAL", calc.classify(100) == PriorityLevel.CRITICAL);

        PriorityCalculator strict = new PriorityCalculator(80);
        check("custom threshold: 79 is HIGH", strict.classify(79) == PriorityLevel.HIGH);
        check("custom threshold: 80 is CRITICAL", strict.classify(80) == PriorityLevel.CRITICAL);

        check("injured + danger + highway is CRITICAL",
                calc.classify(score(calc, AnimalCondition.INJURED, "Galle Road highway", 1, true)) == PriorityLevel.CRITICAL);
        check("trapped + danger is HIGH",
                calc.classify(score(calc, AnimalCondition.TRAPPED, "Garden", 1, true)) == PriorityLevel.HIGH);

        expectError("null incident", InvalidPriorityException.class, () -> calc.calculateScore(null));
        expectError("incident without an animal", InvalidPriorityException.class,
                () -> calc.calculateScore(inc("INC001", null, "Garden", 1, false)));
        expectError("animal without a condition", InvalidPriorityException.class,
                () -> calc.calculateScore(inc("INC001", mammal(null), "Garden", 1, false)));
        expectError("0 animals", InvalidPriorityException.class,
                () -> calc.calculateScore(inc("INC001", mammal(AnimalCondition.INJURED), "Garden", 0, false)));
        expectError("negative number of animals", InvalidPriorityException.class,
                () -> calc.calculateScore(inc("INC001", mammal(AnimalCondition.INJURED), "Garden", -2, false)));
        expectError("negative score", InvalidPriorityException.class, () -> calc.classify(-1));
    }


    // 7. team matcher


    private static void matcherTests() throws Exception {
        section("TeamMatcher");
        TeamMatcher matcher = new TeamMatcher();
        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Garden", 1, false);

        RescueTeam a = team("A", "Mammal;Bird", "mammal handling;bird handling", "net;crate", 3);
        RescueTeam b = team("B", "Mammal", "mammal handling", "net", 3);
        RescueTeam unavailable = team("C", "Mammal", "mammal handling", "net", 3);
        unavailable.setStatus(TeamStatus.UNAVAILABLE);
        RescueTeam birdsOnly = team("D", "Bird", "bird handling", "net", 3);
        RescueTeam wrongSkill = team("E", "Mammal", "bird handling", "net", 3);
        RescueTeam full = team("F", "Mammal", "mammal handling", "net", 1);
        full.incrementWorkload();

        List<RescueTeam> all = new ArrayList<>(List.of(a, b, unavailable, birdsOnly, wrongSkill, full));
        List<RescueTeam> found = matcher.findSuitableTeams(dog, all);
        check("only A and B are suitable", found.size() == 2 && found.contains(a) && found.contains(b));
        check("unavailable team is excluded", !found.contains(unavailable));
        check("team for another animal category is excluded", !found.contains(birdsOnly));
        check("team without the skill is excluded", !found.contains(wrongSkill));
        check("team at its workload limit is excluded", !found.contains(full));

        a.incrementWorkload();
        found = matcher.findSuitableTeams(dog, all);
        check("least busy team comes first", found.get(0) == b && found.get(1) == a);

        dog.addRequirement("crate");
        found = matcher.findSuitableTeams(dog, all);
        check("team without the required equipment is excluded", found.size() == 1 && found.get(0) == a);

        dog.addRequirement("oxygen tank");
        check("no team has all the equipment -> empty list", matcher.findSuitableTeams(dog, all).isEmpty());
        check("empty team list -> empty result", matcher.findSuitableTeams(dog, new ArrayList<>()).isEmpty());

        List<RescueTeam> sorted = new ArrayList<>(List.of(a, b));
        a.incrementWorkload();
        matcher.rank(sorted);
        check("rank sorts by workload", sorted.get(0) == b);
    }


    // 8. csv helper


    private static void csvUtilTests() {
        section("CsvUtil");
        check("quote leaves plain text alone", CsvUtil.quote("hello").equals("hello"));
        check("quote null gives empty text", CsvUtil.quote(null).isEmpty());
        check("quote wraps text containing a comma", CsvUtil.quote("a,b").equals("\"a,b\""));
        check("quote doubles inner quotes", CsvUtil.quote("say \"hi\"").equals("\"say \"\"hi\"\"\""));
        check("join mixes types", CsvUtil.join("a", 5, true).equals("a,5,true"));
        check("join quotes values with commas", CsvUtil.join("a,b", "c").equals("\"a,b\",c"));

        check("split simple line", CsvUtil.split("a,b,c").equals(List.of("a", "b", "c")));
        check("split keeps a quoted comma", CsvUtil.split("a,\"b,c\",d").equals(List.of("a", "b,c", "d")));
        check("split reads escaped quotes", CsvUtil.split("\"say \"\"hi\"\"\",x").equals(List.of("say \"hi\"", "x")));
        check("split keeps a trailing empty column", CsvUtil.split("a,b,").equals(List.of("a", "b", "")));
        check("split keeps empty middle columns", CsvUtil.split("a,,c").equals(List.of("a", "", "c")));
        check("split trims spaces", CsvUtil.split(" a , b ").equals(List.of("a", "b")));

        String tricky = "Galle Road, \"Colombo\"";
        check("join then split gives the original value", CsvUtil.split(CsvUtil.join("x", tricky, "y")).get(1).equals(tricky));

        check("splitList of null is empty", CsvUtil.splitList(null).isEmpty());
        check("splitList of blank is empty", CsvUtil.splitList("   ").isEmpty());
        check("splitList ignores empty items", CsvUtil.splitList("a;b; ;c").equals(List.of("a", "b", "c")));
        check("joinList uses semicolons", CsvUtil.joinList(List.of("a", "b")).equals("a;b"));
        check("joinList of nothing is empty", CsvUtil.joinList(List.of()).isEmpty());
    }


    // 9. file handling and file integrity


    private static void fileManagerTests() throws Exception {
        section("FileManager and file integrity");

        Path teamFile = tempFile("teams", TEAM_HEADER,
                "T1,Sam;Kamal,Mammal;Bird,mammal handling;bird handling,net;crate,AVAILABLE,3,1",
                "",
                "T2,Nimal,Reptile,reptile handling,snake hook,UNAVAILABLE,2,0");
        Path incidentFile = tempFile("incidents", INCIDENT_HEADER,
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,\"Galle Road, Colombo\",2,true,net;crate,85,CRITICAL,ASSIGNED,T1,C001",
                "INC002,R002,Nimali,0712345678,Police,Bird,Crow,TRAPPED,0.5,Kandy lake,1,false,,40,MEDIUM,REPORTED,,");
        FileManager fm = new FileManager(teamFile.toString(), incidentFile.toString());

        List<RescueTeam> teams = fm.loadTeams();
        check("loads 2 teams and skips the blank line", teams.size() == 2);
        check("team fields are read", teams.get(0).getTeamId().equals("T1")
                && teams.get(0).getMembers().equals(List.of("Sam", "Kamal"))
                && teams.get(0).getAnimalCategories().equals(List.of("Mammal", "Bird"))
                && teams.get(0).getEquipment().size() == 2 && teams.get(0).getMaxIncidents() == 3);
        check("team workload is restored", teams.get(0).getCurrentWorkload() == 1);
        check("team status is restored", teams.get(1).getStatus() == TeamStatus.UNAVAILABLE);

        List<RescueIncident> incidents = fm.loadIncidents(teams);
        check("loads 2 incidents", incidents.size() == 2);
        check("quoted comma in the location survives", incidents.get(0).getLocation().equals("Galle Road, Colombo"));
        check("incident priority and status are restored", incidents.get(0).getPriorityScore() == 85
                && incidents.get(0).getPriority() == PriorityLevel.CRITICAL
                && incidents.get(0).getStatus() == IncidentStatus.ASSIGNED);
        check("incident is linked to the same team object", incidents.get(0).getAssignedTeam() == teams.get(0));
        check("requirements are restored", incidents.get(0).getSpecialRequirements().equals(List.of("net", "crate")));
        check("incident without a team has none", incidents.get(1).getAssignedTeam() == null);
        check("assignedBy is restored from the file", "C001".equals(incidents.get(0).getAssignedBy()));
        check("incident without a coordinator has none", incidents.get(1).getAssignedBy() == null);
        check("animal detail is restored", incidents.get(1).getAnimal().getDetail().equals("0.5")
                && incidents.get(1).getAnimal().getType() == AnimalType.BIRD);

        Path teamOut = Files.createTempFile("teamsOut", ".csv");
        Path incidentOut = Files.createTempFile("incidentsOut", ".csv");
        teamOut.toFile().deleteOnExit();
        incidentOut.toFile().deleteOnExit();
        FileManager out = new FileManager(teamOut.toString(), incidentOut.toString());
        out.saveTeams(teams);
        out.saveIncidents(incidents);
        List<String> savedLines = Files.readAllLines(teamOut);
        check("saved team file starts with the header", savedLines.get(0).equals(TEAM_HEADER));
        check("saved team file has header + 2 rows", savedLines.size() == 3);
        List<RescueTeam> teams2 = out.loadTeams();
        List<RescueIncident> incidents2 = out.loadIncidents(teams2);
        check("save then load keeps every team", teams2.size() == 2 && teams2.get(1).getTeamId().equals("T2"));
        check("save then load keeps every incident",
                incidents2.size() == 2 && incidents2.get(0).toCSV().equals(incidents.get(0).toCSV())
                        && incidents2.get(1).toCSV().equals(incidents.get(1).toCSV()));

        FileManager missing = new FileManager("no_such_teams.csv", "no_such_incidents.csv");
        expectError("loading a missing teams file", FileOperationException.class, missing::loadTeams);
        expectError("loading a missing incidents file", FileOperationException.class, () -> missing.loadIncidents(List.of()));
        Path folder = Files.createTempDirectory("notAFile");
        folder.toFile().deleteOnExit();
        FileManager broken = new FileManager(folder.toString(), folder.toString());
        expectError("saving teams to a path that is a folder", FileOperationException.class,
                () -> broken.saveTeams(teams));
        expectError("saving incidents to a path that is a folder", FileOperationException.class,
                () -> broken.saveIncidents(incidents));

        String[] badTeams = {
                "T1,Sam,Mammal,mammal handling,net,AVAILABLE,3",
                "T1,Sam,Mammal,mammal handling,net,AVAILABLE,abc,0",
                "T1,Sam,Mammal,mammal handling,net,BROKEN,3,0",
                "T1,Sam,Mammal,mammal handling,net,AVAILABLE,3,xyz",
                "T1,,Mammal,mammal handling,net,AVAILABLE,3,0",
                "T1,Sam,Mammal,mammal handling,net,AVAILABLE,0,0"
        };
        String[] badTeamNames = {"missing column", "non-numeric max incidents", "unknown status",
                "non-numeric workload", "no members", "max incidents is 0"};
        for (int i = 0; i < badTeams.length; i++) {
            Path file = tempFile("badTeams", TEAM_HEADER, badTeams[i]);
            FileManager bad = new FileManager(file.toString(), incidentFile.toString());
            expectError("team row with " + badTeamNames[i], InvalidCSVDataException.class, bad::loadTeams);
        }

        String good = "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,Garden,2,true,,0,,REPORTED,";
        String[] badIncidents = {
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,Garden,2,true,,0,,REPORTED",
                "INC001,R001,Sam,0771234567,Public,Fish,Dog,INJURED,short,Garden,2,true,,0,,REPORTED,",
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,SLEEPY,short,Garden,2,true,,0,,REPORTED,",
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,Garden,two,true,,0,,REPORTED,",
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,,2,true,,0,,REPORTED,",
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,Garden,2,true,,0,,FINISHED,",
                "INC001,R001,Sam,0771234567,Public,Mammal,Dog,INJURED,short,Garden,2,true,,50,URGENT,REPORTED,"
        };
        String[] badIncidentNames = {"missing column", "unknown animal type", "unknown condition",
                "non-numeric animal count", "blank location", "unknown status", "unknown priority"};
        for (int i = 0; i < badIncidents.length; i++) {
            Path file = tempFile("badIncidents", INCIDENT_HEADER, badIncidents[i]);
            FileManager bad = new FileManager(teamFile.toString(), file.toString());
            expectError("incident row with " + badIncidentNames[i], InvalidCSVDataException.class,
                    () -> bad.loadIncidents(bad.loadTeams()));
        }
        Path goodFile = tempFile("goodIncident", INCIDENT_HEADER, good);
        check("an older 17-column row still loads", new FileManager(teamFile.toString(), goodFile.toString())
                .loadIncidents(new ArrayList<>()).size() == 1);
        Path tooMany = tempFile("tooMany", INCIDENT_HEADER, good + ",C001,extra");
        expectError("incident row with too many columns", InvalidCSVDataException.class,
                () -> new FileManager(teamFile.toString(), tooMany.toString()).loadIncidents(new ArrayList<>()));

        Path headerOnly = tempFile("headerOnly", INCIDENT_HEADER);
        check("a file with only a header loads as empty",
                new FileManager(teamFile.toString(), headerOnly.toString()).loadIncidents(new ArrayList<>()).isEmpty());
    }

    // 10. use cases

    private static void uc1ReportIncident() throws Exception {
        section("UC1 Report incident");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;

        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Galle Road highway", 2, true);
        m.addIncident(dog);
        check("incident is stored", m.getIncidents().size() == 1);
        check("priority is calculated on report", dog.getPriority() == PriorityLevel.CRITICAL && dog.getPriorityScore() == 85);
        check("new incident is REPORTED", dog.getStatus() == IncidentStatus.REPORTED);

        IncidentManager again = f.reload();
        RescueIncident saved = incidentById(again, "INC001");
        check("incident is saved to the file", saved != null && saved.getPriorityScore() == 85
                && saved.getLocation().equals("Galle Road highway"));

        expectError("same incident ID again", DuplicateIncidentException.class,
                () -> m.addIncident(inc("INC001", bird(AnimalCondition.TRAPPED), "Park", 1, false)));
        expectError("same ID in lower case", DuplicateIncidentException.class,
                () -> m.addIncident(inc("inc001", bird(AnimalCondition.TRAPPED), "Park", 1, false)));
        check("a rejected duplicate is not stored", m.getIncidents().size() == 1);

        expectError("incident with 0 animals", InvalidPriorityException.class,
                () -> m.addIncident(inc("INC002", mammal(AnimalCondition.INJURED), "Park", 0, false)));
        check("an invalid incident is not stored", m.getIncidents().size() == 1);

        Fixture empty = new Fixture();
        check("first generated ID is INC001", empty.manager.nextIncidentId().equals("INC001"));
        empty.manager.addIncident(inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false));
        check("next ID follows the last one", empty.manager.nextIncidentId().equals("INC002"));
        empty.manager.addIncident(inc("INC007", mammal(AnimalCondition.INJURED), "Park", 1, false));
        check("next ID follows the highest number", empty.manager.nextIncidentId().equals("INC008"));
    }

    private static void uc2AssessPriority() throws Exception {
        section("UC2 Assess incident priority");
        Fixture f = new Fixture();
        RescueIncident i = inc("INC001", mammal(AnimalCondition.DISPLACED), "Park", 1, false);
        f.manager.addIncident(i);
        check("low incident is LOW", i.getPriority() == PriorityLevel.LOW);
        check("assessPriority returns the level", f.manager.assessPriority(i) == PriorityLevel.LOW);

        RescueIncident other = inc("INC002", mammal(AnimalCondition.INJURED), "River road", 3, true);
        check("assessPriority works before the incident is added", f.manager.assessPriority(other) == PriorityLevel.CRITICAL);
        check("assessPriority stores the score on the incident", other.getPriorityScore() == 90);
        expectError("assessPriority for an invalid incident", InvalidPriorityException.class,
                () -> f.manager.assessPriority(inc("INC003", mammal(AnimalCondition.INJURED), "Park", 0, false)));
    }

    private static void uc3ViewIncident() throws Exception {
        section("UC3 View incident");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;
        check("no incidents at the start", m.getIncidents().isEmpty());

        m.addIncident(inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false));
        check("incident can be found by ID", m.getIncident("INC001").getIncidentId().equals("INC001"));
        check("search ignores case", m.getIncident("inc001").getIncidentId().equals("INC001"));
        expectError("unknown incident ID", RescueException.class, () -> m.getIncident("INC999"));
        try {
            m.getIncident("INC999");
        } catch (RescueException e) {
            check("unknown incident has error code E10", e.getErrorCode().equals("E10"));
        }

        List<RescueIncident> copy = m.getIncidents();
        copy.clear();
        check("getIncidents returns a copy", m.getIncidents().size() == 1);
        List<RescueTeam> teamCopy = m.getTeams();
        teamCopy.clear();
        check("getTeams returns a copy", m.getTeams().size() == 3);
    }

    private static void uc4RegisterTeam() throws Exception {
        section("UC4 Register rescue team");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;
        check("3 teams are loaded at the start", m.getTeams().size() == 3);

        m.registerTeam(team("T4", "Bird", "bird handling", "net", 2));
        check("team is added", m.getTeams().size() == 4);
        check("new team is saved to the file", f.reload().getTeams().size() == 4);

        expectError("duplicate team ID", InvalidTeamException.class,
                () -> m.registerTeam(team("T4", "Bird", "bird handling", "net", 2)));
        expectError("duplicate team ID in another case", InvalidTeamException.class,
                () -> m.registerTeam(team("t1", "Bird", "bird handling", "net", 2)));
        check("a rejected duplicate is not stored", m.getTeams().size() == 4);
    }

    private static void uc5AssignTeam() throws Exception {
        section("UC5 Assign rescue team");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;
        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false);
        m.addIncident(dog);

        m.assignTeam("INC001", "T1", "C001");
        check("status becomes ASSIGNED", dog.getStatus() == IncidentStatus.ASSIGNED);
        check("team is linked to the incident", dog.getAssignedTeam() == teamById(m, "T1"));
        check("team workload goes up by 1", teamById(m, "T1").getCurrentWorkload() == 1);
        check("assignedBy records the coordinator ID", "C001".equals(dog.getAssignedBy()));

        IncidentManager again = f.reload();
        check("assignment is saved to the file", incidentById(again, "INC001").getStatus() == IncidentStatus.ASSIGNED
                && incidentById(again, "INC001").getAssignedTeam() == teamById(again, "T1")
                && teamById(again, "T1").getCurrentWorkload() == 1);

        check("assignedBy is saved to the file", "C001".equals(incidentById(again, "INC001").getAssignedBy()));

        RescueIncident lower = inc("INC006", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(lower);
        m.assignTeam("INC006", "T1", "C002");
        check("assignedBy keeps the coordinator ID that was given", "C002".equals(lower.getAssignedBy()));
        m.updateStatus("INC006", IncidentStatus.IN_PROGRESS);
        m.updateStatus("INC006", IncidentStatus.RESOLVED);

        RescueIncident nobody = inc("INC007", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(nobody);
        expectError("blank coordinator ID", RescueException.class, () -> m.assignTeam("INC007", "T1", "  "));
        expectError("null coordinator ID", RescueException.class, () -> m.assignTeam("INC007", "T1", null));
        check("a refused assignment records no coordinator", nobody.getAssignedBy() == null
                && nobody.getStatus() == IncidentStatus.REPORTED);

        expectError("incident not found", RescueException.class, () -> m.assignTeam("INC999", "T1", "C001"));
        RescueIncident second = inc("INC002", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(second);
        expectError("team not found", InvalidTeamException.class, () -> m.assignTeam("INC002", "T99", "C001"));
        check("a failed assignment leaves the incident REPORTED", second.getStatus() == IncidentStatus.REPORTED);

        expectError("incident that is already ASSIGNED", RescueException.class, () -> m.assignTeam("INC001", "T3", "C001"));

        RescueIncident snake = inc("INC003", reptile(AnimalCondition.TRAPPED), "Garden", 1, false);
        m.addIncident(snake);
        expectError("team with status UNAVAILABLE", TeamUnavailableException.class, () -> m.assignTeam("INC003", "T2", "C001"));
        check("a refused assignment leaves the workload alone", teamById(m, "T2").getCurrentWorkload() == 0);

        m.assignTeam("INC002", "T3", "C001");
        RescueIncident third = inc("INC004", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(third);
        expectError("team that reached its maximum workload", TeamUnavailableException.class,
                () -> m.assignTeam("INC004", "T3", "C001"));

        RescueIncident needs = inc("INC005", mammal(AnimalCondition.TRAPPED), "Forest", 1, false);
        needs.addRequirement("oxygen tank");
        m.addIncident(needs);
        expectError("team without the required equipment", MissingEquipmentException.class,
                () -> m.assignTeam("INC005", "T1", "C001"));
        try {
            m.assignTeam("INC005", "T1", "C001");
        } catch (MissingEquipmentException e) {
            check("the message names the missing equipment", e.getMessage().contains("oxygen tank"));
        }
        check("a refused assignment leaves the incident REPORTED", needs.getStatus() == IncidentStatus.REPORTED);

        m.updateStatus("INC001", IncidentStatus.IN_PROGRESS);
        m.updateStatus("INC001", IncidentStatus.RESOLVED);
        expectError("incident that is already RESOLVED", RescueException.class, () -> m.assignTeam("INC001", "T1", "C001"));
    }

    private static void uc6SearchTeams() throws Exception {
        section("UC6 Search available teams");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;

        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false);
        m.addIncident(dog);
        List<RescueTeam> found = m.findSuitableTeams(dog);
        check("T1 and T3 are suitable for a mammal", found.size() == 2);
        check("incident stays REPORTED when a team is found", dog.getStatus() == IncidentStatus.REPORTED);

        RescueIncident other = inc("INC002", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(other);
        m.assignTeam("INC002", "T1", "C001");
        found = m.findSuitableTeams(dog);
        check("the less busy team is listed first", found.get(0).getTeamId().equals("T3"));

        RescueIncident snake = inc("INC003", reptile(AnimalCondition.TRAPPED), "Garden", 1, false);
        m.addIncident(snake);
        check("no team for a reptile (the only reptile team is UNAVAILABLE)", m.findSuitableTeams(snake).isEmpty());
        check("incident becomes PENDING_ASSIGNMENT", snake.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);
        check("PENDING_ASSIGNMENT is saved to the file",
                incidentById(f.reload(), "INC003").getStatus() == IncidentStatus.PENDING_ASSIGNMENT);

        RescueIncident needs = inc("INC004", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        needs.addRequirement("oxygen tank");
        m.addIncident(needs);
        check("no team has the required equipment", m.findSuitableTeams(needs).isEmpty());
        check("so that incident is also pending", needs.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);

        found = m.findSuitableTeams(other);
        check("searching an assigned incident does not change its status", other.getStatus() == IncidentStatus.ASSIGNED);
        check("searching again for a pending incident keeps it pending",
                m.findSuitableTeams(snake).isEmpty() && snake.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);
    }

    private static void uc7UpdateStatus() throws Exception {
        section("UC7 Update incident status");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;
        RescueIncident i = inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false);
        m.addIncident(i);

        expectError("REPORTED to IN_PROGRESS skips a step", RescueException.class,
                () -> m.updateStatus("INC001", IncidentStatus.IN_PROGRESS));
        expectError("REPORTED to RESOLVED skips steps", RescueException.class,
                () -> m.updateStatus("INC001", IncidentStatus.RESOLVED));
        expectError("same status again", RescueException.class,
                () -> m.updateStatus("INC001", IncidentStatus.REPORTED));
        expectError("ASSIGNED cannot be set by hand", RescueException.class,
                () -> m.updateStatus("INC001", IncidentStatus.ASSIGNED));
        check("a refused change keeps the old status", i.getStatus() == IncidentStatus.REPORTED);

        m.updateStatus("INC001", IncidentStatus.PENDING_ASSIGNMENT);
        check("REPORTED to PENDING_ASSIGNMENT is allowed", i.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);
        expectError("PENDING_ASSIGNMENT to RESOLVED is not allowed", RescueException.class,
                () -> m.updateStatus("INC001", IncidentStatus.RESOLVED));

        RescueIncident j = inc("INC002", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(j);
        m.assignTeam("INC002", "T1", "C001");
        check("workload is 1 while the job is open", teamById(m, "T1").getCurrentWorkload() == 1);
        m.updateStatus("INC002", IncidentStatus.IN_PROGRESS);
        check("ASSIGNED to IN_PROGRESS is allowed", j.getStatus() == IncidentStatus.IN_PROGRESS);
        check("workload is unchanged while IN_PROGRESS", teamById(m, "T1").getCurrentWorkload() == 1);
        m.updateStatus("INC002", IncidentStatus.RESOLVED);
        check("IN_PROGRESS to RESOLVED is allowed", j.getStatus() == IncidentStatus.RESOLVED);
        check("the team is free again after RESOLVED", teamById(m, "T1").getCurrentWorkload() == 0);
        check("status change is saved to the file",
                incidentById(f.reload(), "INC002").getStatus() == IncidentStatus.RESOLVED
                        && teamById(f.reload(), "T1").getCurrentWorkload() == 0);

        expectError("RESOLVED cannot go back to REPORTED", RescueException.class,
                () -> m.updateStatus("INC002", IncidentStatus.REPORTED));
        expectError("RESOLVED cannot go back to IN_PROGRESS", RescueException.class,
                () -> m.updateStatus("INC002", IncidentStatus.IN_PROGRESS));
        expectError("RESOLVED to RESOLVED", RescueException.class,
                () -> m.updateStatus("INC002", IncidentStatus.RESOLVED));
        check("resolving twice never makes the workload negative", teamById(m, "T1").getCurrentWorkload() == 0);
        expectError("unknown incident ID", RescueException.class,
                () -> m.updateStatus("INC999", IncidentStatus.RESOLVED));
    }

    private static void uc8GenerateReport() throws Exception {
        section("UC8 Generate rescue report");
        Fixture f = new Fixture();
        IncidentManager m = f.manager;

        String empty = m.generateReport();
        check("report of an empty system", empty.contains("Total incidents: 0")
                && empty.contains("Completed (0)") && empty.contains("Pending (0)"));

        m.addIncident(inc("INC001", mammal(AnimalCondition.DISPLACED), "Park", 1, false));
        m.addIncident(inc("INC002", mammal(AnimalCondition.INJURED), "Galle Road highway", 2, true));
        RescueIncident done = inc("INC003", mammal(AnimalCondition.TRAPPED), "Park", 1, false);
        m.addIncident(done);
        m.assignTeam("INC003", "T1", "C001");
        m.updateStatus("INC003", IncidentStatus.IN_PROGRESS);
        m.updateStatus("INC003", IncidentStatus.RESOLVED);

        String report = m.generateReport();
        check("report counts all incidents", report.contains("Total incidents: 3"));
        check("report has 1 completed incident", report.contains("Completed (1)"));
        check("report has 2 pending incidents", report.contains("Pending (2)"));
        int completedAt = report.indexOf("Completed");
        int pendingAt = report.indexOf("Pending");
        check("the resolved incident is listed under Completed",
                report.indexOf("INC003") > completedAt && report.indexOf("INC003") < pendingAt);
        check("pending incidents are listed under Pending",
                report.indexOf("INC001") > pendingAt && report.indexOf("INC002") > pendingAt);
        check("the more urgent pending incident comes first", report.indexOf("INC002") < report.indexOf("INC001"));
        check("each line shows the team", report.contains("T1"));
        check("an incident without a team says so", report.contains("no team"));

        String onDisk = Files.readString(Paths.get("reports", "rescue_report.txt"));
        check("the report is written to reports/rescue_report.txt", onDisk.equals(report));
    }

    // 11. concurrency

    private static void concurrencyTests() throws Exception {
        section("Concurrency");

        // many reports processed by several threads
        Fixture f = new Fixture();
        Queue<RescueIncident> queue = new ConcurrentLinkedQueue<>();
        for (int n = 1; n <= 40; n++) {
            queue.add(inc(String.format("INC%03d", n), mammal(AnimalCondition.INJURED), "Park", 1, false));
        }
        ExecutorService pool = Executors.newFixedThreadPool(4);
        for (int n = 0; n < 4; n++) {
            pool.submit(new IncidentProcessor(queue, f.manager));
        }
        pool.shutdown();
        check("processors finish in time", pool.awaitTermination(30, TimeUnit.SECONDS));
        check("all 40 reports are stored", f.manager.getIncidents().size() == 40);
        Set<String> ids = new HashSet<>();
        for (RescueIncident i : f.manager.getIncidents()) ids.add(i.getIncidentId());
        check("no report was stored twice", ids.size() == 40);
        check("the queue is empty afterwards", queue.isEmpty());
        check("file integrity: the file holds all 40 reports", f.reload().getIncidents().size() == 40);
        check("file integrity: every row can be read back", Files.readAllLines(f.incidents).size() == 41);

        // same report submitted many times at once
        Fixture g = new Fixture();
        Queue<RescueIncident> same = new ConcurrentLinkedQueue<>();
        for (int n = 0; n < 8; n++) {
            same.add(inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false));
        }
        ExecutorService pool2 = Executors.newFixedThreadPool(4);
        for (int n = 0; n < 4; n++) {
            pool2.submit(new IncidentProcessor(same, g.manager));
        }
        pool2.shutdown();
        pool2.awaitTermination(30, TimeUnit.SECONDS);
        check("the same ID sent 8 times is stored once", g.manager.getIncidents().size() == 1);

        // many threads try to take the last places in one team
        Fixture h = new Fixture();
        for (int n = 1; n <= 6; n++) {
            h.manager.addIncident(inc("INC00" + n, mammal(AnimalCondition.INJURED), "Park", 1, false));
        }
        ExecutorService pool3 = Executors.newFixedThreadPool(6);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger refused = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int n = 1; n <= 6; n++) {
            final String id = "INC00" + n;
            futures.add(pool3.submit((Callable<Void>) () -> {
                start.await();
                try {
                    h.manager.assignTeam(id, "T1", "C001");
                    succeeded.incrementAndGet();
                } catch (TeamUnavailableException e) {
                    refused.incrementAndGet();
                }
                return null;
            }));
        }
        start.countDown();
        for (Future<?> future : futures) future.get(30, TimeUnit.SECONDS);
        pool3.shutdown();
        check("team with room for 2 accepts exactly 2 of 6 simultaneous assignments", succeeded.get() == 2);
        check("the other 4 are refused", refused.get() == 4);
        check("the team workload is exactly 2", teamById(h.manager, "T1").getCurrentWorkload() == 2);
        check("file integrity: saved workload matches", teamById(h.reload(), "T1").getCurrentWorkload() == 2);

        // workload counter under pressure
        RescueTeam counter = team("T1", "Mammal", "mammal handling", "", 100000);
        ExecutorService pool4 = Executors.newFixedThreadPool(4);
        for (int n = 0; n < 4; n++) {
            pool4.submit(() -> {
                for (int k = 0; k < 500; k++) counter.incrementWorkload();
            });
        }
        pool4.shutdown();
        pool4.awaitTermination(30, TimeUnit.SECONDS);
        check("4 threads x 500 increments give exactly 2000", counter.getCurrentWorkload() == 2000);

        // priority tasks
        PriorityCalculator calc = new PriorityCalculator();
        List<RescueIncident> batch = new ArrayList<>();
        for (int n = 1; n <= 10; n++) {
            batch.add(inc("INC" + n, mammal(AnimalCondition.INJURED), "River road", 1, n % 2 == 0));
        }
        ExecutorService pool5 = Executors.newFixedThreadPool(3);
        for (RescueIncident i : batch) pool5.submit(new PriorityTask(i, calc));
        pool5.shutdown();
        pool5.awaitTermination(30, TimeUnit.SECONDS);
        boolean allSet = true;
        boolean allRight = true;
        for (RescueIncident i : batch) {
            if (i.getPriority() == null) allSet = false;
            if (i.getPriorityScore() != calc.calculateScore(i)) allRight = false;
        }
        check("PriorityTask sets a priority on all 10 incidents", allSet);
        check("PriorityTask scores match the calculator", allRight);

        RescueIncident bad = inc("INC99", mammal(AnimalCondition.INJURED), "Park", 0, false);
        Thread t = new Thread(new PriorityTask(bad, calc));
        t.start();
        t.join(5000);
        check("PriorityTask handles an invalid incident without crashing", !t.isAlive() && bad.getPriority() == null);

        // team search tasks
        Fixture s = new Fixture();
        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false);
        TeamSearchTask search = new TeamSearchTask(dog, s.manager.getTeams(), new TeamMatcher());
        Thread st = new Thread(search);
        st.start();
        st.join(5000);
        check("TeamSearchTask finds the 2 suitable teams", search.getResult().size() == 2);

        RescueIncident snake = inc("INC002", reptile(AnimalCondition.INJURED), "Park", 1, false);
        TeamSearchTask none = new TeamSearchTask(snake, s.manager.getTeams(), new TeamMatcher());
        Thread nt = new Thread(none);
        nt.start();
        nt.join(5000);
        check("TeamSearchTask returns an empty list when nobody fits", none.getResult().isEmpty());
    }

    // 12. end-to-end scenarios (acceptance testing)

    private static void endToEndScenarios() throws Exception {
        section("End-to-end scenarios");

        // A: the normal life of one incident
        Fixture a = new Fixture();
        RescueIncident dog = inc("INC001", mammal(AnimalCondition.INJURED), "Galle Road highway", 2, true);
        a.manager.addIncident(dog);
        List<RescueTeam> suitable = a.manager.findSuitableTeams(dog);
        a.manager.assignTeam("INC001", suitable.get(0).getTeamId(), "C001");
        a.manager.updateStatus("INC001", IncidentStatus.IN_PROGRESS);
        a.manager.updateStatus("INC001", IncidentStatus.RESOLVED);
        check("Scenario A: report -> search -> assign -> progress -> resolve",
                dog.getStatus() == IncidentStatus.RESOLVED && dog.getPriority() == PriorityLevel.CRITICAL);
        check("Scenario A: the report lists it as completed", a.manager.generateReport().contains("Completed (1)"));
        check("Scenario A: everything survives a restart",
                incidentById(a.reload(), "INC001").getStatus() == IncidentStatus.RESOLVED);

        // B: no team available, then a new team is registered
        Fixture b = new Fixture();
        RescueIncident eagle = inc("INC001", bird(AnimalCondition.INJURED), "Cliff", 1, true);
        b.manager.addIncident(eagle);
        RescueIncident eagle2 = inc("INC002", bird(AnimalCondition.INJURED), "Cliff", 1, true);
        b.manager.addIncident(eagle2);
        b.manager.assignTeam("INC001", "T1", "C001");
        b.manager.assignTeam("INC002", "T1", "C001");
        RescueIncident eagle3 = inc("INC003", bird(AnimalCondition.INJURED), "Cliff", 1, true);
        b.manager.addIncident(eagle3);
        check("Scenario B: no free bird team", b.manager.findSuitableTeams(eagle3).isEmpty());
        check("Scenario B: the incident waits as PENDING_ASSIGNMENT", eagle3.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);
        b.manager.registerTeam(team("T4", "Bird", "bird handling", "net", 2));
        check("Scenario B: the new team is now suitable", b.manager.findSuitableTeams(eagle3).size() == 1);
        b.manager.assignTeam("INC003", "T4", "C001");
        check("Scenario B: a pending incident can be assigned", eagle3.getStatus() == IncidentStatus.ASSIGNED);

        // C: priorities decide the order in the report
        Fixture c = new Fixture();
        c.manager.addIncident(inc("INC001", mammal(AnimalCondition.DISPLACED), "Park", 1, false));
        c.manager.addIncident(inc("INC002", mammal(AnimalCondition.TRAPPED), "Park", 1, true));
        c.manager.addIncident(inc("INC003", mammal(AnimalCondition.INJURED), "Highway", 3, true));
        String report = c.manager.generateReport();
        check("Scenario C: CRITICAL, then HIGH, then LOW",
                report.indexOf("INC003") < report.indexOf("INC002") && report.indexOf("INC002") < report.indexOf("INC001"));

        // D: two incidents compete for a team with limited capacity
        Fixture d = new Fixture();
        RescueIncident first = inc("INC001", mammal(AnimalCondition.INJURED), "Park", 1, false);
        RescueIncident second = inc("INC002", mammal(AnimalCondition.INJURED), "Park", 1, false);
        d.manager.addIncident(first);
        d.manager.addIncident(second);
        d.manager.assignTeam("INC001", "T3", "C001");
        expectError("Scenario D: T3 can only take one incident", TeamUnavailableException.class,
                () -> d.manager.assignTeam("INC002", "T3", "C001"));
        d.manager.updateStatus("INC001", IncidentStatus.IN_PROGRESS);
        d.manager.updateStatus("INC001", IncidentStatus.RESOLVED);
        d.manager.assignTeam("INC002", "T3", "C001");
        check("Scenario D: after resolving, the team takes the next incident",
                second.getStatus() == IncidentStatus.ASSIGNED && teamById(d.manager, "T3").getCurrentWorkload() == 1);
    }
}