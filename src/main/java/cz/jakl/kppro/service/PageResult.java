package cz.jakl.kppro.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;

import java.util.List;

/**
 * Jedna stránka výpisu pro prezentační vrstvu (ta nesmí záviset na Spring Data, viz ArchitectureTest).
 * {@code page} se čísluje od 0.
 */
public record PageResult<T>(List<T> items, int page, boolean hasNext) {

    /** Strop, aby posun v dotazu (strana × velikost) nepřetekl. */
    private static final int MAX_PAGE = 100_000;

    /** Požadavek na stránku; číslo z adresy mimo rozsah se ořízne. */
    static PageRequest request(int page, int size) {
        return PageRequest.of(Math.clamp(page, 0, MAX_PAGE), size);
    }

    static <T> PageResult<T> of(Slice<T> slice) {
        return new PageResult<>(slice.getContent(), slice.getNumber(), slice.hasNext());
    }

    public boolean hasPrevious() {
        return page > 0;
    }
}
