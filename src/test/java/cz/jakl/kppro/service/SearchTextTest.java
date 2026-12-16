package cz.jakl.kppro.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchTextTest {

    @Test
    void blankTextMeansNoFilter() {
        assertThat(SearchText.pattern(null)).isNull();
        assertThat(SearchText.pattern("  ")).isNull();
    }

    @Test
    void textIsTrimmedLowercasedAndWildcardsAreLiteral() {
        assertThat(SearchText.pattern(" Káča ")).isEqualTo("%káča%");
        assertThat(SearchText.pattern("50%_a\\b")).isEqualTo("%50\\%\\_a\\\\b%");
    }
}
