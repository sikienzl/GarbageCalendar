package kienzle.garbage;

/*
 * Copyright 2024 Siegfried Kienzle
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import kienzle.type.*;

public class GarbageCan {
    private String colour;
    private GarbageType type;

    public GarbageCan() {}

    public GarbageCan(String colour, GarbageType type) {
        this.colour = colour;
        this.type = type;
    }

    public void setColour(String colour) {
        this.colour = colour;
    }

    public String getColour() {
        return this.colour;
    }

    public void setType(GarbageType type) {
        this.type = type;
    }

    public GarbageType getType() {
        return type;
    }

    /**
     * Cell colour of the calendar. An unknown or missing colour falls back to white so that the
     * text of the cell stays readable.
     */
    public Color getColorObject() {
        if (this.colour == null) {
            return Color.WHITE;
        }
        switch (this.colour.toLowerCase(Locale.ROOT)) {
            case "yellow":
                return Color.YELLOW;
            case "blue":
                return new Color(0, 0, 255);
            case "brown":
                return new Color(139, 69, 19);
            case "black":
                return Color.BLACK;
            default:
                return Color.WHITE;
        }
    }

    public static void saveToXML(List<GarbageCan> garbageCans, String filename) throws Exception {
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
        Document doc = dBuilder.newDocument();

        // Root element
        Element rootElement = doc.createElement("GarbageCans");
        doc.appendChild(rootElement);

        for (GarbageCan gc : garbageCans) {
            Element garbageCanElement = doc.createElement("GarbageCan");

            Element colourElement = doc.createElement("Colour");
            colourElement.appendChild(doc.createTextNode(gc.getColour()));
            garbageCanElement.appendChild(colourElement);

            Element typeElement = doc.createElement("Type");
            typeElement.appendChild(doc.createTextNode(gc.getType().toString()));
            garbageCanElement.appendChild(typeElement);

            rootElement.appendChild(garbageCanElement);
        }

        // Write the content into an XML file
        TransformerFactory transformerFactory = TransformerFactory.newInstance();
        Transformer transformer = transformerFactory.newTransformer();
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        DOMSource source = new DOMSource(doc);
        StreamResult result = new StreamResult(new File(filename));

        transformer.transform(source, result);
    }

    public static List<GarbageCan> loadFromXML(String filename) throws Exception {
        List<GarbageCan> garbageCans = new ArrayList<>();

        File xmlFile = new File(filename);
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
        Document doc = dBuilder.parse(xmlFile);
        doc.getDocumentElement().normalize();

        NodeList nList = doc.getElementsByTagName("GarbageCan");

        for (int i = 0; i < nList.getLength(); i++) {
            Element element = (Element) nList.item(i);

            String colour = element.getElementsByTagName("Colour").item(0).getTextContent();
            GarbageType type = GarbageType.valueOf(element.getElementsByTagName("Type").item(0).getTextContent());

            garbageCans.add(new GarbageCan(colour, type));
        }

        return garbageCans;
    }

    /**
     * Reads the garbage cans of a municipality. A missing or broken configuration never stops the
     * application, the four typical German bins are used instead.
     */
    public static List<GarbageCan> loadOrDefault(String filename) {
        File xmlFile = new File(filename);
        if (xmlFile.isFile()) {
            try {
                List<GarbageCan> garbageCans = loadFromXML(filename);
                if (!garbageCans.isEmpty()) {
                    return garbageCans;
                }
                System.err.println("The configuration " + xmlFile.getAbsolutePath() + " has no garbage can, using the default bins.");
            } catch (Exception e) {
                System.err.println("The configuration " + xmlFile.getAbsolutePath() + " could not be read, using the default bins: " + e.getMessage());
            }
        }
        return defaultGarbageCans();
    }

    private static List<GarbageCan> defaultGarbageCans() {
        List<GarbageCan> garbageCans = new ArrayList<>();
        garbageCans.add(new GarbageCan("yellow", GarbageType.Plastikmuell));
        garbageCans.add(new GarbageCan("brown", GarbageType.Biomuell));
        garbageCans.add(new GarbageCan("black", GarbageType.Restmuell));
        garbageCans.add(new GarbageCan("blue", GarbageType.Papiermuell));
        return garbageCans;
    }
}
