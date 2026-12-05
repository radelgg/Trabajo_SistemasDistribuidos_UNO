package UNO;

import java.util.ArrayList;
import java.util.List;

public class Mesa {
    private final Mazo mazoRobo = new Mazo();
    private final List<Carta> descarte = new ArrayList<>();
    private final List<Jugador> jugadores = new ArrayList<>();
    private Color colorActivo;
    private int turnoActual = 0;
    private int direccion = 1; // 1 = horario, -1 = antihorario, para cuando haya cambio de sentido
    

    public void agregarJugador(String nombre) {
        jugadores.add(new Jugador(nombre));
    }

    public void iniciarPartida(int cartasPorJugador) {
        mazoRobo.inicializar();
        mazoRobo.barajar();
        descarte.clear();
        turnoActual = 0;
        direccion = 1;

        for (Jugador j : jugadores) {
            j.getMano().clear();
        }

        // Repartir cartas al azar (mazo ya barajado)
        for (int c = 0; c < cartasPorJugador; c++) {
            for (Jugador j : jugadores) {
                j.recibirCarta(mazoRobo.robar());
            }
        }

        // Carta inicial en la mesa (evitamos +4 en el arranque simple)
        Carta inicial;
        do {
            inicial = mazoRobo.robar();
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
        }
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

    public void setColorActivo(Color colorActivo) {
        this.colorActivo = colorActivo;
    }

    public void ponerCartaEnMesa(Carta carta) {
        descarte.add(carta);
        if (carta.getColor() != Color.SIN_COLOR) {
            this.colorActivo = carta.getColor();
        }
    }

    public Mazo getMazoRobo() {
        return mazoRobo;
    }

    public List<Jugador> getJugadores() {
        return jugadores;
    }

    public Jugador getJugadorActual() {
        if (jugadores.isEmpty()) {
            return null;
        }
        return jugadores.get(turnoActual);
    }

    public void avanzarTurno(int saltos) {
        int total = jugadores.size();
        if (total == 0) return;
        turnoActual = (turnoActual + direccion * saltos) % total;
        if (turnoActual < 0) {
            turnoActual += total;
        }
    }

    public void invertirDireccion() {
        direccion *= -1;
    }
}