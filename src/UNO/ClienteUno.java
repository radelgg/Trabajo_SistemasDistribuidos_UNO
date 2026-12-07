package UNO;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class ClienteUno {
    public static final String HOST = "localhost";
    public static final int PUERTO = 5000;

    public static void main(String[] args) {
        try (
            Socket socket = new Socket(HOST, PUERTO);
            BufferedReader in =new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out=new PrintWriter(socket.getOutputStream(), true);
            Scanner scanner = new Scanner(System.in)
        ) {
            String bienvenida =in.readLine();
            if (bienvenida !=null) {
                System.out.println(bienvenida);
            }

            String nombreJugador= pedirNombre(scanner);
            boolean ejecutando = true;
            while (ejecutando) {
                mostrarMenuPrincipal();
                String opcion =scanner.nextLine().trim();

                switch (opcion) {
                    case "1":
                        int numJugadores = pedirNumeroJugadores(scanner);
                        out.println("BUSCAR_PARTIDA|" +nombreJugador +"|"+numJugadores);
                        boolean conexionActiva = esperarResultadoSala(in);
                        if (!conexionActiva) {
                            System.out.println("Hubo un problema. Intentalo de nuevo.");
                            ejecutando = false;
                        }
                        break;

                    case "2":
                        out.println("SALIR");
                        String despedida = in.readLine();
                        if (despedida != null) {
                            System.out.println(despedida);
                        }
                        ejecutando=false;
                        break;
                    default:
                        System.out.println("Opcion no valida. Elige 1 o 2.");
                        break;
                }
            }
        } catch (IOException e) {
            System.err.println("No se pudo conectar con el servidor: " +e.getMessage());
        }
    }

    private static boolean esperarResultadoSala(BufferedReader entrada) throws IOException {
        while(true){
            String linea = entrada.readLine();
            if (linea==null) {
                return false;
            }

            if(linea.startsWith("ESPERANDO|")) {
                System.out.println("Buscando Sala. Esperando a jugadores...");
            } else if(linea.startsWith("PARTIDA_LISTA|")){
                System.out.println("\n" + "¡TODO LISTO! Empecemos la partida.");
                return true;
            } else if (linea.startsWith("SIN_JUGADORES|")){
                System.out.println("\n" + "No se encuentran jugadores suficientes.");
                return true;
            } else if (linea.startsWith("ERROR|")) {
                System.out.println("\nError del servidor.");
                return true;
            }
        }
    }

    private static void mostrarMenuPrincipal() {
        System.out.println("\n=== MENU PRINCIPAL UNO ===");
        System.out.println("1. Jugar partida");
        System.out.println("2. Salir");
        System.out.print("Elige una opcion: ");
    }

    private static String pedirNombre(Scanner scanner) {
        while(true){
            System.out.print("\nIntroduce tu nombre: ");
            String nombre = scanner.nextLine().trim();
            if (!nombre.isEmpty() && !nombre.contains("|")){
                return nombre;
            }
            System.out.println("Nombre no valido. No puede estar vacio ni contener '|'.");
        }
    }

    private static int pedirNumeroJugadores(Scanner scanner) {
        while (true) {
            System.out.print("¿Con cuantos jugadores quieres jugar? (" + ServidorUno.MIN_JUGADORES
                    +" a "+ServidorUno.MAX_JUGADORES + "): ");
            String texto = scanner.nextLine().trim();

            try {
                int num= Integer.parseInt(texto);
                if (num>=ServidorUno.MIN_JUGADORES && num <= ServidorUno.MAX_JUGADORES) {
                    return num;
                }
            } catch (NumberFormatException e) {
            	System.out.println("'" + texto + "' no es un numero.");
                // Se vuelve a pedir el numero
            }
            System.out.println("Numero no valido. Introduce un valor entre "
                    + ServidorUno.MIN_JUGADORES + " y " + ServidorUno.MAX_JUGADORES + ".");
        }
    }

    
}