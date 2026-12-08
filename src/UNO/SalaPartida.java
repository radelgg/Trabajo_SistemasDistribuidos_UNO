package UNO;

import java.io.PrintWriter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;

public class SalaPartida {
    private final int tamanoObjetivo;
    private final Mesa mesa = new Mesa();
    private final Map<String, PrintWriter> salidas = new LinkedHashMap<>();
    private boolean partidaIniciada = false;
    private boolean terminada = false;
    private static final Timer temporizador = new Timer(true);
    private TimerTask tareaTurno = null; // cuenta atrás del turno actual

    public SalaPartida(int tamanoObjetivo) {
        this.tamanoObjetivo = tamanoObjetivo;
    }

    public int getTamanoObjetivo() {
        return tamanoObjetivo;
    }

    // Entrar en la sala y esperar:
    
    public synchronized boolean puedeAceptarJugador() {
        return (!partidaIniciada && (salidas.size() < tamanoObjetivo));
    }

    public synchronized boolean tieneJugador(String nombre) {
        return salidas.containsKey(nombre);
    }

    public synchronized boolean estaTerminada() {
        return terminada;
    }

    public synchronized boolean sePuedeBorrar() {
        return terminada || salidas.isEmpty();
    }

    // mete al jugador en la sala y, si con el ya están todos, empieza la partida
    public synchronized void unirse(String nombre, PrintWriter salida) {
        salidas.put(nombre, salida);
        salida.println("ESPERANDO|Buscando sala y esperando jugadores...");

        if (salidas.size() == tamanoObjetivo) {
            for (String n : salidas.keySet()) {
                mesa.agregarJugador(n);
            }
            mesa.iniciarPartida();
            partidaIniciada = true;
            difundir("PARTIDA_LISTA|Se han conectado los " + tamanoObjetivo + " jugadores.");
            empezarCuentaAtras();
            enviarEstadoATodos();
            notifyAll();
        }
    }

    // bloquea al jugador hasta que empiece la partida. Devuelve false si se agota el tiempo
    public synchronized boolean esperarInicio(String nombre) {
        long finEspera = System.currentTimeMillis()
                + TimeUnit.SECONDS.toMillis(ServidorUno.TIEMPO_ESPERA_SEGUNDOS);

        while (!partidaIniciada) {
            long restantesMs = finEspera - System.currentTimeMillis();
            if (restantesMs <= 0) {
                salidas.remove(nombre); // solo se va el que ha agotado su tiempo
                return false;
            }
            try {
                wait(restantesMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                salidas.remove(nombre);
                return false;
            }
        }
        return true;
    }

    // Jugadas:

    public synchronized void jugar(String nombre, int indice, Color colorElegido) {
        if (!esSuTurno(nombre)) {
            return;
        }
        Jugador jugador = mesa.getJugadorActual();
        if (indice < 0 || indice >= jugador.numeroCartas()) {
            enviar(nombre, "ERROR|No tienes ninguna carta con ese numero.");
            return;
        }

        Carta carta = jugador.getMano().get(indice);
        boolean necesitaColor = carta.getColor() == Color.SIN_COLOR;
        if (!mesa.esJugadaValida(jugador, carta)) {
            if (carta.getTipo() == TipoCarta.MAS_CUATRO) {
                enviar(nombre, "ERROR|Solo puedes jugar un MAS_CUATRO si no tienes cartas de color " + mesa.getColorActivo() + ".");
            } else {
                enviar(nombre, "ERROR|No puedes jugar " + carta + " sobre " + mesa.getCartaSuperior() + " (color " + mesa.getColorActivo() + ").");
            }
            return;
        }
        if (necesitaColor && (colorElegido == null || colorElegido == Color.SIN_COLOR)) {
            enviar(nombre, "ERROR|Con esa carta tienes que elegir color: ROJO, AZUL, VERDE o AMARILLO.");
            return;
        }

        if (!mesa.jugarCarta(jugador, indice, colorElegido)) {
            enviar(nombre, "ERROR|No se ha podido jugar esa carta.");
            return;
        }

        difundir("INFO|" + nombre + " juega " + carta + (necesitaColor ? " y elige " + colorElegido : "") + ".");

        if (mesa.hayGanador()) {
            terminada = true;
            guardarResultados();
            difundir("FIN|" + nombre);
            return;
        }
        if (jugador.numeroCartas() == 1) {
            difundir("INFO|A " + nombre + " solo le queda UNA carta!");
        }
        empezarCuentaAtras();
        enviarEstadoATodos();
    }

    public synchronized void robar(String nombre) {
        if (!esSuTurno(nombre)) {
            return;
        }
        if (mesa.haRobadoEnEsteTurno()) {
            enviar(nombre, "ERROR|Ya has robado en este turno. Juega una carta o pasa.");
            return;
        }
        Carta robada = mesa.robarCarta(mesa.getJugadorActual());
        if (robada == null) {
            difundir("INFO|No quedan cartas para robar.");
        } else {
            difundir("INFO|" + nombre + " roba una carta.");
            enviar(nombre, "INFO|Has robado: " + robada);
        }
        enviarEstadoATodos();
    }

    public synchronized void pasar(String nombre) {
        if (!esSuTurno(nombre)) {
            return;
        }
        if (!mesa.pasarTurno(mesa.getJugadorActual())) {
            enviar(nombre, "ERROR|Antes de pasar tienes que robar.");
            return;
        }
        difundir("INFO|" + nombre + " pasa.");
        empezarCuentaAtras();
        enviarEstadoATodos();
    }

    public synchronized void enviarEstado(String nombre) {
        // Se ve así: ESTADO|carta de la mesa|color|turno|ya ha robado|jugador:cartas,...|carta,carta,...
        StringBuilder jugadores = new StringBuilder();
        StringBuilder mano = new StringBuilder();
        for (Jugador j : mesa.getJugadores()) {
            if (jugadores.length() > 0) {
                jugadores.append(",");
            }
            jugadores.append(j.getNombre()).append(":").append(j.numeroCartas());

            if (j.getNombre().equals(nombre)) { // a cada jugador solo se le manda su mano
                for (Carta c : j.getMano()) {
                    if (mano.length() > 0) {
                        mano.append(",");
                    }
                    mano.append(c);
                }
            }
        }
        enviar(nombre, "ESTADO|" + mesa.getCartaSuperior() + "|" + mesa.getColorActivo()
                + "|" + mesa.getJugadorActual().getNombre() + "|" + mesa.haRobadoEnEsteTurno()
                + "|" + jugadores + "|" + mano);
    }
    
    // si un jugador se ha ido: se le quita de la partida y se avisa a los demás
    public synchronized void abandonar(String nombre) {
        if (terminada || salidas.remove(nombre) == null) {
            return;
        }
        for (Jugador j : mesa.getJugadores()) {
            if (j.getNombre().equals(nombre)) {
                mesa.quitarJugador(j);
                break;
            }
        }
        Cuentas.anotarPartida(nombre, "abandonada", tamanoObjetivo);
        difundir("INFO|" + nombre + " ha abandonado la partida.");
        if (mesa.hayGanador()) {
            terminada = true;
            guardarResultados();
            difundir("FIN|" + mesa.getGanador().getNombre());
        } else {
        	empezarCuentaAtras();
            enviarEstadoATodos();
        }
    }
    
    
    // Tiempo límite de cada turno:

    private void empezarCuentaAtras() {
        if (tareaTurno != null) {
            tareaTurno.cancel(); // se anula la cuenta atrás del turno anterior
        }
        tareaTurno = new TimerTask() {
            @Override
            public void run() {
                tiempoAgotado(this);
            }
        };
        temporizador.schedule(tareaTurno, TimeUnit.SECONDS.toMillis(ServidorUno.TIEMPO_TURNO_SEGUNDOS));
    }

    private synchronized void tiempoAgotado(TimerTask tarea) {
        if (terminada || tarea != tareaTurno) {
            return; // el jugador ha jugado justo a tiempo
        }
        Jugador jugador = mesa.getJugadorActual();
        if (!mesa.haRobadoEnEsteTurno()) {
            mesa.robarCarta(jugador);
        }
        mesa.pasarTurno(jugador);

        difundir("INFO|A " + jugador.getNombre() + " se le ha acabado el tiempo: roba y pasa.");
        empezarCuentaAtras();
        enviarEstadoATodos();
    }
    

    // Métodos auxiliares:

    private void guardarResultados() {
        String ganador = mesa.getGanador().getNombre();
        Historial.guardarPartida(ganador, tamanoObjetivo);
        for (String nombre : salidas.keySet()) {
            String resultado = nombre.equals(ganador) ? "ganada" : "perdida";
            Cuentas.anotarPartida(nombre, resultado, tamanoObjetivo);
        }
    }
    
    private boolean esSuTurno(String nombre) {
        if (terminada) {
            enviar(nombre, "ERROR|La partida ya ha terminado.");
            return false;
        }
        String turno = mesa.getJugadorActual().getNombre();
        if (!turno.equals(nombre)) {
            enviar(nombre, "ERROR|No es tu turno, le toca a " + turno + ".");
            return false;
        }
        return true;
    }

    private void enviar(String nombre, String mensaje) {
        PrintWriter salida = salidas.get(nombre);
        if (salida != null) {
            salida.println(mensaje);
        }
    }

    private void difundir(String mensaje) {
        for (PrintWriter salida : salidas.values()) {
            salida.println(mensaje);
        }
    }

    private void enviarEstadoATodos() {
        for (String nombre : salidas.keySet()) {
            enviarEstado(nombre);
        }
    }
    
    
}