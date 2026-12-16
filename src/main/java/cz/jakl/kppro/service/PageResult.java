package cz.jakl.kppro.service;

import org.springframework.data.domain.Slice;

import java.util.List;

/**
 * Jedna stránka výpisu pro prezentační vrstvu (ta nesmí záviset na Spring Data, viz ArchitectureTest).
 * {@code page} se čísluje od 0.
 */
public record PageResult<T>(List<T> items, int page, boolean hasNext) {

    static <T> PageResult<T> of(Slice<T> slice) {
        return new PageResult<>(slice.getContent(), slice.getNumber(), slice.hasNext());
    }

    public boolean hasPrevious() {
        return page > 0;
    }
}
