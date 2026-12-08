package UNO;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Cuentas de los jugadores
public class Cuentas {
    private static final File CARPETA = new File("cuentas");
    private static final Map<Integer, String> cuentas = new ConcurrentHashMap<>(); // id -> nombre
    private static final Set<Integer> conectadas = new HashSet<>(); // ids de los usuarios que están conectados
    private static int ultimoId = 0;

    // Lee los ficheros que ya existen. Se llama una vez, al arrancar el servidor
    public static synchronized void cargar() {
        CARPETA.mkdir();
        File[] ficheros = CARPETA.listFiles();
        if (ficheros == null) {
            System.err.println("No se puede leer la carpeta de cuentas.");
            return;
        }
        for (File f : ficheros) {
            try (BufferedReader br = new BufferedReader(new FileReader(f))) {
                int id = Integer.parseInt(br.readLine());
                String nombre = br.readLine();
                if (nombre != null) {
                    cuentas.put(id, nombre);
                    ultimoId = Math.max(ultimoId, id);
                }
            } catch (IOException | NumberFormatException e) {
                System.err.println("Fichero de cuenta incorrecto: " + f.getName());
            }
        }
        System.out.println("Cuentas cargadas: " + cuentas.size());
    }

    // Crea una cuenta y devuelve su id, o -1 si falla.
    // synchronized: si dos clientes se registran a la vez no se les da el mismo id
    public static synchronized int crear(String nombre) {
        int id = ultimoId + 1;
        try (PrintWriter pw = new PrintWriter(new FileWriter(getFichero(id)))) {
            pw.println(id);
            pw.println(nombre);
        } catch (IOException e) {
            e.printStackTrace();
            return -1;
        }
        ultimoId = id;
        cuentas.put(id, nombre);
        return id;
    }

    // Devuelve null si no existe ninguna cuenta con ese id
    public static String getNombre(int id) {
        return cuentas.get(id);
    }

    // Devuelve false si la cuenta ya se está usando en otro cliente
    public static synchronized boolean conectar(int id) {
        return conectadas.add(id);
    }

    public static synchronized void desconectar(int id) {
        conectadas.remove(id);
    }
    
    // Añade una linea al fichero del jugador: fecha, resultado, numero de jugadores
    public static synchronized void anotarPartida(String nombre, String resultado, int numJugadores) {
        int id = getId(nombre);
        if (id == -1) {
            return; // los invitados no tienen fichero
        }
        String fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        try (PrintWriter pw = new PrintWriter(new FileWriter(getFichero(id), true))) {
            pw.println(fecha + ", " + resultado + ", " + numJugadores + " jugadores");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Devuelve el mensaje para el cliente
    public static synchronized String getPartidas(String nombre) {
        int id = getId(nombre);
        if (id == -1) {
            return "ERROR|Los invitados no guardan sus partidas.";
        }
        String mensaje = "PARTIDAS";
        try (BufferedReader br = new BufferedReader(new FileReader(getFichero(id)))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                mensaje += "|" + linea;
            }
        } catch (IOException e) {
            e.printStackTrace();
            return "ERROR|No se han podido leer tus partidas.";
        }
        return mensaje;
    }

    // Saca el id del nombre (Ana#3 -> 3). Devuelve -1 si es un invitado
    private static int getId(String nombre) {
        if (!nombre.contains("#")) {
            return -1;
        }
        return Integer.parseInt(nombre.split("#")[1]);
    }
    
    private static File getFichero(int id) {
        return new File(CARPETA, id + ".txt");
    }
}