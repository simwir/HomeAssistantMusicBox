package dk.simwir.musicbox.reader;

import java.util.concurrent.atomic.AtomicReference;

public class DataTransfer<T> {
    private final AtomicReference<T> data = new AtomicReference<>(null);

    public synchronized T get() throws InterruptedException {
        T value = data.getAndSet(null);
        while (value == null) {
            wait();
            value = data.getAndSet(null);
        }
        return value;
    }

    public synchronized void set(T value) {
        data.set(value);
        notifyAll();
    }
}
