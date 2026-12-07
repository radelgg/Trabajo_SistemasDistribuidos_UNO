package UNO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Mesa {
    public static final int CARTAS_INICIALES = 7;

    private final Mazo mazoRobo = new Mazo();
    private final List<Carta> descarte = new ArrayList<>();
    private final List<Jugador> jugadores = new ArrayList<>();
    private Color colorActivo;
    private int turnoActual = 0;
    private int direccion = 1; // 1 = horario, -1 = antihorario (para cuando haya cambio de sentido)
    private Jugador ganador = null;
    private boolean yaHaRobado = false; // si el jugador actual ya ha robado en este turno

    public void agregarJugador(String nombre) {
        jugadores.add(new Jugador(nombre));
    }

    public void iniciarPartida() {
        iniciarPartida(CARTAS_INICIALES);
    }

    public void iniciarPartida(int cartasPorJugador) {
        if (jugadores.size() < 2) {
            throw new IllegalStateException("Se necesitan al menos 2 jugadores para iniciar.");
        }

        mazoRobo.inicializar();
        mazoRobo.barajar();
        descarte.clear();
        turnoActual = 0;
        direccion = 1;
        ganador = null;
        yaHaRobado = false;

        for (Jugador j : jugadores) {
            j.getMano().clear();
        }

        // Repartir cartas iniciales
        for (int c = 0; c < cartasPorJugador; c++) {
            for (Jugador j : jugadores) {
                j.recibirCarta(robarDelMazo());
            }
        }

        // Carta inicial en la mesa (evitamos +4 en el arranque simple)
        Carta inicial;
        do {
            inicial = robarDelMazo();
            if (inicial != null && inicial.getTipo() == TipoCarta.MAS_CUATRO) {
                mazoRobo.agregarCarta(inicial);
                mazoRobo.barajar();
            } else {
                break;
            }
        } while (true);

        if (inicial != null) {
            descarte.add(inicial);
            colorActivo = (inicial.getColor() == Color.SIN_COLOR) ? Color.ROJO : inicial.getColor();
            aplicarEfectoCartaInicial(inicial);
        }
    }

    private void aplicarEfectoCartaInicial(Carta inicial) {
        switch (inicial.getTipo()) {
            case SALTO:
                avanzarTurno(1);
                break;
            case REVERSA:
                if (jugadores.size() == 2) {
                    avanzarTurno(1);
                } else {
                    invertirDireccion();
                }
                break;
            case MAS_DOS:
                Jugador primero = getJugadorActual();
                primero.recibirCarta(robarDelMazo());
                primero.recibirCarta(robarDelMazo());
                avanzarTurno(1);
                break;
            default:
                break;
        }
    }

    public boolean esJugadaValida(Jugador jugador, Carta carta) {
        Carta superior = getCartaSuperior();
        if (carta == null || superior == null) {
            return false;
        }
        if (carta.getTipo() == TipoCarta.COMODIN) {
            return true;
        }

        if (carta.getTipo() == TipoCarta.MAS_CUATRO) {
            // solo se puede jugar +4 si no tienes cartas del color activo
            return !jugadorTieneColor(jugador, colorActivo);
        }
        if (carta.getColor() == colorActivo) { //si es del mismo color
            return true;
        }

        if (carta.getTipo() == TipoCarta.NUMERO && superior.getTipo() == TipoCarta.NUMERO) { //si es el mismo numero
            return carta.getNumero() == superior.getNumero();
        }
        return carta.getTipo() != TipoCarta.NUMERO && carta.getTipo() == superior.getTipo();
        //no es comodin ni +4 ni coincide en numero o color, entra aqui cuando es otro tipo de carta especial
        //un +2, salto o reversa que aunque no coinciden en color si en tipo

    }

    private boolean jugadorTieneColor(Jugador jugador, Color color) {
        for (Carta c : jugador.getMano()) {
            if (c.getColor() == color) {
                return true;
            }
        }
        return false;
    }

    public boolean jugarCarta(Jugador jugador, int indiceCarta, Color colorElegido) {
        if (ganador != null ||jugador != getJugadorActual()) {
            return false;
        }

        List<Carta> mano = jugador.getMano();
        if (indiceCarta<0 || indiceCarta>= mano.size()) {
            return false;
        }

        Carta carta = mano.get(indiceCarta);
        if (!esJugadaValida(jugador, carta)) {
            return false;
        }
        // Si es comodín o +4, el jugador debe elegir un color válido
        if (carta.getColor() ==Color.SIN_COLOR) {
            if (colorElegido == null ||colorElegido== Color.SIN_COLOR) {
                return false;
            }
            this.colorActivo = colorElegido;
        } else {
            this.colorActivo= carta.getColor();
        }

        // Retirar de la mano y poner en la mesa
        jugador.jugarCarta(indiceCarta);
        descarte.add(carta);

        // Comprobar si el jugador se quedó sin cartas
        if (jugador.numeroCartas() == 0) {
            ganador = jugador;
            return true;
        }

        // Aplicar efecto de la carta y avanzar turno
        aplicarEfectoJugada(carta);
        return true;
    }

    private void aplicarEfectoJugada(Carta carta) {
        switch (carta.getTipo()) {
            case SALTO:
                avanzarTurno(2);
                break;

            case REVERSA:
                if (jugadores.size() == 2) {
                    // con 2 jugadores, reversa actúa como Salto (vuelve a tirar quien la echó)
                    avanzarTurno(2);
                } else {
                    invertirDireccion();
                    avanzarTurno(1);
                }
                break;

            case MAS_DOS:
                avanzarTurno(1);
                Jugador victimaMas2 = getJugadorActual();
                victimaMas2.recibirCarta(robarDelMazo());
                victimaMas2.recibirCarta(robarDelMazo());
                avanzarTurno(1);
                break;

            case MAS_CUATRO:
                avanzarTurno(1);
                Jugador victimaMas4 = getJugadorActual();
                for (int i = 0; i < 4; i++) {
                    victimaMas4.recibirCarta(robarDelMazo());
                }
                avanzarTurno(1);
                break;

            default:
                avanzarTurno(1);
                break;
        }
    }
    
    
 //jugador roba una carta y la añade a la mano del jugador sin avanzar turno (puede jugarla)
    public Carta robarCarta(Jugador jugador) {
        if (ganador != null || jugador != getJugadorActual() || yaHaRobado) {
            return null;
        }
        yaHaRobado = true;
        Carta robada = robarDelMazo(); // null si no quedan cartas: el jugador podrá pasar
        jugador.recibirCarta(robada);
        return robada;
    }

    // el jugador decide no jugar la carta robada y pasa su turno
    public boolean pasarTurno(Jugador jugador) {
        if (ganador != null || jugador != getJugadorActual() || !yaHaRobado) {
            return false;
        }
        avanzarTurno(1);
        return true;
    }
    
    // devuelve si el jugador actual ya ha robado en este turno
    public boolean haRobadoEnEsteTurno() {
        return yaHaRobado;
    }
    
    //aqui se roba del mazo y se llama solo desde mesa, para cuando chupas cartas
    private Carta robarDelMazo() {
        if (mazoRobo.estaVacio()) {
            reciclarDescarte();
        }
        return mazoRobo.robar();
    }

    private void reciclarDescarte() {
        if (descarte.size() <= 1) {
            return;
        }
        Carta superior = descarte.remove(descarte.size() - 1); //la de arriba se queda para seguir jugando
        List<Carta> paraBarajar = new ArrayList<>(descarte);
        Collections.shuffle(paraBarajar);
        for (Carta c : paraBarajar) {
            mazoRobo.agregarCarta(c);	//se baraja y se devuelve al mazo para robar
        }
        descarte.clear();
        descarte.add(superior); //se limpia y se devuelve la que estaba arriba
    }

    public Carta getCartaSuperior() {
        if (descarte.isEmpty()) {
            return null;
        }
        return descarte.get(descarte.size() - 1);
    }
    
    public Color getColorActivo() {
        return colorActivo;
    }

    public List<Jugador> getJugadores() {
        return jugadores;
    }

    public Jugador getJugadorActual() {
        if (jugadores.isEmpty()){
            return null;
        }
        return jugadores.get(turnoActual);
    }

    public Jugador getGanador() {
        return ganador;
    }

    public boolean hayGanador() {
        return ganador != null;
    }

    public void avanzarTurno(int saltos) {
        int total = jugadores.size();
        if (total== 0) return;
        yaHaRobado = false;

        for (int paso= 0; paso <saltos;paso++) {
            if (direccion == 1) {
                turnoActual++;
                if (turnoActual >= total) {
                    turnoActual = 0;
                }
            } else {
                turnoActual--;
                if (turnoActual < 0) {
                    turnoActual = total - 1;
                }
            }
        }
    }

 // saca de la partida a un jugador que se ha ido
    public void quitarJugador(Jugador jugador) {
        int posicion = jugadores.indexOf(jugador);
        if (posicion == -1) {
            return;
        }
        if (posicion == turnoActual) {
            avanzarTurno(1); // si era su turno, le toca al siguiente
        }
        jugadores.remove(posicion);
        if (posicion < turnoActual) {
            turnoActual--; // los que iban detrás se han movido un puesto
        }

        for (Carta c : jugador.getMano()) {
            mazoRobo.agregarCarta(c); // sus cartas vuelven al mazo
        }
        mazoRobo.barajar();

        if (jugadores.size() == 1) {
            ganador = jugadores.get(0); // si solo queda uno, gana
        }
    }
    
    public void invertirDireccion() {
    	direccion = direccion * -1;
    }
}