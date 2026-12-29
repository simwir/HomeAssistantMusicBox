package dk.simwir.musicbox;

import dk.simwir.musicbox.action.Action;
import dk.simwir.musicbox.logging.LogFormatter;
import dk.simwir.musicbox.logging.LogUtil;
import dk.simwir.musicbox.logging.Packet;
import dk.simwir.musicbox.reader.IdReader;
import dk.simwir.musicbox.action.ActionService;
import dk.simwir.musicbox.playback.PlaybackService;
import dk.simwir.musicbox.reader.Id;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MusicBox implements Runnable {

    private final IdReader idReader;
    private final ActionService actionService;
    private final PlaybackService playbackService;

    private Exception uncaughtException;

    private static final Logger logger = LogUtil.getLogger(".MusicBox");

    public MusicBox(IdReader idReader, ActionService actionService, PlaybackService playbackService) {
        this.idReader = idReader;
        this.actionService = actionService;
        this.playbackService = playbackService;
    }

    @Override
    public void run() {
        logger.info("Music box started");
        while (!Thread.interrupted()) {
            try {
                Packet<Id> id = idReader.read();
                try (var _ = LogFormatter.open(id.correlationId())) {
                    Optional<Action> action = actionService.getAction(id.payload());
                    if (action.isEmpty()) continue;
                    playbackService.execute(action.get());
                }
            } catch (InterruptedException e) {
                logger.log(Level.SEVERE, e, () -> "Thread interrupted.");
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                uncaughtException = e;
                logger.log(Level.SEVERE, e, () -> "Unhandled exception in MusicBox. Terminating thread.");
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public Exception getUncaughtException() {
        return uncaughtException;
    }
}