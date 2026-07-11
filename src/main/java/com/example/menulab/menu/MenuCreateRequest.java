package com.example.menulab.menu;

public record MenuCreateRequest(
    Long parentId,
    String parentMId,
    String menuName,
    String url,
    Integer sortOrder
) {
}
