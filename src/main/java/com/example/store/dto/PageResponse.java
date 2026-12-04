package com.example.store.dto;

import org.springframework.data.domain.Page;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Consistent pagination envelope used by collection endpoints. */
public class PageResponse<T> {
    private final List<T> items;
    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;

    public PageResponse(List<T> items, int page, int size, long totalElements, int totalPages) {
        this.items = items; this.page = page; this.size = size;
        this.totalElements = totalElements; this.totalPages = totalPages;
    }
    public static <S,T> PageResponse<T> from(Page<S> source, Function<S,T> mapper) {
        return new PageResponse<>(source.getContent().stream().map(mapper).collect(Collectors.toList()),
                source.getNumber(), source.getSize(), source.getTotalElements(), source.getTotalPages());
    }
    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getTotalElements() { return totalElements; }
    public int getTotalPages() { return totalPages; }
}
