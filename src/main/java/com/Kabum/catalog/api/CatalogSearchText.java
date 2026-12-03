package com.Kabum.catalog.api;

import java.text.Normalizer;
import static com.Kabum.catalog.api.CatalogRequestException.invalid;

public final class CatalogSearchText {
    private CatalogSearchText() {}

    public static String normalize(String value) {
        if (value == null) return null;
        if (value.length() > 512) throw invalid("Pesquisa excede o tamanho permitido");
        String text = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .replace('\uFEFF', ' ').replaceAll("(?U)\\s+", " ").strip();
        if (text.codePoints().anyMatch(c -> Character.isISOControl(c)
            || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE)) {
            throw invalid("Pesquisa contém caracteres de controle");
        }
        if (text.codePointCount(0, text.length()) > 120 || !text.isEmpty() && text.split(" ").length > 8) {
            throw invalid("Pesquisa aceita até 120 caracteres e oito termos");
        }
        return text.isEmpty() ? null : text;
    }
}
