package dk.simwir.musicbox.reader;

import dk.simwir.musicbox.logging.LogFormatter;
import dk.simwir.musicbox.logging.LogUtil;
import dk.simwir.musicbox.logging.Packet;

import java.util.Scanner;
import java.util.logging.Logger;

public class StandardReader implements IdReader {

    private final Scanner scanner = new Scanner(System.in);
    private static final Logger logger = LogUtil.getLogger("reader.StandardReader");

    @Override
    public Packet<Id> read() {
        logger.entering("StandardReader", "read");
        System.out.print("Input>");
        String input = scanner.nextLine();
        Packet<Id> packet = new Packet<>(new Id(input));
        try (var _ = LogFormatter.open(packet.correlationId())) {
            logger.info(() -> String.format("Input: %s", input));
            return packet;
        }
    }
}
