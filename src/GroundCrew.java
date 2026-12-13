import java.util.Random;

public class GroundCrew extends Thread {
    private final Plane plane;
    private final Random rand;

    public GroundCrew(Plane plane) {
        super("Thread-Crew-" + plane.planeName().substring(6));
        this.plane = plane;
        this.rand = plane.workerRandom(2);
    }

    @Override
    public void run() {
        String me = plane.planeName() + "'s Ground Crew";
        try {
            plane.await(Plane.Stage.DISEMBARKED);
            Logger.log(me + ": Refilling supplies and cleaning " + plane.planeName() + ".");
            Thread.sleep(Config.serviceTime(rand));
            Logger.log(me + ": Supplies refilled and cabin cleaned.");
            plane.signal(Plane.Stage.SERVICED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
