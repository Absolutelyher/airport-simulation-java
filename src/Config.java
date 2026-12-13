import java.util.Random;

public final class Config {
    private Config() { }

    public static final int TOTAL_PLANES   = 6;
    public static final int MAX_ON_GROUND  = 3;
    public static final int GATES          = 3;
    public static final int MAX_PASSENGERS = 50;

    public static final int LAND_MS            = 1000;
    public static final int COAST_TO_GATE_MS   = 1000;
    public static final int DOCK_MS            = 500;
    public static final int UNDOCK_MS          = 500;
    public static final int COAST_TO_RUNWAY_MS = 1000;
    public static final int TAKEOFF_MS         = 1000;

    public static final int SERVICE_MIN_MS = 1500;
    public static final int SERVICE_MAX_MS = 2500;

    public static final long CONGESTION_TIMEOUT_MS = 20000;

    public static int serviceTime(Random rand) {
        return SERVICE_MIN_MS + rand.nextInt(SERVICE_MAX_MS - SERVICE_MIN_MS + 1);
    }
}
