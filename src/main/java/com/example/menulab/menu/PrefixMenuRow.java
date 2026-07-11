package com.example.menulab.menu;

public record PrefixMenuRow(
    String mId,
    String parentMId,
    String menuName,
    String url,
    int sortOrder,
    String useYn,
    int depth,
    boolean active
) {
}
