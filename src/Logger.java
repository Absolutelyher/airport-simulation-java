import java.util.Locale;

public final class Logger {
    private static final long START = System.currentTimeMillis();

    private Logger() { }

    public static synchronized void log(String message) {
        double seconds = (System.currentTimeMillis() - START) / 1000.0;
        System.out.println(String.format(Locale.US, "[%6.2fs] %-22s : %s",
                seconds, Thread.currentThread().getName(), message));
    }
}
