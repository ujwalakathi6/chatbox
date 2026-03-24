import java.io.*;
import java.net.*;
import java.util.*;

public class Server {
    private static final List<PrintWriter> clients = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        int startPort = 5000;
        ServerSocket serverSocket = null;
        // try a small range of ports if the default is in use
        for (int p = startPort; p < startPort + 11; p++) {
            try {
                serverSocket = new ServerSocket();
                serverSocket.setReuseAddress(true);
                serverSocket.bind(new InetSocketAddress(p));
                System.out.println("Server started. Waiting for clients on port " + p + "...");
                break;
            } catch (BindException be) {
                System.err.println("Port " + p + " is already in use; trying next port...");
            } catch (IOException ioe) {
                ioe.printStackTrace();
            }
        }

        if (serverSocket == null) {
            System.err.println("No available ports in range " + startPort + "-" + (startPort + 10) + ". Exiting.");
            return;
        }

        // Start a console thread so server operator can broadcast messages
        Thread consoleThread = new Thread(() -> {
            try (BufferedReader console = new BufferedReader(new InputStreamReader(System.in))) {
                String line;
                while ((line = console.readLine()) != null) {
                    broadcast("Server: " + line);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }, "ConsoleBroadcaster");
        consoleThread.setDaemon(true);
        consoleThread.start();

        // Accept loop
        while (true) {
            try {
                Socket socket = serverSocket.accept();
                System.out.println("Client connected: " + socket.getRemoteSocketAddress());
                PrintWriter output = new PrintWriter(socket.getOutputStream(), true);
                clients.add(output);
                Thread t = new Thread(new ClientHandler(socket, output));
                t.start();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private static void broadcast(String msg) {
        synchronized (clients) {
            Iterator<PrintWriter> it = clients.iterator();
            while (it.hasNext()) {
                PrintWriter pw = it.next();
                pw.println(msg);
            }
        }
    }

    private static class ClientHandler implements Runnable {
        private final Socket socket;
        private final PrintWriter output;

        ClientHandler(Socket socket, PrintWriter output) {
            this.socket = socket;
            this.output = output;
        }

        @Override
        public void run() {
            try (BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
                String message;
                while ((message = input.readLine()) != null) {
                    System.out.println("Client " + socket.getRemoteSocketAddress() + ": " + message);
                    broadcast("Client " + socket.getRemoteSocketAddress() + ": " + message);
                }
            } catch (IOException e) {
                // client disconnected or error
            } finally {
                clients.remove(output);
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
                System.out.println("Client disconnected: " + socket.getRemoteSocketAddress());
            }
        }
    }
}