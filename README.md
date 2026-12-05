# Urban Wildlife Rescue Coordination System

A console application written in Java that helps a wildlife rescue organisation record injured or distressed
animal reports, rank them by priority, find a suitable rescue team and track each incident until it is resolved.

Module: CM2601 Object Oriented Development
Author: Samathi Abeynayake

## Features

- Report an incident with a generated unique ID
- Automatic priority score and level (Critical, High, Medium, Low)
- Rescue team profiles with skills, equipment, status and workload
- Team matching by animal type, skills, equipment, availability and workload
- Incidents stay in Pending Assignment when no suitable team is free
- Records which coordinator assigned each team (assigned by coordinator ID)
- Update incident status (Reported, Pending Assignment, Assigned, In Progress, Resolved)
- Rescue report of completed and pending incidents
- Role-based menus for Reporter, Rescue Coordinator and Rescue Team
- CSV file handling for incidents and teams
- Input validation and custom exception handling for invalid data and file problems
- Multithreading for incoming reports, priority calculation and team searching
- Logging to a file
- Automated test suite (319 checks, no external libraries)

## Requirements

- JDK 11 or newer
- No external libraries

## How to run

Compile and run from the project folder:

    mkdir out
    javac -d out $(find src -name "*.java")
    java -cp out app.Main

On Windows (Command Prompt):

    mkdir out
    dir /s /b src\*.java > sources.txt
    javac -d out @sources.txt
    java -cp out app.Main

In IntelliJ: open the project folder, mark `src` as Sources Root and run `app.Main`.
Run it from the project folder so it can find the `data` folder.

## How to run the tests

The tests are plain Java (no JUnit). They run on temporary copies of the CSV files, so the real `data` folder is
not changed.

    java -cp out tests.SystemTests

In IntelliJ: run `tests.SystemTests`. Every line starts with PASS or FAIL and the last lines show the totals.

The suite covers the enums, model classes, priority calculation, team matching, CSV helper, file handling and
file integrity, all 8 use cases, concurrency (threads) and four end-to-end scenarios.

## Roles and menus

At the start the user chooses who they are. The menu then shows only the options that role needs.

| Role | Options |
|---|---|
| Reporter | Report incident, View incident |
| Rescue Coordinator | All options (enters a coordinator ID and details first) |
| Rescue Team | View incident, Update incident status (only for incidents assigned to their team) |

Option 9 switches user and option 0 exits.

The 8 use cases: report incident, assess incident priority, view incident, register rescue team, assign rescue
team, search available teams, update incident status, generate rescue report.

## Project structure

    wildlife-rescue/
    |-- src/
    |   |-- app/         Main (console menu)
    |   |-- model/       entity classes and enums
    |   |-- service/     IncidentManager, PriorityCalculator, TeamMatcher, FileManager
    |   |-- tasks/       Runnable classes used for threads
    |   |-- exception/   RescueException and its subclasses
    |   |-- util/        CsvUtil, AppLogger
    |   `-- tests/       SystemTests
    |-- data/            CSV files
    |-- docs/            UML diagrams
    |-- logs/            created when the program runs
    `-- reports/         generated rescue reports

## Main classes

| Class | Role |
|---|---|
| RescueIncident | One reported incident (animal, location, priority, status, assigned team, assigned by) |
| Animal, AnimalType | Animal details. AnimalType is an enum (Bird, Reptile, Mammal) that gives the label and the required skill |
| AnimalCondition, IncidentStatus, PriorityLevel, TeamStatus | Enums. IncidentStatus controls which status changes are allowed |
| RescueTeam, Equipment | Team profile and its equipment |
| Person (abstract), Reporter, RescueCoordinator | People who use the system. Inheritance and polymorphism through the overridden `getRole()` |
| IncidentManager | Coordinates incidents, teams and the other services |
| PriorityCalculator | Calculates the priority score and level |
| TeamMatcher | Finds and ranks suitable teams |
| FileManager | Reads and writes the CSV files and reports |
| CsvUtil, AppLogger | CSV helper and file logger |

## Data files

| File | Content |
|---|---|
| data/incidents.csv | Saved incidents (18 columns, the last one is `assignedBy`) |
| data/teams.csv | Registered rescue teams |

Lists inside one column are separated with `;`. Older 17-column incident rows (without `assignedBy`) still load.

## Exception handling

| Situation | Exception |
|---|---|
| Invalid animal type | InvalidAnimalTypeException |
| Invalid priority information | InvalidPriorityException |
| Missing location | MissingLocationException |
| Invalid team information | InvalidTeamException |
| Duplicate incident ID | DuplicateIncidentException |
| Invalid CSV data | InvalidCSVDataException |
| File read or write failure | FileOperationException |
| Assigning an unavailable team | TeamUnavailableException |
| Assigning a team without the required equipment | MissingEquipmentException |

All of them extend `RescueException`, which carries an error code (E01 to E11).

## Concurrency

- IncidentProcessor handles multiple incoming reports at the same time
- PriorityTask calculates priorities concurrently
- TeamSearchTask searches teams for an incident in a separate thread
- Shared data in IncidentManager and RescueTeam is protected with `synchronized`

## Logging

Important events (startup problems, assignments with the coordinator ID, status changes, refused actions and
file errors) are written to `logs/rescue.log` with the time, level and thread name.

## Design documents

UML diagrams (use case, activity, class and sequence) are in the `docs` folder.

## Version control

The commit history shows the project being built step by step on feature branches, from the design documents to
the final menu, role-based access, coordinator tracking and tests.
