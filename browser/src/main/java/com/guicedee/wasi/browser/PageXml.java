package com.guicedee.wasi.browser;

import com.guicedee.modules.services.xmlrepresentation.IXmlRepresentation;
import org.teavm.jso.JSBody;

/** A single text-only element, with XML parsing and escaping owned by the browser. */
final class PageXml implements IXmlRepresentation<PageXml> {
    private final String text;
    private PageXml(String text) { this.text = text; }

    @Override public PageXml fromXml(String xml, Class<PageXml> type) {
        if (isResolveExternalEntities() || isSupportDTD() || xml.length() > 4096 || xml.contains("<!DOCTYPE")) {
            throw new IllegalArgumentException("Unsupported document");
        }
        var value = parseText(xml);
        if (value == null) throw new IllegalArgumentException("Invalid item");
        return new PageXml(value);
    }

    @Override public String toXml() { return serialize(text); }

    @JSBody(params = "xml", script = """
        const doc = new DOMParser().parseFromString(xml, 'application/xml');
        const root = doc.documentElement;
        if (doc.doctype || root.nodeName !== 'item' || root.namespaceURI || root.attributes.length ||
            Array.from(root.childNodes).some(node => node.nodeType !== 3)) return null;
        return root.textContent;
        """)
    private static native String parseText(String xml);

    @JSBody(params = "text", script = """
        const doc = document.implementation.createDocument(null, 'item');
        doc.documentElement.textContent = text;
        return new XMLSerializer().serializeToString(doc);
        """)
    private static native String serialize(String text);

    static String roundTrip(String xml) {
        try { return new PageXml("").fromXml(xml, PageXml.class).toXml(); }
        catch (IllegalArgumentException invalid) { return "invalid XML"; }
    }
}
