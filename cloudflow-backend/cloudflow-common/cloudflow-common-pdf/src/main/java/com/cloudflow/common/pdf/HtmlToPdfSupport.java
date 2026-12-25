package com.cloudflow.common.pdf;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * 统一 HTML 转 PDF 工具入口，收口 openhtmltopdf 与 jsoup 依赖边界。
 */
public final class HtmlToPdfSupport {

    private HtmlToPdfSupport() {
    }

    public static String toWellFormedXhtml(String rawHtml) {
        Document document = Jsoup.parse(rawHtml == null ? "" : rawHtml);
        document.outputSettings()
                .syntax(Document.OutputSettings.Syntax.xml)
                .prettyPrint(false);
        return document.html();
    }

    public static byte[] render(String rawHtml, String baseUri) throws IOException {
        String xhtml = toWellFormedXhtml(rawHtml);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(xhtml, baseUri);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        }
    }
}
