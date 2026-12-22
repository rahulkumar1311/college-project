package com.rahul.jodaan.util;

import java.util.regex.Pattern;

/**
 * Safely strips HTML scripts, styles, and tags into clean plain text.
 * Never renders or executes HTML/JS.
 */
public final class HtmlSanitizer {

    private static final Pattern SCRIPT_PATTERN = Pattern.compile("<script[^>]*>.*?</script>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern STYLE_PATTERN = Pattern.compile("<style[^>]*>.*?</style>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern BLOCK_TAGS = Pattern.compile("</?(p|div|br|li|ul|ol|h[1-6]|tr)[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ALL_TAGS = Pattern.compile("<[^>]+>");

    private HtmlSanitizer() {}

    public static String toPlainText(String html) {
        if (html == null || html.isBlank()) return "";
        String s = SCRIPT_PATTERN.matcher(html).replaceAll(" ");
        s = STYLE_PATTERN.matcher(s).replaceAll(" ");
        s = BLOCK_TAGS.matcher(s).replaceAll(" ");
        s = ALL_TAGS.matcher(s).replaceAll(" ");
        s = s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&#8211;", "-")
                .replace("&#8217;", "'")
                .replace("&#8220;", "\"")
                .replace("&#8221;", "\"");
        return s.replaceAll("\\s+", " ").trim();
    }
}
