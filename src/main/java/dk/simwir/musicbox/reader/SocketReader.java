package dk.simwir.musicbox.reader;

import dk.simwir.musicbox.exceptions.SocketReaderException;
import dk.simwir.musicbox.logging.LogFormatter;
import dk.simwir.musicbox.logging.LogUtil;
import dk.simwir.musicbox.logging.Packet;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SocketReader extends Thread implements IdReader, AutoCloseable {
    private final DataTransfer<Packet<Id>> dataTransfer = new DataTransfer<>();
    private final List<WeakReference<SocketConnection>> socketConnections = new ArrayList<>();
    private final int port;
    private boolean running;
    private final Monitor<Boolean> readyMonitor = new Monitor<>(Boolean.FALSE);
    private static final Logger logger = LogUtil.getLogger("reader.SocketReader");
    private int localPort = -1;
    private ServerSocket serverSocket;

    public SocketReader(int port) {
        this.port = port;
    }

    public int getLocalPort() {
        return localPort;
    }

    @Override
    public Packet<Id> read() throws InterruptedException {
        return dataTransfer.get();
    }

    @Override
    public void run() {
        running = true;
        try (ServerSocket localServerSocket = new ServerSocket(port)) {
            serverSocket = localServerSocket;
            localPort = localServerSocket.getLocalPort();
            logger.info(() -> String.format("Ready to accept connections on port %s", localPort));
            readyMonitor.set(Boolean.TRUE);
            while (running && !Thread.interrupted()) {
                Socket socket = localServerSocket.accept();
                logger.info(() -> String.format("Connection accepted from %s", socket.getInetAddress()));
                SocketConnection socketConnection = new SocketConnection(socket);
                socketConnections.add(new WeakReference<>(socketConnection));
                socketConnection.start();
            }
        } catch (SocketException e) {
            logger.log(Level.INFO, "SockerException, socket likely closed", e);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Unhandled IOException in SocketReader", e);
            Thread.currentThread().interrupt();
        } finally {
            readyMonitor.set(Boolean.FALSE);
            socketConnections.stream().map(Reference::get).filter(Objects::nonNull).forEach(SocketConnection::close);
            running = false;
        }
    }

    @Override
    public void close() throws IOException {
        running = false;
        serverSocket.close();
    }

    public void waitForReady() throws InterruptedException {
        logger.info("Waiting for SocketReader ready");
        readyMonitor.waitFor(Boolean.TRUE);
        logger.info("SocketReader ready");
    }

    private class SocketConnection extends Thread implements AutoCloseable{

        private final Socket socket;
        private boolean stopped = false;

        private SocketConnection(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (Socket localSocket = this.socket;
                 BufferedReader in = new BufferedReader(new InputStreamReader(localSocket.getInputStream()))) {
                logger.info(() -> String.format("Connection to %s, ready to read", localSocket.getInetAddress()));
                while (!stopped && !localSocket.isClosed() && !Thread.interrupted()) {
                    String input = in.readLine();
                    if (input == null) {
                        logger.info(() -> String.format("Peer %s closed socket. Closing reader", localSocket.getInetAddress()));
                        break;
                    }
                    Packet<Id> packet = new Packet<>(new Id(input));
                    try (var _ = LogFormatter.open(packet.correlationId())) {
                        logger.finer(() -> String.format("Read %s from socket %s", input, localSocket.getInetAddress()));
                        dataTransfer.set(packet);
                    }
                }
            } catch (IOException e) {
                throw new SocketReaderException(e);
            } finally {
                logger.info(() -> String.format("Connection to %s closed", socket.getInetAddress()));
                stopped = true;
            }
        }

        @Override
        public void close() {
            stopped = true;
            this.interrupt();
        }
    }
}
