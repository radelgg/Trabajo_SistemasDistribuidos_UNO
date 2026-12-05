package UNO;

public class Carta {
    private final Color color;
    private final TipoCarta tipo;
    private final int numero; // del 0-9 si es NUMERO, -1 si la carta no es numérica

    public Carta(Color color, TipoCarta tipo, int numero) {
        this.color = color;
        this.tipo = tipo;
        this.numero = numero;
    }

    public Color getColor() {
        return color;
    }

    public TipoCarta getTipo() {
        return tipo;
    }

    public int getNumero() {
        return numero;
    }

    public String toString() { //se convierte el objeto Carta en texto
        if (tipo == TipoCarta.NUMERO) {
            return color + " " + numero;
        }
        if (color == Color.SIN_COLOR) {
            return tipo.name();
        }
        return color + " " + tipo;
    }
}