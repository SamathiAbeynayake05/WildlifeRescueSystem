# Urban Wildlife Rescue Coordination System

A console application written in Java that helps a wildlife rescue organisation record injured or distressed
animal reports, rank them by priority, find a suitable rescue team and track each incident until it is resolved.

## Features

- Report an incident with a generated unique ID
- Automatic priority score and level (Critical, High, Medium, Low)
- Rescue team profiles with skills, equipment, status and workload
- Team matching by animal type, skills, equipment, availability and workload
- Incidents stay in Pending Assignment when no suitable team is free
- Update incident status (Reported, Pending Assignment, Assigned, In Progress, Resolved)
- Rescue report of completed and pending incidents
- CSV file handling for incidents and teams
- Custom exception handling for invalid data and file problems
- Multithreading for incoming reports, priority calculation and team searching
- Logging to a file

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

## Project structure

    wildlife-rescue/
    |-- src/
    |   |-- app/         Main (console menu)
    |   |-- model/       entity classes and enums
    |   |-- service/     IncidentManager, PriorityCalculator, TeamMatcher, FileManager
    |   |-- tasks/       Runnable classes used for threads
    |   |-- exception/   RescueException and its subclasses
    |   `-- util/        helper classes
    |-- data/            CSV files
    |-- docs/            UML diagrams
    |-- logs/            created when the program runs
    `-- reports/         generated rescue reports

## Main classes

| Class | Role |
|---|---|
| RescueIncident | One reported incident (animal, location, priority, status, assigned team) |
| Animal, Bird, Reptile, Mammal | Animal hierarchy using inheritance and polymorphism |
| RescueTeam, Equipment | Team profile and its equipment |
| Person, Reporter, RescueCoordinator | People who use the system |
| IncidentManager | Coordinates incidents, teams and the other services |
| PriorityCalculator | Calculates the priority score and level |
| TeamMatcher | Finds and ranks suitable teams |
| FileManager | Reads and writes the CSV files and reports |

## Data files

| File | Content |
|---|---|
| data/incidents.csv | Saved incidents |
| data/teams.csv | Registered rescue teams |

Lists inside one column are separated with `;`.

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

All of them extend `RescueException`.

## Concurrency

- IncidentProcessor handles multiple incoming reports at the same time
- PriorityTask calculates priorities concurrently
- TeamSearchTask searches teams for several pending incidents concurrently

## Design documents

UML diagrams (use case, activity, class and sequence) are in the `docs` folder.

## Version control

The commit history shows the project being built step by step, from the design documents to the final menu.

## Author

Samathi Abeynayake