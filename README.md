# Airport Simulation (Java)

A multithreaded airport simulation. Planes, an air traffic controller (ATC), passengers, ground crews and a refuelling truck all run as separate threads and have to share one runway, three gates and a single refuelling truck without ever breaking the safety rules.

Built as a university coursework project to practise concurrency: thread synchronisation, shared resources, deadlock avoidance and priority handling.

## What it simulates

Six planes arrive at a small airport. Each plane goes through the same cycle:

1. Requests landing from the ATC and circles until it is cleared
2. Lands, taxis to its assigned gate and docks
3. Passengers disembark
4. The ground crew cleans and restocks the plane while the refuelling truck refuels it
5. New passengers board
6. Undocks, taxis to the runway, requests take-off and leaves

### Rules the ATC enforces

- One runway: only one plane can land or take off at a time (otherwise the ATC denies with `Runway Busy`)
- Three gates, and at most three planes on the ground at once (otherwise `Airport Full`)
- One shared refuelling truck: planes queue for it and wait their turn
- Take-off requests are served before ordinary landing requests, so the gates free up
- **Emergency landing:** the last plane runs low on fuel. It is held back until the airport is congested, then it sends a MAYDAY and is cleared to land before the planes already waiting

## Threads

| Thread | Count | Role |
|---|---|---|
| `AirportSimulation` (main) | 1 | Starts everything and waits for it to finish |
| `ATC` | 1 | Grants or denies landings and take-offs, assigns gates, runs the end-of-simulation checks |
| `FlightSchedule` | 1 | Releases planes at random intervals and triggers the emergency plane |
| `Plane` | 6 | One thread per aircraft |
| `PassengerGroup` | 6 | Disembarks and boards the passengers of one plane |
| `GroundCrew` | 6 | Cleans and restocks one plane |
| `RefuelTruck` | 1 | Serves one plane at a time from a queue |

## How the concurrency works

- The ATC's shared state (runway flag, gate owners, landing and take-off queues, ground count) is protected with `synchronized` methods. Planes block with `wait()` until the ATC grants them permission, and the ATC wakes them with `notifyAll()`.
- Each plane tracks its progress through five stages (`DOCKED`, `DISEMBARKED`, `SERVICED`, `REFUELLED`, `BOARDED`). The passenger, crew and truck threads wait for and signal these stages, so boarding cannot start until servicing and refuelling are both done.
- `Logger` is synchronised so log lines from different threads never interleave mid-line.
- A **seed** can be passed on the command line. It fixes the random passenger counts, arrival gaps and service times so you can compare runs. The exact order of log lines can still differ slightly, because it depends on thread scheduling.

## Built-in checks

When the last plane leaves, the ATC prints seven sanity checks (all gates empty, nobody left on the ground, runway free, queues empty, never more than three planes on the ground, no runway or gate misuse, every plane served) and statistics on passengers and waiting time before landing.

## How to run

You need a JDK (the project uses only the standard library and runs on Java 21).

```bash
# from the project folder
mkdir bin
javac -d bin src/*.java

# run with a random seed
java -cp bin AirportSimulation

# or with a fixed seed
java -cp bin AirportSimulation 42
```

A full run takes about 25 to 30 seconds (the program is designed to finish within 60 seconds). Settings such as the number of planes, gates and timings are in `src/Config.java`.

It also opens as an Eclipse project (`.project` and `.classpath` are included).

## Example output (seed 42)

Emergency plane handled while the airport is full:

```
[  8.95s] Thread-Plane-6         : Plane-6: MAYDAY MAYDAY! Fuel shortage - requesting EMERGENCY landing.
[  8.95s] Thread-ATC             : ATC: MAYDAY received from Plane-6 (fuel shortage). Emergency priority: it lands before the waiting planes.
[  8.95s] Thread-ATC             : ATC: Airport status: Gate-1 = empty | Gate-2 = Plane-2 (docked) | Gate-3 = Plane-3 (docked) | on ground = 3/3 | circling = Plane-4, Plane-5, Plane-6
[  8.95s] Thread-ATC             : ATC: Landing Permission Denied for Plane-6, Airport Full. Keep circling.
[ 10.95s] Thread-ATC             : ATC: Landing Permission granted for Plane-6. (EMERGENCY, priority over waiting aircraft)
```

End of the same run:

```
ATC: Check 1 - all 3 gates are empty ............ PASSED
ATC: Check 2 - no aircraft left on the ground (0) ..... PASSED
ATC: Check 3 - runway is free .......................... PASSED
ATC: Check 4 - landing and take-off queues are empty ... PASSED
ATC: Check 5 - never more than 3 aircraft on ground (peak 3) ... PASSED
ATC: Check 6 - no runway/gate misuse detected (0) ..... PASSED
ATC: Check 7 - every plane was served (6/6) ....... PASSED
ATC: Planes served ........... 6 of 6
ATC: Passengers disembarked .. 109
ATC: Passengers boarded ...... 120
ATC:    Maximum = 11.27 s | Average = 4.20 s | Minimum = 0.00 s
```

The full log is in [`sample_output_seed42.txt`](sample_output_seed42.txt).

## Project structure

```
src/
  AirportSimulation.java   entry point
  ATC.java                 air traffic controller (runway, gates, emergency priority, checks)
  Plane.java               aircraft thread and stage tracking
  PassengerGroup.java      disembarking and boarding
  GroundCrew.java          cleaning and restocking
  RefuelTruck.java         single shared truck with a queue
  FlightSchedule.java      arrivals and the emergency scenario
  Config.java              all constants
  Logger.java              thread-safe timestamped logging
```
