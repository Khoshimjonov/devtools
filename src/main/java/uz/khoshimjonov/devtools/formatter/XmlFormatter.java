package uz.khoshimjonov.devtools.formatter;

import org.w3c.dom.*;
import org.xml.sax.InputSource;

import javax.xml.parsers.*;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.*;

public class XmlFormatter implements TextFormatter {

    @Override
    public String format(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String trimmed = text.trim();

        try {
            return formatValidXml(trimmed);
        } catch (Exception ignored) {
        }

        try {
            String wrapped = "<root>" + trimmed + "</root>";
            String formatted = formatValidXml(wrapped);
            return unwrapRoot(formatted);
        } catch (Exception ignored) {
        }

        return formatPartial(trimmed);
    }

    private String formatValidXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new InputSource(new StringReader(xml)));

        removeWhitespace(doc.getDocumentElement());

        TransformerFactory tf = TransformerFactory.newInstance();
        tf.setAttribute("indent-number", 4);

        Transformer transformer = tf.newTransformer();
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION,
                xml.trim().startsWith("<?xml") ? "no" : "yes");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");

        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(doc), new StreamResult(writer));

        return writer.toString().trim();
    }

    private void removeWhitespace(Node node) {
        NodeList children = node.getChildNodes();
        for (int i = children.getLength() - 1; i >= 0; i--) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.TEXT_NODE) {
                if (child.getTextContent().trim().isEmpty()) {
                    node.removeChild(child);
                }
            } else if (child.getNodeType() == Node.ELEMENT_NODE) {
                removeWhitespace(child);
            }
        }
    }

    private String unwrapRoot(String xml) {
        String[] lines = xml.split("\n");
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();

            if (trimmed.equals("<root>") || trimmed.equals("</root>")) {
                continue;
            }

            if (line.startsWith("    ")) {
                line = line.substring(4);
            }

            if (result.length() > 0) {
                result.append('\n');
            }
            result.append(line);
        }

        return result.toString();
    }

    private String formatPartial(String text) {
        StringBuilder result = new StringBuilder();
        int indent = 0;
        boolean inTag = false;
        boolean inClosingTag = false;
        StringBuilder tagContent = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == '<') {
                String content = tagContent.toString().trim();
                if (!content.isEmpty()) {
                    result.append(content);
                }
                tagContent.setLength(0);

                inTag = true;
                inClosingTag = (i + 1 < text.length() && text.charAt(i + 1) == '/');

                if (inClosingTag) {
                    indent = Math.max(0, indent - 1);
                }

                if (result.length() > 0 && !result.toString().endsWith("\n")) {
                    result.append('\n');
                }
                result.append("    ".repeat(indent)).append(c);
            } else if (c == '>') {
                result.append(c);
                inTag = false;

                boolean selfClosing = result.toString().endsWith("/>");
                if (!inClosingTag && !selfClosing && !tagContent.toString().contains("?")) {
                    indent++;
                }
                inClosingTag = false;
            } else if (inTag) {
                result.append(c);
            } else {
                tagContent.append(c);
            }
        }

        String remaining = tagContent.toString().trim();
        if (!remaining.isEmpty()) {
            result.append(remaining);
        }

        return result.toString();
    }
}