package com.example.menulab.menu;

public record MenuRow(
    Long id,
    Long parentId,
    String menuName,
    String url,
    int sortOrder,
    String useYn,
    int depth
) {
}
