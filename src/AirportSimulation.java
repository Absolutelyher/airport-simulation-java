public class AirportSimulation {
    public static void main(String[] args) throws InterruptedException {
        Thread.currentThread().setName("Thread-Main");
        long seed = (args.length > 0) ? Long.parseLong(args[0]) : System.nanoTime() % 100000;
        long start = System.currentTimeMillis();
        Logger.log("Main: Asia Pacific Airport simulation starting (seed = " + seed + ").");

        ATC atc = new ATC(Config.TOTAL_PLANES);
        RefuelTruck truck = new RefuelTruck(seed);
        FlightSchedule schedule = new FlightSchedule(Config.TOTAL_PLANES, atc, truck, seed);

        atc.start();
        truck.start();
        schedule.start();

        schedule.join();
        atc.join();
        for (Thread t : schedule.startedThreads()) {
            t.join();
        }
        truck.shutdown();
        truck.join();

        double seconds = (System.currentTimeMillis() - start) / 1000.0;
        Logger.log(String.format(java.util.Locale.US,
                "Main: All threads finished. Total run time = %.1f s (limit 60 s).", seconds));
    }
}
