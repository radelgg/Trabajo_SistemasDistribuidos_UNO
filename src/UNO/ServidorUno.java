package UNO;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServidorUno {
    public static final int PUERTO = 5000;
    public static final int MIN_JUGADORES = 2;
    public static final int MAX_JUGADORES = 8;
    public static final long TIEMPO_ESPERA_SEGUNDOS = 60;

    private static final Object LOCK_SALAS = new Object();
    private static final List<SalaPartida> salas = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("Iniciando servidor UNO en puerto " + PUERTO + "...");
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket servidor = new ServerSocket(PUERTO)) {
            while (true) {
                Socket cliente = servidor.accept();
                System.out.println("Cliente conectado desde: " + cliente.getInetAddress());
                Runnable tarea =new AtenderCliente(cliente);
                pool.execute(tarea);
            }
        } catch (IOException e) {
            System.err.println("Error en el servidor: " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }

    private static SalaPartida obtenerOcrearSalaPara(int numJugadores) {
        synchronized (LOCK_SALAS) {
            for (SalaPartida sala : salas) {
                if (sala.getTamanoObjetivo() == numJugadores && sala.puedeAceptarJugador()) {
                    sala.reservarHueco();
                    return sala;
                }
            }

            SalaPartida nuevaSala = new SalaPartida(numJugadores);
            nuevaSala.reservarHueco();
            salas.add(nuevaSala);
            System.out.println("Creada nueva sala para " + numJugadores + " jugadores.");
            return nuevaSala;
        }
    }

    private static void limpiarSalaSiVacia(SalaPartida sala) {
        synchronized (LOCK_SALAS) {
            if (sala.estaVaciaYNoIniciada()) {
                salas.remove(sala);
            }
        }
    }

    private static class AtenderCliente implements Runnable {
        private final Socket socket;

        public AtenderCliente(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try (
                Socket socketCliente = this.socket;
                BufferedReader entrada = new BufferedReader(new InputStreamReader(socketCliente.getInputStream()));
                PrintWriter salida = new PrintWriter(socketCliente.getOutputStream(), true)
            ) {
                salida.println("BIENVENIDO|Conexion establecida con el servidor de UNO.");

                String mensaje;
                while ((mensaje = entrada.readLine()) != null) {
                    System.out.println("Cliente dice: " + mensaje);

                    if ("SALIR".equalsIgnoreCase(mensaje.trim())) {
                        salida.println("ADIOS|Desconectando del servidor...");
                        break;
                    }

                    if (!mensaje.startsWith("BUSCAR_PARTIDA|")) {
                        salida.println("ERROR|Comando no reconocido.");
                        continue;
                    }

                    procesarBusquedaPartida(mensaje, salida);
                }
            } catch (IOException e) {
                System.err.println("Cliente desconectado: " + e.getMessage());
            }
        }

        private void procesarBusquedaPartida(String mensaje, PrintWriter salida) {
            String[] partes = mensaje.split("\\|", 3);
            if (partes.length < 3) {
                salida.println("ERROR|Formato de busqueda incorrecto.");
                return;
            }

            String nombre = partes[1].trim();
            int numJugadores;
            try {
                numJugadores = Integer.parseInt(partes[2].trim());
            } catch (NumberFormatException e) {
                salida.println("ERROR|Numero de jugadores no valido.");
                return;
            }

            if (nombre.isEmpty() || nombre.contains("|")
                    || numJugadores < MIN_JUGADORES || numJugadores > MAX_JUGADORES) {
                salida.println("ERROR|Datos invalidos para buscar partida.");
                return;
            }

            SalaPartida sala = obtenerOcrearSalaPara(numJugadores);
            salida.println("ESPERANDO|Buscando sala y esperando jugadores...");
            boolean iniciada = sala.registrarYEsperarInicio(nombre, salida);

            if (iniciada) {
                salida.println("PARTIDA_LISTA|Se han conectado los " + numJugadores
                        + " jugadores. ¡Empieza la partida!");
            } else {
                sala.cancelarSiAbandonaAntesDeIniciar(nombre);
                limpiarSalaSiVacia(sala);
                salida.println("SIN_JUGADORES|Para una partida de " + numJugadores
                        + " jugadores no hay suficientes jugadores. Volviendo al menu principal...");
            }
        }
    }
}