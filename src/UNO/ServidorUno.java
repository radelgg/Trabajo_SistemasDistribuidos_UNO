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
    public static final long TIEMPO_TURNO_SEGUNDOS = 30;

    private static final Object LOCK_SALAS = new Object();
    private static final List<SalaPartida> salas = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("Iniciando servidor UNO en puerto " + PUERTO + "...");
        Cuentas.cargar();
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

    // Busca una sala con hueco (o la crea) y mete al jugador. Devuelve null si el nombre ya esta cogido
    private static SalaPartida entrarEnSala(String nombre, int numJugadores, PrintWriter salida) {
        synchronized (LOCK_SALAS) {
            for (SalaPartida sala : salas) {
                if (sala.getTamanoObjetivo() == numJugadores && sala.puedeAceptarJugador()) {
                    if (sala.tieneJugador(nombre)) {
                        return null;
                    }
                    sala.unirse(nombre, salida);
                    return sala;
                }
            }

            SalaPartida nuevaSala = new SalaPartida(numJugadores);
            nuevaSala.unirse(nombre, salida);
            salas.add(nuevaSala);
            System.out.println("Creada nueva sala para " + numJugadores + " jugadores.");
            return nuevaSala;
        }
    }
    
    // Quita de la lista las salas vacias y las de partidas terminadas
    private static void limpiarSala(SalaPartida sala) {
        synchronized (LOCK_SALAS) {
            if (sala.sePuedeBorrar()) {
                salas.remove(sala);
            }
        }
    }

    private static class AtenderCliente implements Runnable {
        private final Socket socket;
        private String nombre = null;
        private int idCuenta = -1; // -1 si es un invitado
        private SalaPartida sala = null;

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

                boolean conectado = true;
                while (conectado) {
                	String mensaje = entrada.readLine();

                    if (mensaje == null) {
                    	conectado = false;
                    }
                    else {
                    	System.out.println("Cliente dice: " + mensaje);
                        conectado = procesarMensaje(mensaje.trim(), salida);
                    }
                }
            } catch (IOException e) {
                System.err.println("Cliente desconectado: " + e.getMessage());
            }
            finally {
                abandonarPartida();
                cerrarSesion();
            }
        }
        
        // devuelve false cuando el cliente quiere desconectarse
        private boolean procesarMensaje(String mensaje, PrintWriter salida) {
            String[] partes = mensaje.split("\\|");
            switch (partes.length == 0 ? "" : partes[0].toUpperCase()) {
                case "SALIR":
                    salida.println("ADIOS|Desconectando del servidor...");
                    return false;
                case "ENTRAR":
                case "REGISTRAR":
                case "INVITADO":
                    iniciarSesion(partes, salida);
                    break;
                case "BUSCAR_PARTIDA":
                    buscarPartida(partes, salida);
                    break;
                case "PARTIDAS":
                    if (nombre == null) {
                        salida.println("ERROR|No has iniciado sesion.");
                    } else {
                        salida.println(Cuentas.getPartidas(nombre));
                    }
                    break;
                case "RANKING":
                    salida.println(Historial.getRanking());
                    break;
                case "ABANDONAR":
                    abandonarPartida();
                    salida.println("ABANDONADO|Has abandonado la partida.");
                    break;
                case "JUGAR":
                case "ROBAR":
                case "PASAR":
                case "ESTADO":
                    procesarJugada(partes, salida);
                    break;
                default:
                    salida.println("ERROR|Comando no reconocido.");
                    break;
            }
            return true;
        }
        
        private void iniciarSesion(String[] partes, PrintWriter salida) {
            if (estaJugando() || partes.length != 2 || partes[1].contains("#")) {
                salida.println("ERROR|No se ha podido iniciar sesion.");
                return;
            }

            cerrarSesion();
            
            if (partes[0].equals("INVITADO")) {
                nombre = partes[1];
            } else {
                int id;
                if (partes[0].equals("REGISTRAR")) {
                    id = Cuentas.crear(partes[1]);
                } else {
                    try {
                        id = Integer.parseInt(partes[1]);
                    } catch (NumberFormatException e) {
                        salida.println("ERROR|El id tiene que ser un numero.");
                        return;
                    }
                }
                if (Cuentas.getNombre(id) == null) {
                    salida.println("ERROR|No existe ninguna cuenta con ese id.");
                    return;
                }
                if (!Cuentas.conectar(id)) {
                    salida.println("ERROR|Esa cuenta ya se esta usando en otro cliente.");
                    return;
                }
                idCuenta = id;
                nombre = Cuentas.getNombre(id) + "#" + id; // por ejemplo Ana#3
                if (partes[0].equals("REGISTRAR")) {
                    salida.println("INFO|Tu id es " + id + ". Recuerdalo para la proxima vez.");
                }
            }
            salida.println("SESION|" + nombre);
        }
        
        private void cerrarSesion() {
            Cuentas.desconectar(idCuenta);
            idCuenta = -1;
            nombre = null;
        }
        
        private void buscarPartida(String[] partes, PrintWriter salida) {
        	if (estaJugando()) {
                salida.println("ERROR|Ya estas en una partida.");
                return;
            }
        	
        	if (nombre == null || partes.length != 2) {
                salida.println("ERROR|Formato de busqueda incorrecto.");
                return;
            }

            int numJugadores;
            try {
                numJugadores = Integer.parseInt(partes[1].trim());
            } catch (NumberFormatException e) {
                salida.println("ERROR|Numero de jugadores no valido.");
                return;
            }

            if (numJugadores < MIN_JUGADORES || numJugadores > MAX_JUGADORES) {
                salida.println("ERROR|Datos invalidos para buscar partida.");
                return;
            }

            sala = entrarEnSala(nombre, numJugadores, salida);
            if (sala == null) {
                salida.println("ERROR|Ya hay un jugador que se llama " + nombre + " en esa sala.");
                return;
            }

            if (!sala.esperarInicio(nombre)) {
                limpiarSala(sala);
                sala = null;
                salida.println("SIN_JUGADORES|Para una partida de " + numJugadores + " jugadores no hay suficientes jugadores. Volviendo al menu principal...");
            }
        }
        
        private void procesarJugada(String[] partes, PrintWriter salida) {
            if (!estaJugando()) {
                salida.println("ERROR|No estas en ninguna partida.");
                return;
            }

            switch (partes[0].toUpperCase()) {
                case "JUGAR":
                    jugarCarta(partes, salida);
                    break;
                case "ROBAR":
                    sala.robar(nombre);
                    break;
                case "PASAR":
                    sala.pasar(nombre);
                    break;
                default: // ESTADO
                    sala.enviarEstado(nombre);
                    break;
            }

            if (sala.estaTerminada()) {
                limpiarSala(sala);
            }
        }

        // JUGAR|indice   o   JUGAR|indice|COLOR
        private void jugarCarta(String[] partes, PrintWriter salida) {
            if (partes.length < 2) {
                salida.println("ERROR|Falta el numero de la carta.");
                return;
            }
            int indice;
            try {
                indice = Integer.parseInt(partes[1].trim());
            } catch (NumberFormatException e) {
                salida.println("ERROR|El numero de la carta no es valido.");
                return;
            }

            Color color = null;
            if (partes.length >= 3) {
                try {
                    color = Color.valueOf(partes[2].trim().toUpperCase());
                } catch (IllegalArgumentException e) {
                    salida.println("ERROR|Color no valido. Usa ROJO, AZUL, VERDE o AMARILLO.");
                    return;
                }
            }
            sala.jugar(nombre, indice, color);
        }
        
        private void abandonarPartida() {
            if (estaJugando()) {
                sala.abandonar(nombre);
                limpiarSala(sala);
            }
            sala = null;
        }

        private boolean estaJugando() {
            return sala != null && !sala.estaTerminada();
        }
    }
}