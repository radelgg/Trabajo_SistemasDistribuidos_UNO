package UNO;
import java.io.BufferedReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class ClienteUno {
    public static final String HOST = "localhost";
    public static final int PUERTO = 5000;
    
    private enum Fase {
        MENU, ESPERANDO, JUGANDO, DESCONECTADO
    }

    public static void main(String[] args) {
    	String host = (args.length > 0) ? args[0] : HOST; // para jugar desde otro ordenador
    	
        try (
            Socket socket = new Socket(host, PUERTO);
            BufferedReader in =new BufferedReader(new InputStreamReader(socket.getInputStream()));
            PrintWriter out=new PrintWriter(socket.getOutputStream(), true);
            Scanner scanner = new Scanner(System.in)
        ) {
        	EstadoCliente estado = new EstadoCliente();
            Thread lector = new Thread(new LectorServidor(in, estado));
            lector.setDaemon(true);
            lector.start();

            estado.esperarRespuesta(); // espera el mensaje de bienvenida
            iniciarSesion(scanner, out, estado);
            
            while (estado.getFase() != Fase.DESCONECTADO) {
                mostrarMenuPrincipal();
                String opcion =scanner.nextLine().trim();

                switch (opcion) {
                    case "1":
                        int numJugadores = pedirNumeroJugadores(scanner);
                        estado.setFase(Fase.ESPERANDO);
                        out.println("BUSCAR_PARTIDA|" + numJugadores);
                        estado.esperarRespuesta();
                        if (estado.getFase() == Fase.JUGANDO) {
                        	jugarPartida(scanner, out, estado);
                        }
                        break;
                        
                    case "2":
                    	estado.setFase(Fase.ESPERANDO);
                    	out.println("SALIR");
                    	estado.esperarRespuesta();
                        break;
                        
                    case "3":
                    	iniciarSesion(scanner, out, estado);
                        break;
                        
                    case "4":
                        estado.setFase(Fase.ESPERANDO);
                        out.println("RANKING");
                        estado.esperarRespuesta();
                        break;
                        
                    case "5":
                        estado.setFase(Fase.ESPERANDO);
                        out.println("PARTIDAS");
                        estado.esperarRespuesta();
                        break;
                        
                    case "6":
                        mostrarAyuda();
                        break;
                        
                    default:
                        System.out.println("Opcion no valida. Elige un numero del 1 al 6.");
                        break;
                }
            }
        } catch (IOException e) {
            System.err.println("No se pudo conectar con el servidor: " + e.getMessage());
        }
    }

    private static void jugarPartida(Scanner scanner, PrintWriter out, EstadoCliente estado) {
        while (true) {
            String linea = scanner.nextLine().trim();
            if (estado.getFase() != Fase.JUGANDO) {
                return;
            }
            if (linea.equalsIgnoreCase("ABANDONAR")) {
                estado.setFase(Fase.ESPERANDO);
                out.println("ABANDONAR");
                estado.esperarRespuesta();
                return;
            }
            if (!linea.isEmpty()) {
                enviarComando(linea.toUpperCase().split("\\s+"), out);
            }
        }
    }

    private static void enviarComando(String[] palabras, PrintWriter out) {
        switch (palabras[0]) {
            case "JUGAR":
                if (palabras.length < 2) {
                    System.out.println("Escribe el numero de la carta. Por ejemplo: JUGAR 3");
                    return;
                }
                try {
                    // Al usuario se le muestran las cartas desde el 1, el servidor las cuenta desde el 0
                    int indice = Integer.parseInt(palabras[1]) - 1;
                    out.println("JUGAR|" + indice + (palabras.length > 2 ? "|" + palabras[2] : ""));
                } catch (NumberFormatException e) {
                    System.out.println("'" + palabras[1] + "' no es un numero de carta.");
                }
                break;
            case "ROBAR":
            case "PASAR":
            case "ESTADO":
                out.println(palabras[0]);
                break;
            case "AYUDA":
                mostrarAyuda();
                break;
            default:
                System.out.println("Comandosno valido. Escribe AYUDA para ver como se juega.");
                break;
        }
    }

    private static void mostrarAyuda() {
        System.out.println("\n=== COMO SE JUEGA ===");
        System.out.println("Gana el primero que se queda sin cartas. Empiezas con 7.");
        System.out.println("En tu turno echa una carta que coincida con la de la mesa en color, numero o simbolo.");
        System.out.println("Si no puedes, roba una. Si la robada tampoco te sirve, pasa.");
        System.out.println("Tienes " + ServidorUno.TIEMPO_TURNO_SEGUNDOS + " segundos. Si se acaban, automaticamente robas y pasas.");

        System.out.println("\nQUE ESCRIBIR:");
        System.out.println("  JUGAR 3        echa tu carta numero 3");
        System.out.println("  JUGAR 3 ROJO   para cartas especiales (solo con COMODIN y MAS_CUATRO) hay que eligir color");
        System.out.println("  ROBAR          roba una carta (solo una por turno, esa carta se puede jugar)");
        System.out.println("  PASAR          pasa el turno (antes tienes que haber robado)");
        System.out.println("  ESTADO         vuelve a mostrar la mesa y tus cartas");
        System.out.println("  ABANDONAR      sales de la partida");
        System.out.println("  AYUDA          muestra esta guia de como jugar");

        System.out.println("\nCARTAS ESPECIALES:");
        System.out.println("  SALTO          el siguiente pierde su turno");
        System.out.println("  REVERSA        cambia el sentido (si sois 2, vuelves a jugar tu)");
        System.out.println("  MAS_DOS        el siguiente roba 2 y pierde su turno");
        System.out.println("  COMODIN        se puede echar siempre y eliges color");
        System.out.println("  MAS_CUATRO     se puede echar siempre y eliges color. El siguiente roba 4 y pierde su turno");
    }
    
    private static void mostrarMenuPrincipal() {
        System.out.println("\n=== MENU PRINCIPAL UNO ===");
        System.out.println("1. Jugar partida");
        System.out.println("2. Salir");
        System.out.println("3. Cambiar de usuario");
        System.out.println("4. Ver ranking");
        System.out.println("5. Mis partidas");
        System.out.println("6. Como se juega");
        System.out.print("Elige una opcion: ");
    }

    // pregunta hasta que el servidor acepte al usuario
    private static void iniciarSesion(Scanner scanner, PrintWriter out, EstadoCliente estado) {
        estado.setNombre("");
        while (estado.getNombre().isEmpty() && estado.getFase() != Fase.DESCONECTADO) {
            System.out.println("\n=== BIENVENIDO A UNO ===");
            System.out.println("1. Ya tengo cuenta");
            System.out.println("2. Crear cuenta");
            System.out.println("3. Entrar como invitado");
            System.out.print("Elige una opcion: ");
            String opcion = scanner.nextLine().trim();

            String mensaje = null;
            switch (opcion) {
                case "1":
                    System.out.print("Escribe tu id: ");
                    mensaje = "ENTRAR|" + scanner.nextLine().trim();
                    break;
                case "2":
                    mensaje = "REGISTRAR|" + pedirNombre(scanner);
                    break;
                case "3":
                    mensaje = "INVITADO|" + pedirNombre(scanner);
                    break;
                default:
                    System.out.println("Opcion no valida. Elige 1, 2 o 3.");
                    break;
            }

            if (mensaje != null) {
                estado.setFase(Fase.ESPERANDO);
                out.println(mensaje);
                estado.esperarRespuesta();
            }
        }
    }
    
    private static String pedirNombre(Scanner scanner) {
        while(true){
            System.out.print("\nIntroduce tu nombre: ");
            String nombre = scanner.nextLine().trim();
            if (!nombre.isEmpty() && !nombre.contains("|") && !nombre.contains("#")){
                return nombre;
            }
            System.out.println("Nombre no valido. No puede estar vacio ni contener '|' o '#'.");
        }
    }

    private static int pedirNumeroJugadores(Scanner scanner) {
        while (true) {
            System.out.print("¿Con cuantos jugadores quieres jugar? (" + ServidorUno.MIN_JUGADORES + " a " + ServidorUno.MAX_JUGADORES + "): ");
            String texto = scanner.nextLine().trim();

            try {
                int num= Integer.parseInt(texto);
                if (num>=ServidorUno.MIN_JUGADORES && num <= ServidorUno.MAX_JUGADORES) {
                    return num;
                }
            } catch (NumberFormatException e) {
            	System.out.println("'" + texto + "' no es un numero.");
            }
            System.out.println("Numero no valido. Introduce un valor entre " + ServidorUno.MIN_JUGADORES + " y " + ServidorUno.MAX_JUGADORES + ".");
        }
    }
    
    
    // Datos compartidos:
    
    private static class EstadoCliente {
        private Fase fase = Fase.ESPERANDO;
        private String nombre = "";

        public synchronized Fase getFase() {
            return fase;
        }

        public synchronized void setFase(Fase nueva) {
        	if (fase != Fase.DESCONECTADO) {
        		fase = nueva;
        	}
            notifyAll();
        }

        public synchronized String getNombre() {
            return nombre;
        }

        public synchronized void setNombre(String nombre) {
            this.nombre = nombre;
        }

        // bloquea al hilo principal hasta que el lector reciba la respuesta del servidor
        public synchronized void esperarRespuesta() {
            while (fase == Fase.ESPERANDO) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    fase = Fase.DESCONECTADO;
                }
            }
        }
    }
    

    // Lee del servidor:

    private static class LectorServidor implements Runnable {
        private final BufferedReader in;
        private final EstadoCliente estado;

        public LectorServidor(BufferedReader in, EstadoCliente estado) {
            this.in = in;
            this.estado = estado;
        }

        @Override
        public void run() {
            try {
                String linea;
                while ((linea = in.readLine()) != null) {
                    procesarMensaje(linea);
                }
            } catch (IOException e) {
            	if (estado.getFase() != Fase.DESCONECTADO) {
            	    System.out.println("\nError de conexion: " + e.getMessage());
            	}
            }
            if (estado.getFase() != Fase.DESCONECTADO) {
                System.out.println("\nSe ha perdido la conexion con el servidor. Pulsa Enter para salir.");
                estado.setFase(Fase.DESCONECTADO);
            }
        }

        private void procesarMensaje(String linea) {
            String[] partes = linea.split("\\|", 2); // tipo | resto
            String texto = (partes.length > 1) ? partes[1] : "";

            switch (partes[0]) {
                case "BIENVENIDO":
                    System.out.println(texto);
                    estado.setFase(Fase.MENU);
                    break;
                case "SESION":
                    System.out.println("Has entrado como " + texto);
                    estado.setNombre(texto);
                    estado.setFase(Fase.MENU);
                    break;
                case "ESPERANDO":
                    System.out.println(texto);
                    break;
                case "PARTIDA_LISTA":
                    System.out.println("\n¡TODO LISTO! " + texto + " Empieza la partida.");
                    estado.setFase(Fase.JUGANDO);
                    break;
                case "ABANDONADO":
                case "SIN_JUGADORES":
                    System.out.println("\n" + texto);
                    estado.setFase(Fase.MENU);
                    break;
                case "ESTADO":
                    mostrarEstado(linea.split("\\|"));
                    break;
                case "INFO":
                    System.out.println("* " + texto);
                    break;
                case "ERROR":
                    System.out.println("! " + texto);
                    if (estado.getFase() == Fase.ESPERANDO) {
                        estado.setFase(Fase.MENU);
                    }
                    break;
                case "PARTIDAS":
                    mostrarPartidas(linea.split("\\|"));
                    estado.setFase(Fase.MENU);
                    break;
                case "RANKING":
                    mostrarRanking(linea.split("\\|"));
                    estado.setFase(Fase.MENU);
                    break;
                case "FIN":
                    if (texto.equals(estado.getNombre())) {
                        System.out.println("\n*** ¡HAS GANADO LA PARTIDA! ***");
                    } else {
                        System.out.println("\n*** Ha ganado " + texto + " ***");
                    }
                    System.out.println("Pulsa Enter para volver al menu.");
                    estado.setFase(Fase.MENU);
                    break;
                case "ADIOS":
                    System.out.println(texto);
                    estado.setFase(Fase.DESCONECTADO);
                    break;
                default:
                    System.out.println(linea);
                    break;
            }
        }

     
        private void mostrarPartidas(String[] p) {
            System.out.println("\n=== PARTIDAS DE " + p[2] + " ===");
            if (p.length == 3) {
                System.out.println("Todavia no has jugado ninguna.");
            }
            String fichero = "mis_partidas_" + p[1] + ".txt";
            try (PrintWriter pw = new PrintWriter(new FileWriter(fichero))) {
                for (int i = 3; i < p.length; i++) {
                    System.out.println(p[i]);
                    pw.println(p[i]);
                }
                System.out.println("Guardado en " + fichero);
            } catch (IOException e) {
                System.out.println("! No se ha podido guardar el fichero: " + e.getMessage());
            }
        }
        
        // RANKING con nombre y nº de victorias
        private void mostrarRanking(String[] p) {
            System.out.println("\n=== RANKING ===");
            if (p.length == 1) {
                System.out.println("Todavia no hay partidas terminadas.");
            }
            for (int i = 1; i + 1 < p.length; i += 2) {
                System.out.println((i / 2 + 1) + ". " + p[i] + " - victorias: " + p[i + 1]);
            }
        }
        
        // ESTADO|carta de la mesa|color|turno|ya ha robado|jugador:cartas,...|carta,carta,...
        private void mostrarEstado(String[] p) {
            if (p.length != 7) {
                System.out.println("! Estado recibido incorrecto.");
                return;
            }
            StringBuilder sb = new StringBuilder("\n----------------------------------------\n");
            sb.append("Mesa: ").append(p[1]).append("   (color: ").append(p[2]).append(")\n");
            sb.append("Cartas de cada jugador:");
            for (String jugador : p[5].split(",")) {
                sb.append("  ").append(jugador.replace(":", ": "));
            }
            sb.append("\nTu mano:\n");
            String[] mano = p[6].split(",");
            for (int i = 0; i < mano.length; i++) {
                sb.append("  ").append(i + 1).append(") ").append(mano[i]).append("\n");
            }

            if (!p[3].equals(estado.getNombre())) {
                sb.append("Turno de ").append(p[3]).append(". Espera...");
            } else if (p[4].equals("true")) {
                sb.append(">> ES TU TURNO: JUGAR numero [COLOR] o PASAR");
            } else {
                sb.append(">> ES TU TURNO: JUGAR numero [COLOR] o ROBAR");
            }
            System.out.println(sb);
        }
    }
}