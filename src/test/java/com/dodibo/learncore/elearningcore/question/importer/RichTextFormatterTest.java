package com.dodibo.learncore.elearningcore.question.importer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.dodibo.learncore.elearningcore.question.importer.RichTextFormatter.toHtml;
import static org.assertj.core.api.Assertions.assertThat;

class RichTextFormatterTest {

    @Test
    void formulaBecomesMathSpanWithTightDecimalCommas() {
        assertThat(toHtml("Soit $1 + \\frac{20}{100} = 1,20$ donc +20 %"))
                .isEqualTo("<p>Soit <span class=\"math-tex\">\\(1 + \\frac{20}{100} = 1{,}20\\)</span> donc +20 %</p>");
    }

    @Test
    void displayAndLatexDelimitersAreSupported() {
        assertThat(toHtml("$$x^2$$")).isEqualTo("<p><span class=\"math-tex\">\\[x^2\\]</span></p>");
        assertThat(toHtml("\\(x\\) et \\[y\\]")).isEqualTo(
                "<p><span class=\"math-tex\">\\(x\\)</span> et <span class=\"math-tex\">\\[y\\]</span></p>");
    }

    @ParameterizedTest
    @ValueSource(strings = {"entre $5 et $10", "un prix de 120 $ ou 150 $", "un seul $ ici"})
    void pricesAreNotFormulas(String text) {
        assertThat(toHtml(text)).isEqualTo("<p>" + text + "</p>");
    }

    @Test
    void markupIsEscapedEverywhere() {
        assertThat(toHtml("<img src=x onerror=alert(1)> l'élève & $a < b</span><script>$"))
                .isEqualTo("<p>&lt;img src=x onerror=alert(1)&gt; l'élève &amp; "
                        + "<span class=\"math-tex\">\\(a &lt; b&lt;/span&gt;&lt;script&gt;\\)</span></p>");
    }

    @Test
    void eachLineIsAParagraph() {
        assertThat(toHtml("un\r\n\r\ndeux")).isEqualTo("<p>un</p><p>deux</p>");
        assertThat(toHtml("  ")).isNull();
    }
}
