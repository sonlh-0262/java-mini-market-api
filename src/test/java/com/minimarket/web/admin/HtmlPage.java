package com.minimarket.web.admin;

import java.io.StringReader;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.util.HtmlUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

record HtmlPage(Document document) {

    private static final Pattern HTML_ENTITY = Pattern.compile("&(?!lt;|gt;|amp;|quot;|apos;)[a-zA-Z]+;");

    static HtmlPage of(ResultActions result) throws Exception {
        String html = result.andReturn().getResponse().getContentAsString();
        String xml = HTML_ENTITY.matcher(html).replaceAll(match -> HtmlUtils.htmlUnescape(match.group()));
        return new HtmlPage(DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml))));
    }

    String text(String xpath) throws Exception {
        return XPathFactory.newInstance().newXPath().evaluate(xpath, document).strip();
    }

    int count(String xpath) throws Exception {
        return elements(xpath).getLength();
    }

    Element element(String xpath, int index) throws Exception {
        return (Element) elements(xpath).item(index);
    }

    private NodeList elements(String xpath) throws Exception {
        return (NodeList) XPathFactory.newInstance().newXPath().evaluate(xpath, document, XPathConstants.NODESET);
    }
}
