# MyBatis 전환 참고 SQL

이 프로젝트는 `JdbcTemplate`으로 구현되어 있지만, 실무 MyBatis에서는 아래 SQL을 Mapper XML로 옮기면 된다.

## parentId 방식 조회

```xml
<select id="selectParentMenus" resultType="MenuRow">
    select
        id,
        parent_id,
        menu_name,
        url,
        sort_order,
        use_yn
    from parent_menu
    where use_yn = 'Y'
    order by sort_order, id
</select>
```

Java Service에서 `id -> MenuNode` Map을 만들고 `parent_id` 기준으로 `subMenu`에 붙인다.

## parentId 방식 생성

```xml
<insert id="insertParentMenu" parameterType="MenuCreateRequest">
    insert into parent_menu (parent_id, menu_name, url, sort_order, use_yn)
    values (#{parentId}, #{menuName}, #{url}, #{sortOrder}, 'Y')
</insert>
```

## parentId 방식 수정

```xml
<update id="updateParentMenu" parameterType="MenuUpdateRequest">
    update parent_menu
    set menu_name = #{menuName},
        url = #{url},
        sort_order = #{sortOrder}
    where id = #{id}
</update>
```

## parentId 방식 삭제

학습 프로젝트는 Java에서 하위 id 목록을 모은 뒤 `foreach`로 논리 삭제한다.

```xml
<update id="disableParentMenus">
    update parent_menu
    set use_yn = 'N'
    where id in
    <foreach collection="ids" item="id" open="(" separator="," close=")">
        #{id}
    </foreach>
</update>
```

## mId prefix 방식 조회

```xml
<select id="selectPrefixMenus" resultType="PrefixMenuRow">
    select
        m_id,
        menu_name,
        url,
        sort_order,
        use_yn
    from prefix_menu
    where use_yn = 'Y'
    order by m_id
</select>
```

Java Service에서 `m_id` 앞자리로 depth, parentMId, active를 계산한다.

## mId prefix 방식 하위 메뉴 삭제

prefix 방식의 장점은 하위 메뉴를 `like`로 잡기 쉽다는 점이다.

```xml
<update id="disablePrefixFamily">
    update prefix_menu
    set use_yn = 'N'
    where m_id like #{likePattern}
</update>
```

예시:

```text
0101000000 삭제
likePattern = 0101%
상의 0101010000, 하의 0101020000까지 함께 삭제
```
