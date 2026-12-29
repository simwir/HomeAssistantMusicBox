package dk.simwir.musicbox.reader;

import dk.simwir.musicbox.logging.Packet;

public interface IdReader {
    Packet<Id> read() throws InterruptedException;
}
