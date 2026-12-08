package UNO;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Cuentas de los jugadores
public class Cuentas {
    private static final File CARPETA = new File("cuentas");
    private static final Map<Integer, String> cuentas = new ConcurrentHashMap<>(); // id -> nombre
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

    private static File getFichero(int id) {
        return new File(CARPETA, id + ".txt");
    }
}