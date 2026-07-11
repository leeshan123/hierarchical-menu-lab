package com.example.menulab.menu;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class MenuRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<MenuRow> parentRowMapper = this::mapParentRow;
    private final RowMapper<PrefixMenuRow> prefixRowMapper = this::mapPrefixRowWithoutComputedFields;

    public MenuRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<MenuRow> findParentMenus() {
        return jdbcTemplate.query("""
            select id, parent_id, menu_name, url, sort_order, use_yn
            from parent_menu
            where use_yn = 'Y'
            order by sort_order, id
            """, parentRowMapper);
    }

    public List<MenuRow> findAllParentMenus() {
        return jdbcTemplate.query("""
            select id, parent_id, menu_name, url, sort_order, use_yn
            from parent_menu
            order by sort_order, id
            """, parentRowMapper);
    }

    public List<PrefixMenuRow> findPrefixMenus() {
        return jdbcTemplate.query("""
            select m_id, menu_name, url, sort_order, use_yn
            from prefix_menu
            where use_yn = 'Y'
            order by m_id
            """, prefixRowMapper);
    }

    public void insertParentMenu(MenuCreateRequest request) {
        jdbcTemplate.update("""
            insert into parent_menu (parent_id, menu_name, url, sort_order, use_yn)
            values (?, ?, ?, ?, 'Y')
            """,
            request.parentId(),
            request.menuName(),
            request.url(),
            request.sortOrder() == null ? 1 : request.sortOrder()
        );
    }

    public void updateParentMenu(MenuUpdateRequest request) {
        jdbcTemplate.update("""
            update parent_menu
            set menu_name = ?, url = ?, sort_order = ?
            where id = ?
            """,
            request.menuName(),
            request.url(),
            request.sortOrder() == null ? 1 : request.sortOrder(),
            request.id()
        );
    }

    public void disableParentMenus(List<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }

        String placeholders = String.join(",", ids.stream().map(id -> "?").toList());
        jdbcTemplate.update(
            "update parent_menu set use_yn = 'N' where id in (" + placeholders + ")",
            ids.toArray()
        );
    }

    public void insertPrefixMenu(String mId, MenuCreateRequest request) {
        jdbcTemplate.update("""
            insert into prefix_menu (m_id, menu_name, url, sort_order, use_yn)
            values (?, ?, ?, ?, 'Y')
            """,
            mId,
            request.menuName(),
            request.url(),
            request.sortOrder() == null ? 1 : request.sortOrder()
        );
    }

    public void updatePrefixMenu(MenuUpdateRequest request) {
        jdbcTemplate.update("""
            update prefix_menu
            set menu_name = ?, url = ?, sort_order = ?
            where m_id = ?
            """,
            request.menuName(),
            request.url(),
            request.sortOrder() == null ? 1 : request.sortOrder(),
            request.mId()
        );
    }

    public void disablePrefixMenuFamily(String likePattern) {
        jdbcTemplate.update("""
            update prefix_menu
            set use_yn = 'N'
            where m_id like ?
            """, likePattern);
    }

    public int findLastRootPrefixSequence() {
        Integer value = jdbcTemplate.queryForObject("""
            select coalesce(max(cast(substring(m_id, 1, 2) as int)), 0)
            from prefix_menu
            where substring(m_id, 3, 8) = '00000000'
            """, Integer.class);
        return value == null ? 0 : value;
    }

    public int findLastChildPrefixSequence(String parentMId, int parentDepth) {
        Integer value;

        if (parentDepth == 1) {
            value = jdbcTemplate.queryForObject("""
                select coalesce(max(cast(substring(m_id, 3, 2) as int)), 0)
                from prefix_menu
                where substring(m_id, 1, 2) = ?
                  and substring(m_id, 5, 6) = '000000'
                  and m_id <> ?
                """, Integer.class, parentMId.substring(0, 2), parentMId);
        } else if (parentDepth == 2) {
            value = jdbcTemplate.queryForObject("""
                select coalesce(max(cast(substring(m_id, 5, 2) as int)), 0)
                from prefix_menu
                where substring(m_id, 1, 4) = ?
                  and substring(m_id, 7, 4) = '0000'
                  and m_id <> ?
                """, Integer.class, parentMId.substring(0, 4), parentMId);
        } else {
            throw new IllegalArgumentException("3뎁스 메뉴 아래에는 새 메뉴를 만들지 않습니다.");
        }

        return value == null ? 0 : value;
    }

    private MenuRow mapParentRow(ResultSet rs, int rowNum) throws SQLException {
        Long parentId = rs.getObject("parent_id", Long.class);
        return new MenuRow(
            rs.getLong("id"),
            parentId,
            rs.getString("menu_name"),
            rs.getString("url"),
            rs.getInt("sort_order"),
            rs.getString("use_yn"),
            0
        );
    }

    private PrefixMenuRow mapPrefixRowWithoutComputedFields(ResultSet rs, int rowNum) throws SQLException {
        return new PrefixMenuRow(
            rs.getString("m_id"),
            null,
            rs.getString("menu_name"),
            rs.getString("url"),
            rs.getInt("sort_order"),
            rs.getString("use_yn"),
            0,
            false
        );
    }
}
