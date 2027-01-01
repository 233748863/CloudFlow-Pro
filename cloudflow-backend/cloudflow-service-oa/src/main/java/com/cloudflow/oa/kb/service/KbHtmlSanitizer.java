package com.cloudflow.oa.kb.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 知识页面 HTML 安全净化与纯文本/摘要提取组件。
 */
@Component
public class KbHtmlSanitizer {

    private static final Safelist KB_SAFELIST = Safelist.none()
            .addTags(
                    "p", "br", "hr", "div", "span",
                    "h1", "h2", "h3", "h4",
                    "strong", "b", "em", "i", "u", "s", "del", "mark",
                    "ul", "ol", "li", "label", "input",
                    "blockquote", "pre", "code",
                    "table", "thead", "tbody", "tr", "th", "td",
                    "a"
            )
            .addAttributes("a", "href", "title", "target", "rel", "data-kb-page-id", "class")
            .addAttributes("span", "data-kb-page-id", "data-type", "class")
            .addAttributes("div", "data-callout", "data-type", "class")
            .addAttributes("blockquote", "data-callout", "class")
            .addAttributes("ul", "data-type", "class")
            .addAttributes("li", "data-type", "data-checked", "class")
            .addAttributes("input", "type", "checked", "disabled")
            .addAttributes("code", "class")
            .addAttributes("pre", "class")
            .addProtocols("a", "href", "http", "https", "#");

    public String sanitizeHtml(String rawHtml) {
        if (!StringUtils.hasText(rawHtml)) {
            return "";
        }
        Document parsed = Jsoup.parseBodyFragment(rawHtml);
        parsed.select("script,style,iframe,object,embed,form,svg,math,template,noscript").remove();
        Document cleaned = new Cleaner(KB_SAFELIST).clean(parsed);
        cleaned.outputSettings().prettyPrint(false);
        return cleaned.body().html();
    }

    public String extractPlainText(String contentPlain, String contentHtml) {
        if (StringUtils.hasText(contentPlain)) {
            return normalizeWhitespace(contentPlain);
        }
        if (!StringUtils.hasText(contentHtml)) {
            return "";
        }
        String text = Jsoup.parseBodyFragment(contentHtml).text();
        return normalizeWhitespace(text);
    }

    public String buildSnippet(String plainText, String summary, String keyword, int maxLength) {
        String source = StringUtils.hasText(plainText) ? plainText : (summary != null ? summary : "");
        if (!StringUtils.hasText(source)) {
            return "";
        }
        String normalized = normalizeWhitespace(source);
        int limit = Math.max(40, maxLength);
        if (!StringUtils.hasText(keyword)) {
            return normalized.length() <= limit ? normalized : normalized.substring(0, limit) + "...";
        }
        String lowerSource = normalized.toLowerCase();
        String lowerKeyword = keyword.trim().toLowerCase();
        int idx = lowerSource.indexOf(lowerKeyword);
        if (idx < 0) {
            return normalized.length() <= limit ? normalized : normalized.substring(0, limit) + "...";
        }
        int start = Math.max(0, idx - limit / 3);
        int end = Math.min(normalized.length(), start + limit);
        String prefix = start > 0 ? "..." : "";
        String suffix = end < normalized.length() ? "..." : "";
        return prefix + normalized.substring(start, end) + suffix;
    }

    private String normalizeWhitespace(String raw) {
        return raw.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }
}
