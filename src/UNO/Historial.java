package UNO;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

// Guarda las partidas terminadas en un XML
public class Historial {
	private static final String FICHERO = "historial.xml";
    private static final String DTD = "src/UNO/historial.dtd";

    // synchronized: dos partidas pueden terminar a la vez y se guardan en el mismo fichero
    public static synchronized void guardarPartida(String nombreGanador, int numJugadores) {
    	if (!nombreGanador.contains("#")) {
    	    return; // los invitados no salen en el ranking
    	}
    	try {
            Document doc = leerFichero();

            Element ganador = doc.createElement("ganador");
            ganador.setTextContent(nombreGanador);

            Element partida = doc.createElement("partida");
            partida.setAttribute("fecha", LocalDate.now().toString());
            partida.setAttribute("jugadores", String.valueOf(numJugadores));
            partida.appendChild(ganador);
            doc.getDocumentElement().appendChild(partida);

            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.DOCTYPE_SYSTEM, DTD);
            transformer.transform(new DOMSource(doc), new StreamResult(new File(FICHERO)));
        } catch (ParserConfigurationException | SAXException | IOException | TransformerException e) {
            e.printStackTrace();
        }
    }

    // devuelve el mensaje para saber el Rating al cliente
    public static synchronized String getRanking() {
        Map<String, Integer> victorias = new HashMap<>();
        try {
            NodeList ganadores = leerFichero().getElementsByTagName("ganador");
            for (int i = 0; i < ganadores.getLength(); i++) {
                String nombre = ganadores.item(i).getTextContent();
                victorias.put(nombre, victorias.getOrDefault(nombre, 0) + 1);
            }
        } catch (ParserConfigurationException | SAXException | IOException e) {
            e.printStackTrace();
            return "ERROR|No se ha podido leer el ranking.";
        }

        List<String> nombres = new ArrayList<>(victorias.keySet());
        nombres.sort((a, b) -> victorias.get(b) - victorias.get(a)); // de más a menos victorias

        String mensaje = "RANKING";
        for (String nombre : nombres) {
            mensaje += "|" + nombre + "|" + victorias.get(nombre);
        }
        return mensaje;
    }
    
    private static Document leerFichero() throws ParserConfigurationException, SAXException, IOException {
        DocumentBuilder db = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        File fichero = new File(FICHERO);
        if (fichero.exists()) {
            return db.parse(fichero);
        }
        Document doc = db.newDocument();
        doc.appendChild(doc.createElement("historial"));
        return doc;
    }
}
