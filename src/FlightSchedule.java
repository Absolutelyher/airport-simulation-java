import java.util.ArrayList;
import java.util.Random;

public class FlightSchedule extends Thread {
    private final int total;
    private final ATC atc;
    private final RefuelTruck truck;
    private final long seed;
    private final Random rand;
    private final ArrayList<Thread> started = new ArrayList<Thread>();

    public FlightSchedule(int total, ATC atc, RefuelTruck truck, long seed) {
        super("Thread-FlightSchedule");
        this.total = total;
        this.atc = atc;
        this.truck = truck;
        this.seed = seed;
        this.rand = new Random(seed);
    }

    @Override
    public void run() {
        try {
            for (int i = 1; i <= total; i++) {
                boolean emergency = (i == total);

                if (emergency) {
                    Logger.log("FlightSchedule: Plane-" + i + " is running out of fuel. Waiting until the airport is congested...");
                    if (!atc.awaitCongestion(Config.CONGESTION_TIMEOUT_MS)) {
                        Logger.log("FlightSchedule: No congestion built up in time, releasing Plane-" + i + " anyway.");
                    }
                }
                launch(i, emergency);
                if (i < total - 1) {
                    int gap = rand.nextInt(3) * 1000;
                    Logger.log("FlightSchedule: Next plane arrives in " + (gap / 1000) + " s.");
                    Thread.sleep(gap);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void launch(int id, boolean emergency) {
        Plane plane = new Plane(id, emergency, atc, truck, seed);
        PassengerGroup passengers = new PassengerGroup(plane);
        GroundCrew crew = new GroundCrew(plane);
        synchronized (this) {
            started.add(plane);
            started.add(passengers);
            started.add(crew);
        }
        Logger.log("FlightSchedule: Plane-" + id + " enters the airspace of Asia Pacific Airport.");
        plane.start();
        passengers.start();
        crew.start();
    }

    public synchronized ArrayList<Thread> startedThreads() {
        return new ArrayList<Thread>(started);
    }
}
