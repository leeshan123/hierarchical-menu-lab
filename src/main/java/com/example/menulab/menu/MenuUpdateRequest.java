package com.example.menulab.menu;

public record MenuUpdateRequest(
    Long id,
    String mId,
    String menuName,
    String url,
    Integer sortOrder
) {
}
