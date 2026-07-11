package com.example.menulab.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MenuService {

    private final MenuRepository menuRepository;
    private final PrefixMenuRules prefixMenuRules;

    public MenuService(MenuRepository menuRepository, PrefixMenuRules prefixMenuRules) {
        this.menuRepository = menuRepository;
        this.prefixMenuRules = prefixMenuRules;
    }

    public List<MenuRow> findParentRows() {
        return withParentDepth(menuRepository.findParentMenus());
    }

    public List<MenuNode> findParentTree() {
        return buildParentTree(findParentRows());
    }

    public List<PrefixMenuRow> findPrefixRows(String currentMId) {
        return menuRepository.findPrefixMenus().stream()
            .map(row -> new PrefixMenuRow(
                row.mId(),
                prefixMenuRules.getParentMId(row.mId()),
                row.menuName(),
                row.url(),
                row.sortOrder(),
                row.useYn(),
                prefixMenuRules.getDepth(row.mId()),
                prefixMenuRules.isActive(currentMId, row.mId())
            ))
            .sorted(Comparator.comparing(PrefixMenuRow::mId))
            .toList();
    }

    public List<MenuNode> findPrefixTree(String currentMId) {
        return buildPrefixTree(findPrefixRows(currentMId));
    }

    public List<MenuNode> findTreeFromParentRows() {
        return findParentTree();
    }

    @Transactional
    public void createParentMenu(MenuCreateRequest request) {
        menuRepository.insertParentMenu(request);
    }

    @Transactional
    public void updateParentMenu(MenuUpdateRequest request) {
        menuRepository.updateParentMenu(request);
    }

    @Transactional
    public void deleteParentMenu(Long id) {
        List<MenuRow> rows = menuRepository.findAllParentMenus();
        List<Long> ids = new ArrayList<>();
        collectParentFamilyIds(id, rows, ids);
        menuRepository.disableParentMenus(ids);
    }

    @Transactional
    public String createPrefixMenu(MenuCreateRequest request) {
        String parentMId = emptyToNull(request.parentMId());
        int lastSequence = parentMId == null
            ? menuRepository.findLastRootPrefixSequence()
            : menuRepository.findLastChildPrefixSequence(parentMId, prefixMenuRules.getDepth(parentMId));

        String nextMId = prefixMenuRules.createNextMId(parentMId, lastSequence);
        menuRepository.insertPrefixMenu(nextMId, request);
        return nextMId;
    }

    @Transactional
    public void updatePrefixMenu(MenuUpdateRequest request) {
        menuRepository.updatePrefixMenu(request);
    }

    @Transactional
    public void deletePrefixMenu(String mId) {
        menuRepository.disablePrefixMenuFamily(prefixMenuRules.childLikePattern(mId));
    }

    public List<String> parentTrace() {
        List<String> lines = new ArrayList<>();
        walkTrace(findParentTree(), "ROOT", lines);
        return lines;
    }

    public List<String> prefixTrace(String currentMId) {
        List<String> lines = new ArrayList<>();
        walkTrace(findPrefixTree(currentMId), "ROOT", lines);
        return lines;
    }

    private List<MenuRow> withParentDepth(List<MenuRow> rows) {
        return rows.stream()
            .map(row -> new MenuRow(
                row.id(),
                row.parentId(),
                row.menuName(),
                row.url(),
                row.sortOrder(),
                row.useYn(),
                getParentDepth(row, rows)
            ))
            .toList();
    }

    private int getParentDepth(MenuRow row, List<MenuRow> rows) {
        int depth = 1;
        Long parentId = row.parentId();

        while (parentId != null) {
            Long currentParentId = parentId;
            MenuRow parent = rows.stream()
                .filter(item -> Objects.equals(item.id(), currentParentId))
                .findFirst()
                .orElse(null);

            if (parent == null) {
                break;
            }

            depth++;
            parentId = parent.parentId();
        }

        return depth;
    }

    private List<MenuNode> buildParentTree(List<MenuRow> rows) {
        Map<Long, MenuNode> map = new LinkedHashMap<>();
        List<MenuNode> roots = new ArrayList<>();

        rows.forEach(row -> map.put(row.id(), new MenuNode(row)));

        for (MenuNode node : map.values()) {
            if (node.getParentId() == null) {
                roots.add(node);
            } else {
                MenuNode parent = map.get(node.getParentId());
                if (parent == null) {
                    roots.add(node);
                } else {
                    parent.getSubMenu().add(node);
                }
            }
        }

        return roots;
    }

    private List<MenuNode> buildPrefixTree(List<PrefixMenuRow> rows) {
        Map<String, MenuNode> map = new LinkedHashMap<>();
        List<MenuNode> roots = new ArrayList<>();

        rows.forEach(row -> map.put(row.mId(), new MenuNode(row)));

        for (MenuNode node : map.values()) {
            if (node.getParentMId() == null) {
                roots.add(node);
            } else {
                MenuNode parent = map.get(node.getParentMId());
                if (parent == null) {
                    roots.add(node);
                } else {
                    parent.getSubMenu().add(node);
                }
            }
        }

        return roots;
    }

    private void collectParentFamilyIds(Long id, List<MenuRow> rows, List<Long> ids) {
        ids.add(id);
        rows.stream()
            .filter(row -> Objects.equals(row.parentId(), id))
            .forEach(child -> collectParentFamilyIds(child.id(), rows, ids));
    }

    private void walkTrace(List<MenuNode> nodes, String parentName, List<String> lines) {
        for (MenuNode node : nodes) {
            lines.add("%srender(\"%s\") // parent: %s, depth: %d".formatted(
                "  ".repeat(Math.max(0, node.getDepth() - 1)),
                node.getMenuName(),
                parentName,
                node.getDepth()
            ));
            walkTrace(node.getSubMenu(), node.getMenuName(), lines);
        }
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
