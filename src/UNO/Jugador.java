package UNO;

import java.util.ArrayList;
import java.util.List;

public class Jugador {
    private final String nombre;
    private final List<Carta> mano = new ArrayList<>();

    public Jugador(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    public List<Carta> getMano() {
        return mano;
    }

    public void recibirCarta(Carta carta) {
        if (carta != null) {
            mano.add(carta);
        }
    }

    public Carta jugarCarta(int indice) {
    	//indice es la posición que ocupa la carta dentro de la lista mano del jugador, empezando siempre en 0 hasta mano.size() - 1
        if (indice < 0 || indice >= mano.size()) {
            return null;
        }
        return mano.remove(indice);
    }

    public int numeroCartas() {
        return mano.size();
    }
}