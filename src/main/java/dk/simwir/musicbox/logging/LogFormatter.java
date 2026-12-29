package dk.simwir.musicbox.logging;

import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class LogFormatter {
    private static final ThreadLocal<String> correlationId = new ThreadLocal<>();

    public interface Scope extends AutoCloseable {
        @Override void close();
    }

    public static Scope open(String id) {
        correlationId.set(id);
        return correlationId::remove;
    }

    public static class TraceFormatter extends Formatter {
        @Override
        public String format(LogRecord r) {
            String id = correlationId.get();
            String line = String.format("%tF %<tT.%<tL %s [%s] [trace=%s] %s: %s%n",
                    r.getMillis(), r.getLevel(), Thread.currentThread().getName(),
                    id == null ? "-" : id, r.getLoggerName(), formatMessage(r));
            if (r.getThrown() != null) {
                var sw = new java.io.StringWriter();
                r.getThrown().printStackTrace(new java.io.PrintWriter(sw));
                line += sw;
            }
            return line;
        }
    }

    public static void install() {
        for (Handler h : Logger.getLogger("").getHandlers()) {
            h.setFormatter(new TraceFormatter());
        }
    }
}
