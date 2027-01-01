package com.amywhere.exchangerate;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Official daily rates of the Central Bank of Azerbaijan. */
@Component
class CbarClient {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final RestClient http;

    CbarClient() {
        var requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().requestFactory(requests).build();
    }

    /** On weekends and holidays the bank returns the last published rates, which still apply. */
    Map<String, BigDecimal> fetchAznPerUnit(LocalDate date) {
        byte[] xml = http.get()
                .uri("https://www.cbar.az/currencies/{date}.xml", DATE.format(date))
                .retrieve()
                .body(byte[].class);
        if (xml == null) {
            throw new IllegalStateException("The Central Bank sent an empty response");
        }
        return parse(xml);
    }

    static Map<String, BigDecimal> parse(byte[] xml) {
        NodeList entries = readXml(xml).getElementsByTagName("Valute");
        Map<String, BigDecimal> rates = new HashMap<>();
        for (int i = 0; i < entries.getLength(); i++) {
            Element entry = (Element) entries.item(i);
            String nominal = text(entry, "Nominal");
            if (nominal.matches("[1-9]\\d*")) {   // metals are quoted as "1 t.u." and are skipped
                rates.put(
                        entry.getAttribute("Code"),
                        new BigDecimal(text(entry, "Value")).divide(new BigDecimal(nominal), 8, RoundingMode.HALF_UP));
            }
        }
        if (!rates.containsKey("USD")) {
            throw new IllegalStateException("The Central Bank file has an unexpected format");
        }
        return rates;
    }

    private static Element readXml(byte[] xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml)).getDocumentElement();
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalStateException("The Central Bank file is not valid XML", e);
        }
    }

    private static String text(Element entry, String tag) {
        NodeList nodes = entry.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }
}
