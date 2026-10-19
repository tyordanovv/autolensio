package com.autolendio.autolendio_analytics.adapter.out.email;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlToTextTest {

    @Test
    void keepsTextAndLinkTargetsDropsChrome() {
        String html = """
                <html><head><title>T</title><style>p{color:red}</style></head><body>
                <div style="display:none;max-height:0;">Preview text&#847;&zwnj;&nbsp;&#847;&zwnj;&nbsp;</div>
                <h1>Нова парола</h1>
                <p>Здравейте, Иван!<br>Линкът важи 1&nbsp;час &amp; работи веднъж.</p>
                <!--[if mso]><v:roundrect href="https://x/reset"><center>Задайте нова парола</center></v:roundrect><![endif]-->
                <!--[if !mso]><!--><a href="https://x/reset?a=1&amp;b=2">Задайте нова парола</a><!--<![endif]-->
                <p><a href="mailto:support@autolensio.com">support@autolensio.com</a></p>
                </body></html>
                """;

        String text = HtmlToText.convert(html);

        assertFalse(text.contains("Preview text"), "the preheader is not content");
        assertFalse(text.contains("p{color"));
        assertTrue(text.startsWith("Нова парола\n"));
        assertTrue(text.contains("Здравейте, Иван!\nЛинкът важи 1 час & работи веднъж."));
        assertTrue(text.contains("Задайте нова парола (https://x/reset?a=1&b=2)"));
        assertEquals(1, text.split("Задайте нова парола", -1).length - 1, "the Outlook VML copy is dropped");
        assertTrue(text.contains("support@autolensio.com"));
        assertFalse(text.contains("mailto:"));
        assertFalse(text.contains("\n\n\n"));
    }
}
