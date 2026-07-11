package com.example.menulab.menu;

import java.util.ArrayList;
import java.util.List;

public class MenuNode {

    private final String key;
    private final Long id;
    private final Long parentId;
    private final String mId;
    private final String parentMId;
    private final String menuName;
    private final String url;
    private final int sortOrder;
    private final int depth;
    private final boolean active;
    private final List<MenuNode> subMenu = new ArrayList<>();

    public MenuNode(MenuRow row) {
        this.key = String.valueOf(row.id());
        this.id = row.id();
        this.parentId = row.parentId();
        this.mId = null;
        this.parentMId = null;
        this.menuName = row.menuName();
        this.url = row.url();
        this.sortOrder = row.sortOrder();
        this.depth = row.depth();
        this.active = false;
    }

    public MenuNode(PrefixMenuRow row) {
        this.key = row.mId();
        this.id = null;
        this.parentId = null;
        this.mId = row.mId();
        this.parentMId = row.parentMId();
        this.menuName = row.menuName();
        this.url = row.url();
        this.sortOrder = row.sortOrder();
        this.depth = row.depth();
        this.active = row.active();
    }

    public String getKey() {
        return key;
    }

    public Long getId() {
        return id;
    }

    public Long getParentId() {
        return parentId;
    }

    public String getMId() {
        return mId;
    }

    public String getParentMId() {
        return parentMId;
    }

    public String getMenuName() {
        return menuName;
    }

    public String getUrl() {
        return url;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public int getDepth() {
        return depth;
    }

    public boolean isActive() {
        return active;
    }

    public List<MenuNode> getSubMenu() {
        return subMenu;
    }
}
