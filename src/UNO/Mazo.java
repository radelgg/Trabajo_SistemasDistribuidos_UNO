package UNO;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Mazo {		//es la pila de cartas del juego de las que se roban cartas, al inicio contiene 108 cartas
    private final List<Carta> cartas = new ArrayList<>();

    public Mazo() {
        inicializar();
    }

    public void inicializar() { //limpia la lista y crea todas las cartas iniciales del Uno
        cartas.clear();
        Color[] colores = {Color.ROJO, Color.AZUL, Color.VERDE, Color.AMARILLO};

        for (Color c : colores) {
            // Un 0 por color
            cartas.add(new Carta(c, TipoCarta.NUMERO, 0));

            // Dos de cada número del 1 al 9
            for (int n = 1; n <= 9; n++) {
                cartas.add(new Carta(c, TipoCarta.NUMERO, n));
                cartas.add(new Carta(c, TipoCarta.NUMERO, n));
            }

            // Dos de cada carta especial por color
            for (int i = 0; i < 2; i++) {
                cartas.add(new Carta(c, TipoCarta.MAS_DOS, -1));
                cartas.add(new Carta(c, TipoCarta.SALTO, -1));
                cartas.add(new Carta(c, TipoCarta.REVERSA, -1));
            }
        }

        // Cuatro comodines y cuatro +4
        for (int i = 0; i < 4; i++) {
            cartas.add(new Carta(Color.SIN_COLOR, TipoCarta.COMODIN, -1));
            cartas.add(new Carta(Color.SIN_COLOR, TipoCarta.MAS_CUATRO, -1));
        }
    }

    public void barajar() {
        Collections.shuffle(cartas); //mezcla el orden de la lista de cartas al azar
    }

    public Carta robar() {
        if (cartas.isEmpty()) {
            return null;
        }
        return cartas.remove(cartas.size() - 1); //saca y devuelve la última carta de la lista
    }

    public boolean estaVacio() {
        return cartas.isEmpty();
    }

    public int cartasRestantes() {
        return cartas.size();
    }

    public void agregarCarta(Carta carta) { //para devolver cartas por ejempo al reciclar cuando se acabe el mazo
        if (carta != null) {
            cartas.add(carta);
        }
    }
}
