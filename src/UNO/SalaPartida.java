package UNO;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class SalaPartida {
    private final int tamanoObjetivo;
    private final Mesa mesa = new Mesa();
    private final List<String> nombresConectados = new ArrayList<>();
    private int huecosReservados = 0;
    private boolean partidaIniciada = false;
    private boolean canceladaPorTiempo = false;

    public SalaPartida(int tamanoObjetivo) {
        this.tamanoObjetivo = tamanoObjetivo;
    }

    public int getTamanoObjetivo() {
        return tamanoObjetivo;
    }

    public synchronized boolean puedeAceptarJugador() {
        return !partidaIniciada && !canceladaPorTiempo && huecosReservados<tamanoObjetivo;
    }

    public synchronized void reservarHueco() {
        huecosReservados++;
    }

    public synchronized boolean estaVaciaYNoIniciada() {
        return !partidaIniciada && nombresConectados.isEmpty() && huecosReservados == 0;
    }
  
    public synchronized boolean registrarYEsperarInicio(String nombreJugador, PrintWriter salida) {
        if (canceladaPorTiempo || partidaIniciada) {
            return false;
        }

        nombresConectados.add(nombreJugador);
        mesa.agregarJugador(nombreJugador);

        if (nombresConectados.size() == tamanoObjetivo) {
            partidaIniciada = true;
            mesa.iniciarPartida();
            notifyAll();
            return true;
        }

        long finEspera = System.currentTimeMillis()
                + TimeUnit.SECONDS.toMillis(ServidorUno.TIEMPO_ESPERA_SEGUNDOS);

        while (!partidaIniciada && !canceladaPorTiempo && nombresConectados.contains(nombreJugador)) {
            long restantesMs = finEspera - System.currentTimeMillis();
            if (restantesMs <= 0) {
                canceladaPorTiempo = true;
                notifyAll();
                break;
            }
            long esperaMs = Math.min(restantesMs, TimeUnit.SECONDS.toMillis(1));
            try {
                wait(esperaMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                cancelarSiAbandonaAntesDeIniciar(nombreJugador);
                return false;
            }
        }

        return partidaIniciada;
    }

    public synchronized void cancelarSiAbandonaAntesDeIniciar(String nombreJugador) {
        if (!partidaIniciada) {
            nombresConectados.remove(nombreJugador);
            if (huecosReservados>0) {
                huecosReservados--;
            }
            notifyAll();
        }
    }
    
}