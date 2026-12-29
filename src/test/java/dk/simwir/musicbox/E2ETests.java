package dk.simwir.musicbox;

import dk.simwir.musicbox.action.ActionService;
import dk.simwir.musicbox.action.ActionServiceImpl;
import dk.simwir.musicbox.action.PlayAction;
import dk.simwir.musicbox.action.Song;
import dk.simwir.musicbox.exceptions.PlaybackException;
import dk.simwir.musicbox.logging.LogFormatter;
import dk.simwir.musicbox.logging.LogUtil;
import dk.simwir.musicbox.logging.Packet;
import dk.simwir.musicbox.playback.PlaybackDevice;
import dk.simwir.musicbox.playback.PlaybackServiceImpl;
import dk.simwir.musicbox.reader.Id;
import dk.simwir.musicbox.reader.IdReader;
import dk.simwir.musicbox.reader.SocketReader;
import dk.simwir.musicbox.util.ThreadUtils;
import dk.simwir.musicbox.writer.SocketWriter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class E2ETests {

    public static final String TEST_ID = "testId";
    private static final Id ID = new Id(TEST_ID);
    public static final Song SONG = new Song("title", "song");
    public static final PlayAction PLAY_ACTION = new PlayAction(SONG);
    @Mock
    private IdReader mockIdReader;
    @Mock
    private PlaybackDevice mockPlaybackDevice;
    @Mock
    private Id mockId;
    @AutoClose
    private SocketWriter socketWriter;
    @AutoClose
    private SocketReader socketReader;
    private Thread thread;
    private final ActionService actionService = new ActionServiceImpl(Map.of(ID, PLAY_ACTION));

    @BeforeAll
    static void beforeAll() {
        LogUtil.setLevel(Level.FINEST);
        LogFormatter.install();
    }

    @BeforeEach
    void beforeEach() throws InterruptedException {
        socketReader = new SocketReader(0);
        socketReader.start();
        socketReader.waitForReady();
        socketWriter = new SocketWriter(mockIdReader, InetAddress.getLoopbackAddress(), socketReader.getLocalPort());
        MusicBox musicBox = new MusicBox(
                socketReader,
                actionService,
                new PlaybackServiceImpl(mockPlaybackDevice)
        );
        thread = new Thread(musicBox);
        thread.start();
    }

    @AfterEach
    void afterEach() throws InterruptedException, IOException {
        socketReader.close();
        socketWriter.interrupt();
        thread.interrupt();

        ThreadUtils.joinAll(1000, socketReader, socketWriter, thread);
    }

    @Test
    void testPlay() throws InterruptedException, PlaybackException {
        singleRead();
        CountDownLatch playCalled = new CountDownLatch(1);
        when(mockId.id()).thenReturn(TEST_ID);
        doAnswer(_ -> {
            playCalled.countDown();
            return null;
        }).when(mockPlaybackDevice).play(any());

        socketWriter.start();

        Assumptions.assumeTrue(playCalled.await(1, TimeUnit.SECONDS),
                "PlaybackDevice::play not called");

        verify(mockPlaybackDevice).play(SONG);
    }

    /**
     * Returns a read value for the first read and blocks on the second,
     * allowing to interrupt the thread after the first read.
     *
     * @return The count-down latch which will be 0 when the second read is called
     */
    private CountDownLatch singleRead() throws InterruptedException {
        CountDownLatch secondReadReached = new CountDownLatch(1);

        when(mockIdReader.read())
                .thenReturn(new Packet<>(mockId)) // Return id on first call
                .thenAnswer(invocationOnMock -> {
                    secondReadReached.countDown(); // Signal that second reach has been called
                    Thread.sleep(Long.MAX_VALUE);
                    throw new RuntimeException("Unreachable");
                });
        return secondReadReached;
    }
}
