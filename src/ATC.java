import java.util.ArrayList;
import java.util.Locale;

public class ATC extends Thread {
    private final int totalPlanes;
    private long simStart;

    private int groundCount = 0;
    private boolean runwayBusy = false;
    private final Plane[] gateOwner = new Plane[Config.GATES];
    private final boolean[] gateDocked = new boolean[Config.GATES];
    private final ArrayList<Plane> landingQueue = new ArrayList<Plane>();
    private final ArrayList<Plane> takeoffQueue = new ArrayList<Plane>();
    private int departed = 0;

    private int peakOnGround = 0;
    private int safetyViolations = 0;
    private int landings = 0;
    private long waitMax = 0;
    private long waitMin = Long.MAX_VALUE;
    private long waitTotal = 0;
    private int passengersDisembarked = 0;
    private int passengersBoarded = 0;

    public ATC(int totalPlanes) {
        super("Thread-ATC");
        this.totalPlanes = totalPlanes;
    }

    public synchronized int requestLanding(Plane p) throws InterruptedException {
        p.requestTime = System.currentTimeMillis();
        p.landingGranted = false;
        landingQueue.add(p);
        notifyAll();

        while (!p.landingGranted) {
            wait();
        }
        return p.assignedGate;
    }

    public synchronized void landed(Plane p) {
        if (!runwayBusy) {
            safetyViolations++;
        }
        runwayBusy = false;
        notifyAll();
    }

    public synchronized void docked(Plane p) {
        int g = p.assignedGate;
        if (gateOwner[g] != p || gateDocked[g]) {
            safetyViolations++;
        }
        gateDocked[g] = true;
    }

    public synchronized void undocked(Plane p) {
        int g = p.assignedGate;
        if (gateOwner[g] != p) {
            safetyViolations++;
        }
        gateOwner[g] = null;
        gateDocked[g] = false;
        notifyAll();
    }

    public synchronized void requestTakeoff(Plane p) throws InterruptedException {
        p.takeoffGranted = false;
        takeoffQueue.add(p);
        notifyAll();
        while (!p.takeoffGranted) {
            wait();
        }
    }

    public synchronized void tookOff(Plane p, int disembarked, int boarded) {
        if (!runwayBusy) {
            safetyViolations++;
        }
        runwayBusy = false;
        groundCount--;
        departed++;
        passengersDisembarked += disembarked;
        passengersBoarded += boarded;
        notifyAll();
    }

    public synchronized boolean awaitCongestion(long timeoutMs) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (!(groundCount >= Config.MAX_ON_GROUND && landingQueue.size() >= 2 && dockedGates() >= 2)) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) {
                return false;
            }
            wait(left);
        }
        return true;
    }

    @Override
    public void run() {
        simStart = System.currentTimeMillis();
        Logger.log("ATC: Control tower open. Expecting " + totalPlanes + " flights.");
        try {
            synchronized (this) {
                while (departed < totalPlanes) {
                    if (!decide()) {
                        wait();
                    }
                }
                sanityChecksAndStatistics();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean decide() {
        boolean progress = false;

        for (int i = 0; i < landingQueue.size(); i++) {
            Plane p = landingQueue.get(i);
            if (p.isEmergency() && !p.emergencyAcknowledged) {
                p.emergencyAcknowledged = true;
                Logger.log("ATC: MAYDAY received from " + p.planeName()
                        + " (fuel shortage). Emergency priority: it lands before the waiting planes.");
                Logger.log("ATC: " + status());
                progress = true;
            }
        }
        String reason = denialReason();
        if (reason != null) {
            for (int i = 0; i < landingQueue.size(); i++) {
                Plane p = landingQueue.get(i);
                if (!reason.equals(p.lastDenial)) {
                    p.lastDenial = reason;
                    Logger.log("ATC: Landing Permission Denied for " + p.planeName() + ", "
                            + reason + ". Keep circling.");
                    progress = true;
                }
            }
        }

        if (!runwayBusy) {
            Plane emergency = firstEmergency();
            if (emergency != null && canLandNow()) {
                grantLanding(emergency);
                return true;
            }
            if (!takeoffQueue.isEmpty()) {
                grantTakeoff(takeoffQueue.get(0));
                return true;
            }
            if (!landingQueue.isEmpty() && canLandNow()) {
                grantLanding(landingQueue.get(0));
                return true;
            }
        }
        return progress;
    }

    private boolean canLandNow() {
        return !runwayBusy && groundCount < Config.MAX_ON_GROUND && freeGate() >= 0;
    }

    private String denialReason() {
        if (groundCount >= Config.MAX_ON_GROUND || freeGate() < 0) {
            return "Airport Full";
        }
        if (runwayBusy) {
            return "Runway Busy";
        }
        return null;
    }

    private int dockedGates() {
        int n = 0;
        for (int i = 0; i < Config.GATES; i++) {
            if (gateDocked[i]) {
                n++;
            }
        }
        return n;
    }

    private int freeGate() {
        for (int i = 0; i < Config.GATES; i++) {
            if (gateOwner[i] == null) {
                return i;
            }
        }
        return -1;
    }

    private Plane firstEmergency() {
        for (int i = 0; i < landingQueue.size(); i++) {
            if (landingQueue.get(i).isEmergency()) {
                return landingQueue.get(i);
            }
        }
        return null;
    }

    private void grantLanding(Plane p) {
        int g = freeGate();

        gateOwner[g] = p;
        p.assignedGate = g;
        groundCount++;
        if (groundCount > Config.MAX_ON_GROUND) {
            safetyViolations++;
        }
        if (groundCount > peakOnGround) {
            peakOnGround = groundCount;
        }
        runwayBusy = true;
        landingQueue.remove(p);

        long waited = System.currentTimeMillis() - p.requestTime;
        landings++;
        waitTotal += waited;
        if (waited > waitMax) {
            waitMax = waited;
        }
        if (waited < waitMin) {
            waitMin = waited;
        }

        p.landingGranted = true;
        String tag = p.isEmergency() ? " (EMERGENCY, priority over waiting aircraft)" : "";
        Logger.log("ATC: Landing Permission granted for " + p.planeName() + "." + tag);
        Logger.log("ATC: Gate-" + (g + 1) + " assigned for " + p.planeName() + ".");
        notifyAll();
    }

    private void grantTakeoff(Plane p) {
        takeoffQueue.remove(p);
        runwayBusy = true;
        p.takeoffGranted = true;
        Logger.log("ATC: Taking-off is granted for " + p.planeName() + ". Runway reserved for departure.");
        notifyAll();
    }

    private String status() {
        StringBuilder sb = new StringBuilder("Airport status: ");
        for (int i = 0; i < Config.GATES; i++) {
            sb.append("Gate-").append(i + 1).append(" = ");
            if (gateOwner[i] == null) {
                sb.append("empty");
            } else {
                sb.append(gateOwner[i].planeName()).append(gateDocked[i] ? " (docked)" : " (reserved)");
            }
            sb.append(" | ");
        }
        sb.append("on ground = ").append(groundCount).append("/").append(Config.MAX_ON_GROUND);
        sb.append(" | circling = ");
        if (landingQueue.isEmpty()) {
            sb.append("none");
        }
        for (int i = 0; i < landingQueue.size(); i++) {
            sb.append(i > 0 ? ", " : "").append(landingQueue.get(i).planeName());
        }
        return sb.toString();
    }

    private void sanityChecksAndStatistics() {
        long elapsed = System.currentTimeMillis() - simStart;

        boolean gatesEmpty = true;
        for (int i = 0; i < Config.GATES; i++) {
            if (gateOwner[i] != null || gateDocked[i]) {
                gatesEmpty = false;
            }
        }
        Logger.log("ATC: ================ END OF SIMULATION - SANITY CHECKS ================");
        Logger.log("ATC: Check 1 - all " + Config.GATES + " gates are empty ............ " + verdict(gatesEmpty));
        Logger.log("ATC: Check 2 - no aircraft left on the ground (" + groundCount + ") ..... " + verdict(groundCount == 0));
        Logger.log("ATC: Check 3 - runway is free .......................... " + verdict(!runwayBusy));
        Logger.log("ATC: Check 4 - landing and take-off queues are empty ... "
                + verdict(landingQueue.isEmpty() && takeoffQueue.isEmpty()));
        Logger.log("ATC: Check 5 - never more than " + Config.MAX_ON_GROUND
                + " aircraft on ground (peak " + peakOnGround + ") ... " + verdict(peakOnGround <= Config.MAX_ON_GROUND));
        Logger.log("ATC: Check 6 - no runway/gate misuse detected (" + safetyViolations + ") ..... " + verdict(safetyViolations == 0));
        Logger.log("ATC: Check 7 - every plane was served (" + departed + "/" + totalPlanes + ") ....... "
                + verdict(departed == totalPlanes));

        Logger.log("ATC: ======================== STATISTICS ========================");
        Logger.log("ATC: Planes served ........... " + departed + " of " + totalPlanes);
        Logger.log("ATC: Passengers disembarked .. " + passengersDisembarked);
        Logger.log("ATC: Passengers boarded ...... " + passengersBoarded);
        if (landings > 0) {
            Logger.log("ATC: Waiting time before landing clearance (circling time):");
            Logger.log(String.format(Locale.US, "ATC:    Maximum = %.2f s | Average = %.2f s | Minimum = %.2f s",
                    waitMax / 1000.0, (waitTotal / (double) landings) / 1000.0, waitMin / 1000.0));
        }
        Logger.log(String.format(Locale.US, "ATC: Total simulation time ... %.1f s", elapsed / 1000.0));
    }

    private static String verdict(boolean ok) {
        return ok ? "PASSED" : "FAILED";
    }
}
