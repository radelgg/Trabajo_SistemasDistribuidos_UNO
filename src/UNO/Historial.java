package UNO;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;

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
import org.xml.sax.SAXException;

// Guarda las partidas terminadas en un XML
public class Historial {
	private static final String FICHERO = "historial.xml";
    private static final String DTD = "src/UNO/historial.dtd";

    // synchronized: dos partidas pueden terminar a la vez y se guardan en el mismo fichero
    public static synchronized void guardarPartida(String nombreGanador, int numJugadores) {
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
