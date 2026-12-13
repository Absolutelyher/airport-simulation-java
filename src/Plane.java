import java.util.Random;

public class Plane extends Thread {
    public enum Stage { DOCKED, DISEMBARKED, SERVICED, REFUELLED, BOARDED }

    boolean landingGranted = false;
    boolean takeoffGranted = false;
    int assignedGate = -1;
    long requestTime = 0;
    String lastDenial = null;
    boolean emergencyAcknowledged = false;

    private final int id;
    private final boolean emergency;
    private final long seed;
    private final ATC atc;
    private final RefuelTruck truck;
    private final int arrivingPassengers;
    private final int departingPassengers;
    private int gateNumber = 0;

    private final Object stageLock = new Object();
    private final boolean[] stageDone = new boolean[Stage.values().length];

    public Plane(int id, boolean emergency, ATC atc, RefuelTruck truck, long seed) {
        super("Thread-Plane-" + id);
        this.id = id;
        this.emergency = emergency;
        this.atc = atc;
        this.truck = truck;
        this.seed = seed;
        Random rand = new Random(seed + 7919L * id);
        arrivingPassengers = 1 + rand.nextInt(Config.MAX_PASSENGERS);
        departingPassengers = 1 + rand.nextInt(Config.MAX_PASSENGERS);
    }

    public String planeName()           { return "Plane-" + id; }
    public boolean isEmergency()        { return emergency; }
    public int arrivingPassengers()     { return arrivingPassengers; }
    public int departingPassengers()    { return departingPassengers; }
    public int gateNumber()             { return gateNumber; }

    public Random workerRandom(int salt) {
        return new Random(seed + 7919L * id + salt);
    }

    public void signal(Stage s) {
        synchronized (stageLock) {
            stageDone[s.ordinal()] = true;
            stageLock.notifyAll();
        }
    }

    public void await(Stage s) throws InterruptedException {
        synchronized (stageLock) {
            while (!stageDone[s.ordinal()]) {
                stageLock.wait();
            }
        }
    }

    @Override
    public void run() {
        String me = planeName();
        try {
            if (emergency) {
                Logger.log(me + ": MAYDAY MAYDAY! Fuel shortage - requesting EMERGENCY landing.");
            } else {
                Logger.log(me + ": Requesting Landing.");
            }
            int gate = atc.requestLanding(this);
            Logger.log(me + ": Landing.");
            Thread.sleep(Config.LAND_MS);
            Logger.log(me + ": Landed.");
            atc.landed(this);

            Logger.log(me + ": Coasting to Gate-" + (gate + 1) + ".");
            Thread.sleep(Config.COAST_TO_GATE_MS);
            Thread.sleep(Config.DOCK_MS);
            Logger.log(me + ": Docked at Gate-" + (gate + 1) + ".");
            atc.docked(this);
            gateNumber = gate + 1;
            signal(Stage.DOCKED);

            await(Stage.DISEMBARKED);
            Logger.log(me + ": Requesting the refuelling truck.");
            truck.requestRefuel(this);
            await(Stage.REFUELLED);
            await(Stage.BOARDED);

            Logger.log(me + ": Undocking from Gate-" + (gate + 1) + ".");
            Thread.sleep(Config.UNDOCK_MS);
            atc.undocked(this);
            Logger.log(me + ": Coasting to the runway.");
            Thread.sleep(Config.COAST_TO_RUNWAY_MS);
            Logger.log(me + ": Requesting Taking off.");
            atc.requestTakeoff(this);
            Logger.log(me + ": Taking-off.");
            Thread.sleep(Config.TAKEOFF_MS);
            Logger.log(me + ": Airborne. Left Asia Pacific Airport.");
            atc.tookOff(this, arrivingPassengers, departingPassengers);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
