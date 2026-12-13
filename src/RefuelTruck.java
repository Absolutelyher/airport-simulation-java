import java.util.ArrayList;
import java.util.Random;

public class RefuelTruck extends Thread {
    private final ArrayList<Plane> queue = new ArrayList<Plane>();
    private Plane current = null;
    private boolean shutdown = false;
    private final Random rand;

    public RefuelTruck(long seed) {
        super("Thread-RefuelTruck");
        this.rand = new Random(seed ^ 0x5DEECE66DL);
    }

    public synchronized void requestRefuel(Plane p) {
        boolean busy = (current != null) || !queue.isEmpty();
        queue.add(p);
        if (busy) {
            Logger.log(p.planeName() + ": The only refuelling truck is busy - waiting for my turn.");
        }
        notifyAll();
    }

    public synchronized void shutdown() {
        shutdown = true;
        notifyAll();
    }

    @Override
    public void run() {
        try {
            while (true) {
                Plane p;
                synchronized (this) {
                    while (queue.isEmpty() && !shutdown) {
                        wait();
                    }
                    if (queue.isEmpty()) {
                        break;
                    }
                    p = queue.remove(0);
                    current = p;
                }

                Logger.log("RefuelTruck: Refuelling " + p.planeName() + " at Gate-" + p.gateNumber() + ".");
                Thread.sleep(Config.serviceTime(rand));
                Logger.log("RefuelTruck: Finished refuelling " + p.planeName() + ". Truck is free again.");
                synchronized (this) {
                    current = null;
                }
                p.signal(Plane.Stage.REFUELLED);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
