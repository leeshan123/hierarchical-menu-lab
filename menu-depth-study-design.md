# 메뉴 Depth 학습 프로젝트 최종 설계안

## 1. 학습 목표

이 프로젝트의 목표는 단순히 메뉴 화면을 하나 만드는 것이 아니라, 실무에서 자주 만나는 메뉴 구조를 스스로 읽고 만들 수 있게 되는 것이다.

특히 아래 실무 코드 패턴을 이해하는 것을 목표로 한다.

```jsp
<c:forEach var="depth1" items="${menus}">
  <c:forEach var="depth2" items="${depth1.subMenu}">
    <c:forEach var="depth3" items="${depth2.subMenu}">
```

그리고 이런 active 처리도 이해한다.

```jsp
fn:substring(curMid, 0, 2) == fn:substring(depth1.mId, 0, 2)
fn:substring(curMid, 0, 4) == fn:substring(depth2.mId, 0, 4)
fn:substring(curMid, 0, 6) == fn:substring(depth3.mId, 0, 6)
```

최종적으로는 다음 질문에 답할 수 있어야 한다.

- 메뉴 데이터는 DB에 어떤 모양으로 저장되는가?
- DB에서 가져온 flat list를 Java에서 어떻게 tree로 바꾸는가?
- depth1, depth2, depth3 화면은 어떻게 만들어지는가?
- 현재 선택된 메뉴는 어떤 기준으로 active 처리되는가?
- parentId 방식과 mId prefix 방식은 무엇이 다른가?
- 실무 MyBatis 쿼리에서는 어떤 SQL을 짜야 하는가?

---

## 2. 기술 스택

학습용 프로젝트는 아래 조합으로 설계한다.

```text
Java 17
Spring Boot
Thymeleaf
H2 Database
JdbcTemplate
```

실무에서 MyBatis를 사용한다면 `JdbcTemplate`으로 먼저 SQL 결과를 눈으로 확인하고, 같은 SQL을 MyBatis mapper로 옮기는 방식이 좋다.

이 프로젝트에서는 다음 원칙으로 진행한다.

```text
DB 조회 감각 = MyBatis와 비슷하게 SQL 중심으로 학습
Java 가공 로직 = Service에서 직접 작성
화면 출력 = Thymeleaf에서 depth 구조 확인
```

---

## 3. 전체 메뉴 학습 범위

이 프로젝트에서 구현할 방식은 3가지다.

```text
1. parentId 방식
2. mId prefix 방식
3. tree/subMenu 방식
```

세 방식은 서로 완전히 분리된 것이 아니라 실무에서 자주 섞인다.

실무에서 자주 보이는 흐름은 아래와 같다.

```mermaid
flowchart LR
    A["DB 메뉴 테이블"] --> B["SQL로 flat list 조회"]
    B --> C["Java Service에서 tree/subMenu 변환"]
    C --> D["Controller에서 model에 menus 담기"]
    D --> E["JSP/Thymeleaf에서 depth1, depth2, depth3 출력"]
```

---

## 4. 방식 1: parentId 방식

### 개념

각 메뉴가 자신의 부모 메뉴 id를 가지고 있는 방식이다.

```text
상품
  의류
    상의
    하의
```

DB에는 아래처럼 저장한다.

| id | parent_id | menu_name | sort_order |
|---:|---:|---|---:|
| 1 | null | 상품 | 1 |
| 2 | 1 | 의류 | 1 |
| 3 | 2 | 상의 | 1 |
| 4 | 2 | 하의 | 2 |
| 5 | null | 고객센터 | 2 |
| 6 | 5 | FAQ | 1 |

### 테이블 설계

```sql
create table parent_menu (
    id bigint primary key,
    parent_id bigint,
    menu_name varchar(100) not null,
    url varchar(200),
    sort_order int not null,
    use_yn char(1) not null default 'Y'
);
```

### 조회 SQL

학습 초반에는 DB에서 tree를 만들려고 하지 않고 flat list로 가져온다.

```sql
select
    id,
    parent_id,
    menu_name,
    url,
    sort_order,
    use_yn
from parent_menu
where use_yn = 'Y'
order by
    coalesce(parent_id, id),
    parent_id nulls first,
    sort_order,
    id;
```

MyBatis로 옮기면 이런 모양이다.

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

### Java 핵심 로직

DB에서 가져온 flat list:

```text
[상품, 의류, 상의, 하의, 고객센터, FAQ]
```

Java에서 바꿀 tree:

```text
상품
  의류
    상의
    하의
고객센터
  FAQ
```

핵심 알고리즘:

```java
Map<Long, MenuNode> map = new LinkedHashMap<>();
List<MenuNode> roots = new ArrayList<>();

for (MenuRow row : rows) {
    map.put(row.id(), new MenuNode(row));
}

for (MenuNode node : map.values()) {
    if (node.parentId() == null) {
        roots.add(node);
    } else {
        map.get(node.parentId()).children().add(node);
    }
}
```

### 장점

- 가장 일반적인 메뉴 저장 방식이다.
- 메뉴 추가, 수정, 삭제가 이해하기 쉽다.
- 부모만 바꾸면 메뉴 이동이 가능하다.

### 단점

- depth를 바로 알 수 없어서 계산해야 한다.
- 화면에 뿌리려면 tree 변환 로직이 필요하다.
- 특정 메뉴의 모든 하위 메뉴를 SQL 한 번으로 가져오려면 재귀 쿼리가 필요할 수 있다.

---

## 5. 방식 2: mId prefix 방식

### 개념

메뉴 id 자체에 계층 정보를 넣는 방식이다.

실무 JSP에서 본 방식이 여기에 가깝다.

```text
0100000000 = 상품
0101000000 = 상품 > 의류
0101010000 = 상품 > 의류 > 상의
0101020000 = 상품 > 의류 > 하의
0200000000 = 고객센터
0201000000 = 고객센터 > FAQ
```

앞자리 규칙으로 depth를 판단한다.

```text
앞 2자리 = 1뎁스
앞 4자리 = 2뎁스
앞 6자리 = 3뎁스
```

### 테이블 설계

```sql
create table prefix_menu (
    m_id varchar(10) primary key,
    menu_name varchar(100) not null,
    url varchar(200),
    sort_order int not null,
    use_yn char(1) not null default 'Y'
);
```

### 샘플 데이터

```sql
insert into prefix_menu values ('0100000000', '상품', '/products', 1, 'Y');
insert into prefix_menu values ('0101000000', '의류', '/products/clothes', 1, 'Y');
insert into prefix_menu values ('0101010000', '상의', '/products/clothes/top', 1, 'Y');
insert into prefix_menu values ('0101020000', '하의', '/products/clothes/bottom', 2, 'Y');
insert into prefix_menu values ('0200000000', '고객센터', '/support', 2, 'Y');
insert into prefix_menu values ('0201000000', 'FAQ', '/support/faq', 1, 'Y');
```

### depth 계산 규칙

```java
int getDepth(String mId) {
    if (!mId.substring(4, 6).equals("00")) {
        return 3;
    }
    if (!mId.substring(2, 4).equals("00")) {
        return 2;
    }
    return 1;
}
```

### parent mId 계산 규칙

```java
String getParentId(String mId) {
    int depth = getDepth(mId);

    if (depth == 1) {
        return null;
    }

    if (depth == 2) {
        return mId.substring(0, 2) + "00000000";
    }

    return mId.substring(0, 4) + "000000";
}
```

예시:

```text
0101010000의 부모 = 0101000000
0101000000의 부모 = 0100000000
0100000000의 부모 = null
```

### active 처리

현재 메뉴가 `0101010000`이라면 active는 다음과 같이 잡는다.

```text
1뎁스 active: 01 == 01
2뎁스 active: 0101 == 0101
3뎁스 active: 010101 == 010101
```

Java 기준:

```java
boolean isDepth1Active(String currentMId, String menuMId) {
    return currentMId.substring(0, 2).equals(menuMId.substring(0, 2));
}

boolean isDepth2Active(String currentMId, String menuMId) {
    return currentMId.substring(0, 4).equals(menuMId.substring(0, 4));
}

boolean isDepth3Active(String currentMId, String menuMId) {
    return currentMId.substring(0, 6).equals(menuMId.substring(0, 6));
}
```

### 장점

- mId만 봐도 대략적인 위치를 알 수 있다.
- 현재 메뉴 active 처리에 유리하다.
- 관공서, 포털, 오래된 JSP 프로젝트에서 자주 보인다.

### 단점

- 코드 규칙을 모르면 이해하기 어렵다.
- 중간에 메뉴 순서를 바꾸거나 이동할 때 mId 재정리가 필요할 수 있다.
- depth가 늘어나면 규칙이 복잡해진다.

---

## 6. 방식 3: tree/subMenu 방식

### 개념

화면에서 쓰기 좋은 최종 구조다.

DB 저장 방식이라기보다는 Java Service에서 만들어 Controller와 화면으로 넘기는 구조다.

```java
public class MenuNode {
    private String id;
    private String menuName;
    private String url;
    private int depth;
    private boolean active;
    private List<MenuNode> subMenu = new ArrayList<>();
}
```

화면에서는 아래처럼 접근한다.

```html
menus
  depth1.subMenu
    depth2.subMenu
```

### 데이터 흐름

```mermaid
flowchart TD
    A["DB flat rows"] --> B["MenuRow DTO"]
    B --> C["MenuService"]
    C --> D["MenuNode tree"]
    D --> E["model.addAttribute(\"menus\", menus)"]
    E --> F["Thymeleaf/JSP에서 출력"]
```

### 화면 출력 방식 A: 고정 3뎁스

실무 JSP와 가장 비슷한 방식이다.

```html
<ul class="depth1">
  <li th:each="depth1 : ${menus}">
    <span th:text="${depth1.menuName}"></span>

    <ul class="depth2" th:if="${!#lists.isEmpty(depth1.subMenu)}">
      <li th:each="depth2 : ${depth1.subMenu}">
        <span th:text="${depth2.menuName}"></span>

        <ul class="depth3" th:if="${!#lists.isEmpty(depth2.subMenu)}">
          <li th:each="depth3 : ${depth2.subMenu}">
            <span th:text="${depth3.menuName}"></span>
          </li>
        </ul>
      </li>
    </ul>
  </li>
</ul>
```

장점:

- 처음 보기 쉽다.
- 1, 2, 3뎁스마다 HTML 구조를 다르게 만들기 쉽다.
- 퍼블리싱된 JSP와 잘 맞는다.

단점:

- 4뎁스가 생기면 화면 코드를 추가해야 한다.
- 중첩이 깊어질수록 코드가 길어진다.

### 화면 출력 방식 B: 재귀 렌더링

depth 제한 없이 출력하는 방식이다.

```text
render(menu)
  menu.subMenu가 있으면 다시 render(child)
```

장점:

- depth가 늘어나도 화면 코드가 크게 바뀌지 않는다.
- 트리 구조를 가장 자연스럽게 표현한다.

단점:

- 처음에는 이해하기 어렵다.
- depth별 디자인이 많이 다르면 오히려 복잡할 수 있다.

---

## 7. 최종 프로젝트 화면 설계

프로젝트에는 아래 화면을 만든다.

| URL | 목적 |
|---|---|
| `/menus` | 학습 홈 |
| `/menus/parent` | parentId 방식 보기 |
| `/menus/prefix` | mId prefix 방식 보기 |
| `/menus/tree` | tree/subMenu 방식 보기 |
| `/menus/compare` | 세 방식 비교 |
| `/menus/admin` | 메뉴 생성, 수정, 삭제 연습 |

### `/menus/parent`

보여줄 내용:

- DB flat list
- parentId 관계
- Java에서 만든 tree 결과
- 화면에 출력된 메뉴

화면 구성:

```text
[왼쪽] DB 조회 결과
[가운데] Java tree 변환 결과
[오른쪽] 실제 메뉴 화면
```

### `/menus/prefix`

보여줄 내용:

- mId 목록
- mId 앞자리 규칙
- 계산된 depth
- 계산된 parent mId
- active 처리 결과

예시 현재 메뉴:

```text
currentMId = 0101010000
```

active 결과:

```text
상품 active
의류 active
상의 active
```

### `/menus/tree`

보여줄 내용:

- tree/subMenu JSON 느낌의 구조
- 고정 3뎁스 출력
- 재귀 출력

### `/menus/compare`

세 방식을 한 화면에서 비교한다.

```text
parentId 방식:
id, parentId로 관계를 만든다.

mId prefix 방식:
mId 앞자리로 관계를 추론한다.

tree/subMenu 방식:
화면 출력용으로 children을 가진다.
```

---

## 8. 메뉴 생성 학습 설계

퇴근 후 학습할 때는 처음부터 완벽한 관리자 페이지를 만들려고 하지 않는다.

아래 순서로 작은 기능을 하나씩 만든다.

### 1단계: 1뎁스 메뉴 생성

목표:

```text
상품
고객센터
```

parentId 방식:

```sql
insert into parent_menu (id, parent_id, menu_name, url, sort_order, use_yn)
values (?, null, ?, ?, ?, 'Y');
```

mId prefix 방식:

```text
0100000000
0200000000
```

생성 규칙:

```text
가장 큰 1뎁스 코드 + 1
01 -> 02 -> 03
```

### 2단계: 2뎁스 메뉴 생성

목표:

```text
상품
  의류
  전자제품
```

parentId 방식:

```text
의류.parentId = 상품.id
```

mId prefix 방식:

```text
상품 = 0100000000
의류 = 0101000000
전자제품 = 0102000000
```

생성 규칙:

```text
부모 앞 2자리 + 다음 2뎁스 번호 + 000000
```

### 3단계: 3뎁스 메뉴 생성

목표:

```text
상품
  의류
    상의
    하의
```

parentId 방식:

```text
상의.parentId = 의류.id
하의.parentId = 의류.id
```

mId prefix 방식:

```text
의류 = 0101000000
상의 = 0101010000
하의 = 0101020000
```

생성 규칙:

```text
부모 앞 4자리 + 다음 3뎁스 번호 + 0000
```

### 4단계: 메뉴명 수정

처음에는 이름만 수정한다.

```sql
update parent_menu
set menu_name = ?
where id = ?;
```

```sql
update prefix_menu
set menu_name = ?
where m_id = ?;
```

### 5단계: 메뉴 삭제

학습용으로는 먼저 논리 삭제를 사용한다.

```sql
update parent_menu
set use_yn = 'N'
where id = ?;
```

하위 메뉴까지 같이 삭제하려면 Java에서 자식 메뉴를 찾아서 함께 `N` 처리한다.

prefix 방식은 하위 메뉴를 prefix로 찾을 수 있다.

```sql
update prefix_menu
set use_yn = 'N'
where m_id like '0101%';
```

---

## 9. 퇴근 후 학습 순서

하루에 전부 이해하려고 하지 말고 아래 순서대로 보면 좋다.

### Day 1: 메뉴는 결국 flat list라는 것 이해

할 일:

- H2에 메뉴 테이블 만들기
- 샘플 메뉴 insert 하기
- SQL로 전체 메뉴 조회하기

확인 질문:

- DB 결과는 왜 tree가 아니라 flat list인가?
- parent_id가 null이면 무슨 뜻인가?
- 2뎁스 메뉴는 어떤 값을 보고 부모를 알 수 있는가?

### Day 2: parentId를 tree로 바꾸기

할 일:

- `MenuRow` 만들기
- `MenuNode` 만들기
- `List<MenuRow>`를 `List<MenuNode>`로 변환하기

확인 질문:

- `Map<id, node>`를 왜 만드는가?
- root 메뉴는 어떻게 찾는가?
- 자식 메뉴는 어느 List에 들어가는가?

### Day 3: 화면에 depth1, depth2, depth3 출력하기

할 일:

- Thymeleaf에서 중첩 반복문 작성
- depth별 class 붙이기
- 메뉴가 없는 경우 처리하기

확인 질문:

- JSP의 `depth1.subMenu`와 Thymeleaf의 `depth1.subMenu`는 같은 개념인가?
- 4뎁스가 생기면 이 화면은 어떻게 바뀌어야 하는가?

### Day 4: mId prefix 방식 이해

할 일:

- `0100000000`, `0101000000`, `0101010000` 샘플 만들기
- Java에서 depth 계산하기
- parent mId 계산하기

확인 질문:

- 왜 `0101010000`은 3뎁스인가?
- 왜 `0101010000`의 부모는 `0101000000`인가?
- 현재 메뉴가 `0101010000`이면 왜 `0100000000`도 active인가?

### Day 5: 메뉴 생성 연습

할 일:

- 1뎁스 생성
- 2뎁스 생성
- 3뎁스 생성
- 생성 후 바로 tree 화면에서 확인

확인 질문:

- parentId 방식은 부모 선택이 왜 중요한가?
- prefix 방식은 다음 mId를 어떻게 계산해야 하는가?
- 잘못된 mId가 생기면 화면은 어떻게 깨지는가?

---

## 10. 구현 파일 구조

최종 프로젝트 구조는 아래처럼 잡는다.

```text
src/main/java/com/example/menulab
  MenuLabApplication.java

  menu/
    MenuController.java
    MenuService.java
    MenuRepository.java
    MenuRow.java
    MenuNode.java
    PrefixMenuRules.java
    MenuCreateRequest.java

src/main/resources
  application.yml
  schema.sql
  data.sql

  templates/menus
    index.html
    parent.html
    prefix.html
    tree.html
    compare.html
    admin.html
    fragments/menu-tree.html

  static/css
    menu.css
```

---

## 11. Controller 설계

```java
@Controller
@RequestMapping("/menus")
public class MenuController {

    @GetMapping
    public String index() {
        return "menus/index";
    }

    @GetMapping("/parent")
    public String parent(Model model) {
        model.addAttribute("rows", menuService.findParentRows());
        model.addAttribute("menus", menuService.findParentTree());
        return "menus/parent";
    }

    @GetMapping("/prefix")
    public String prefix(
        @RequestParam(defaultValue = "0101010000") String currentMId,
        Model model
    ) {
        model.addAttribute("rows", menuService.findPrefixRows(currentMId));
        model.addAttribute("menus", menuService.findPrefixTree(currentMId));
        model.addAttribute("currentMId", currentMId);
        return "menus/prefix";
    }

    @GetMapping("/tree")
    public String tree(Model model) {
        model.addAttribute("menus", menuService.findParentTree());
        return "menus/tree";
    }

    @GetMapping("/compare")
    public String compare(Model model) {
        model.addAttribute("parentMenus", menuService.findParentTree());
        model.addAttribute("prefixMenus", menuService.findPrefixTree("0101010000"));
        return "menus/compare";
    }
}
```

---

## 12. Repository 설계

JdbcTemplate으로 SQL을 직접 볼 수 있게 만든다.

```java
@Repository
public class MenuRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<MenuRow> findParentMenus() {
        return jdbcTemplate.query("""
            select id, parent_id, menu_name, url, sort_order, use_yn
            from parent_menu
            where use_yn = 'Y'
            order by sort_order, id
            """, rowMapper);
    }

    public List<PrefixMenuRow> findPrefixMenus() {
        return jdbcTemplate.query("""
            select m_id, menu_name, url, sort_order, use_yn
            from prefix_menu
            where use_yn = 'Y'
            order by m_id
            """, prefixRowMapper);
    }
}
```

MyBatis로 바꾸면 Repository 대신 Mapper interface와 XML을 둔다.

```java
@Mapper
public interface MenuMapper {
    List<MenuRow> selectParentMenus();
    List<PrefixMenuRow> selectPrefixMenus();
}
```

```xml
<mapper namespace="com.example.menulab.menu.MenuMapper">
    <select id="selectParentMenus" resultType="MenuRow">
        select id, parent_id, menu_name, url, sort_order, use_yn
        from parent_menu
        where use_yn = 'Y'
        order by sort_order, id
    </select>
</mapper>
```

---

## 13. 최종 이해 지도

아래 그림 하나만 머리에 남겨도 된다.

```mermaid
flowchart TD
    A["DB에는 보통 flat list로 저장"] --> B{"계층 판단 방식"}
    B --> C["parentId 방식<br/>id + parent_id"]
    B --> D["mId prefix 방식<br/>0101010000"]
    C --> E["Java에서 children/subMenu 붙이기"]
    D --> E
    E --> F{"화면 출력 방식"}
    F --> G["depth1/depth2/depth3 고정 출력"]
    F --> H["재귀 출력"]
    G --> I["실무 JSP 코드 이해"]
    H --> I
```

실무 코드를 다시 볼 때는 아래 순서로 보면 된다.

```text
1. menus는 flat인가 tree인가?
2. 하위 메뉴 필드 이름은 subMenu인가 children인가?
3. 현재 메뉴 id는 무엇인가? curMid? mId?
4. active는 parentId로 판단하는가, prefix로 판단하는가?
5. 화면은 3뎁스 고정인가, 재귀인가?
6. 메뉴 숨김, 새창 링크, 권한 조건 같은 부가 로직은 무엇인가?
```

이 순서로 보면 복잡한 JSP도 메뉴 구조와 부가 조건을 분리해서 읽을 수 있다.
