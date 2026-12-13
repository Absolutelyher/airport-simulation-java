import java.util.Random;

public class PassengerGroup extends Thread {
    private final Plane plane;
    private final Random rand;

    public PassengerGroup(Plane plane) {
        super("Thread-Passengers-" + plane.planeName().substring(6));
        this.plane = plane;
        this.rand = plane.workerRandom(1);
    }

    @Override
    public void run() {
        String me = plane.planeName() + "'s Passengers";
        try {
            plane.await(Plane.Stage.DOCKED);
            Logger.log(me + ": Disembarking out of " + plane.planeName() + " at Gate-"
                    + plane.gateNumber() + " (" + plane.arrivingPassengers() + " passengers).");
            Thread.sleep(Config.serviceTime(rand));
            Logger.log(me + ": All " + plane.arrivingPassengers() + " passengers have disembarked.");
            plane.signal(Plane.Stage.DISEMBARKED);

            plane.await(Plane.Stage.SERVICED);

            plane.await(Plane.Stage.REFUELLED);
            Logger.log(me + ": Embarking " + plane.planeName() + " (" + plane.departingPassengers()
                    + " new passengers).");
            Thread.sleep(Config.serviceTime(rand));
            Logger.log(me + ": All " + plane.departingPassengers() + " passengers are on board.");
            plane.signal(Plane.Stage.BOARDED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
