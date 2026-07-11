# Hierarchical Menu Modeling Lab

> 데이터베이스의 평면적인 메뉴 행을 계층형 메뉴로 바꾸는 과정을 직접 구현하며, `parentId`, 코드 prefix, `tree/subMenu`가 각각 어떤 책임을 가지는지 비교하기 위해 만든 학습 프로젝트입니다.

## 프로젝트를 만든 이유

다단계 메뉴 화면에서는 `depth1.subMenu`, `depth2.subMenu`처럼 이미 완성된 트리를 순회하는 코드가 자주 보입니다. 하지만 화면 코드만 보면 그 앞에서 일어난 과정을 놓치기 쉽습니다.

- 메뉴의 부모·자식 관계는 DB에 어떤 형태로 저장되는가?
- 평면 조회 결과는 Java에서 어떻게 트리가 되는가?
- `0101010000` 같은 계층형 코드는 depth와 부모를 어떻게 표현하는가?
- 현재 메뉴의 상위 경로는 어떤 규칙으로 활성화할 수 있는가?
- 고정 3-depth 렌더링과 재귀 렌더링은 언제 유리한가?

이 질문에 답하기 위해 같은 가상 상품 메뉴를 두 가지 DB 모델로 저장하고, 하나의 `MenuNode.subMenu` 트리로 변환해 Thymeleaf 화면에서 비교했습니다. 생성·수정·논리 삭제까지 직접 실행할 수 있어 조회 구조뿐 아니라 계층형 데이터의 변경 비용도 함께 확인할 수 있습니다.

## 비교한 세 가지 관점

| 관점 | 계층을 표현하는 방법 | 장점 | 고려할 점 |
| --- | --- | --- | --- |
| `parentId` | 각 행이 부모의 PK를 `parent_id`로 참조 | 구조가 직관적이고 메뉴 이동·확장에 유연함 | depth와 전체 하위 트리를 별도로 계산해야 함 |
| `mId` prefix | `01 / 01 / 01`처럼 코드 구간에 경로를 포함 | 코드만으로 depth·부모·활성 경로를 계산하기 쉬움 | 코드 규칙과 최대 depth가 스키마 제약이 됨 |
| `tree/subMenu` | Java 객체가 자식 `List<MenuNode>`를 소유 | 템플릿에서 계층을 자연스럽게 순회할 수 있음 | DB 저장 모델이 아니라 조회 결과를 화면용으로 가공한 구조임 |

`tree/subMenu`는 세 번째 테이블 설계가 아닙니다. 이 프로젝트에서는 `parentId` 또는 prefix 행을 조회한 뒤 두 방식 모두 같은 화면 모델로 변환합니다.

## 전체 구조와 데이터 흐름

```mermaid
flowchart LR
    Browser["Browser"] --> Controller["MenuController"]
    Controller --> Service["MenuService"]
    Service --> Repository["MenuRepository / JdbcTemplate"]
    Repository --> H2["H2 in-memory DB"]
    H2 --> Rows["flat rows"]
    Rows --> Rules["depth · parent · active 계산"]
    Rules --> Tree["MenuNode.subMenu tree"]
    Tree --> Model["Spring MVC Model"]
    Model --> View["Thymeleaf templates"]
```

```text
parent_menu / prefix_menu
        ↓ SQL 조회
MenuRow / PrefixMenuRow
        ↓ 관계 계산 및 Map 기반 조립
List<MenuNode>
        ↓ model.addAttribute("menus", ...)
고정 3-depth 또는 재귀 Thymeleaf 렌더링
```

## 핵심 구현

### 1. `parentId` 방식

`parent_menu`는 각 메뉴가 자신의 부모 PK를 저장하는 인접 목록(adjacency list) 구조입니다.

```text
id=1, parent_id=null  상품
id=2, parent_id=1     의류
id=3, parent_id=2     상의
```

서비스는 부모를 따라 올라가며 depth를 계산하고, 다음 두 단계로 트리를 조립합니다.

1. 모든 행을 `Map<id, MenuNode>`로 변환합니다.
2. root는 별도 목록에 넣고, 나머지는 부모 노드의 `subMenu`에 연결합니다.

삭제 연습에서는 대상과 모든 하위 메뉴 ID를 재귀적으로 모은 뒤 `use_yn='N'`으로 변경합니다. 물리 삭제 없이 조회 결과에서 메뉴 계층이 사라지는 과정을 확인할 수 있습니다.

### 2. `mId` prefix 방식

`prefix_menu`는 10자리 `m_id`의 앞 6자리를 2자리씩 나누어 최대 3-depth 경로를 표현합니다.

```text
0100000000  상품                    depth 1
0101000000  상품 > 의류             depth 2
0101010000  상품 > 의류 > 상의      depth 3
```

[`PrefixMenuRules`](src/main/java/com/example/menulab/menu/PrefixMenuRules.java)는 다음 규칙을 한곳에서 담당합니다.

- `00`이 아닌 코드 구간으로 depth 계산
- 현재 코드의 뒤쪽 구간을 `0`으로 채워 부모 `mId` 계산
- 현재 메뉴와 각 depth의 prefix를 비교해 활성 경로 계산
- 형제의 마지막 순번 다음 값으로 새 `mId` 생성
- `LIKE '0101%'` 형태의 하위 메뉴 논리 삭제 패턴 생성

### 3. `tree/subMenu`와 두 가지 렌더링

[`MenuService`](src/main/java/com/example/menulab/menu/MenuService.java)는 두 저장 모델의 평면 행을 [`MenuNode`](src/main/java/com/example/menulab/menu/MenuNode.java) 트리로 바꿉니다.

화면에서는 같은 트리를 두 방식으로 출력합니다.

- **고정 3-depth 반복문**: depth별 마크업을 다르게 제어하기 쉽지만, depth가 늘면 템플릿도 수정해야 합니다.
- **재귀 fragment**: [`menu-tree.html`](src/main/resources/templates/menus/fragments/menu-tree.html)이 자식 노드를 다시 호출하므로 depth 증가에 유연합니다.

### 4. SQL과 MyBatis 전환 관점

실행 코드는 SQL 결과를 바로 관찰하기 쉽도록 `JdbcTemplate`으로 구현했습니다. MyBatis 의존성이나 Mapper XML은 런타임에 포함하지 않았습니다.

대신 [`mybatis-sql-notes.md`](mybatis-sql-notes.md)에 현재 조회·생성·수정·논리 삭제 SQL을 MyBatis Mapper 형태로 옮긴 예시를 정리했습니다. 따라서 다음 두 층을 분리해 학습할 수 있습니다.

```text
현재 실행 경로: Controller → Service → JdbcTemplate Repository → H2
전환 참고 경로: Controller → Service → MyBatis Mapper → Database
```

## 구현 파일 지도

| 파일 | 역할 |
| --- | --- |
| [`MenuController.java`](src/main/java/com/example/menulab/menu/MenuController.java) | 학습 화면 라우팅과 메뉴 생성·수정·삭제 요청 처리 |
| [`MenuService.java`](src/main/java/com/example/menulab/menu/MenuService.java) | depth 계산, 평면 목록의 트리 변환, 하위 메뉴 수집, 트랜잭션 경계 |
| [`MenuRepository.java`](src/main/java/com/example/menulab/menu/MenuRepository.java) | `JdbcTemplate` 기반 조회·저장·논리 삭제 SQL |
| [`PrefixMenuRules.java`](src/main/java/com/example/menulab/menu/PrefixMenuRules.java) | prefix depth·부모·active·다음 코드·삭제 패턴 규칙 |
| [`MenuRow.java`](src/main/java/com/example/menulab/menu/MenuRow.java) / [`PrefixMenuRow.java`](src/main/java/com/example/menulab/menu/PrefixMenuRow.java) | 두 테이블의 평면 조회 모델 |
| [`MenuNode.java`](src/main/java/com/example/menulab/menu/MenuNode.java) | 템플릿에 전달할 공통 계층형 화면 모델 |
| [`schema.sql`](src/main/resources/schema.sql) / [`data.sql`](src/main/resources/data.sql) | H2 테이블과 가상 상품·고객센터 메뉴 데이터 |
| [`templates/menus`](src/main/resources/templates/menus) | 방식별 조회·비교·CRUD 데모 화면 |
| [`menu.css`](src/main/resources/static/css/menu.css) | Spring Boot 데모 화면의 반응형 스타일 |
| [`index.html`](index.html) / [`app.js`](app.js) / [`styles.css`](styles.css) | 서버 없이 `parentId` 평면 목록과 트리 변환을 체험하는 독립 정적 데모 |
| [`menu-depth-study-design.md`](menu-depth-study-design.md) | 설계 배경, 알고리즘, JSP·Thymeleaf 연결을 정리한 학습 노트 |
| [`mybatis-sql-notes.md`](mybatis-sql-notes.md) | MyBatis Mapper로 전환할 때의 SQL 참고 자료 |
| [`RUN_AND_STUDY.md`](RUN_AND_STUDY.md) | 화면별 확인 순서와 직접 수행할 실습 미션 |

## 화면 구성

| URL | 확인할 내용 |
| --- | --- |
| `/menus` | 프로젝트 학습 홈과 방식별 진입점 |
| `/menus/parent` | `parent_id` 평면 행, Java 변환 trace, 완성된 트리 비교 |
| `/menus/prefix?currentMId=0101010000` | prefix 기반 depth·부모·active 계산 |
| `/menus/tree` | 고정 3-depth 출력과 재귀 fragment 출력 비교 |
| `/menus/compare` | `parentId`, prefix, `tree/subMenu`의 책임 비교 |
| `/menus/admin` | 두 저장 방식의 생성·수정·하위 메뉴 논리 삭제 |
| `/h2-console` | 메모리 DB의 테이블과 SQL 결과 직접 확인 |

## 실행 방법

### 요구 사항

- JDK 17 이상
- Maven 3.6.3 이상

### Spring Boot 데모

프로젝트 루트에서 실행합니다.

```bash
mvn spring-boot:run
```

브라우저에서 [http://localhost:8080/menus](http://localhost:8080/menus)를 엽니다.

H2 Console 접속 정보:

```text
URL: http://localhost:8080/h2-console
JDBC URL: jdbc:h2:mem:menulab
User Name: sa
Password: 비워 둠
```

`application.yml`의 H2 Console과 빈 비밀번호는 로컬 학습용 메모리 DB 설정입니다.

### 테스트·패키징

```bash
mvn test
mvn clean package
java -jar target/menu-depth-lab-0.0.1-SNAPSHOT.jar
```

현재 별도의 자동화 테스트 클래스는 없으며, `mvn test`는 컴파일과 테스트 생명주기가 정상 수행되는지 확인합니다. 주요 화면 동작은 아래 데모 순서로 확인할 수 있습니다.

1. `/menus/parent`에서 평면 행과 트리 변환 trace를 비교합니다.
2. `/menus/prefix`에서 `상의 active`와 `FAQ active`를 전환합니다.
3. `/menus/tree`에서 고정 3-depth와 재귀 출력 결과를 비교합니다.
4. `/menus/admin`에서 같은 메뉴를 두 모델에 각각 생성한 뒤 수정·삭제합니다.
5. H2 Console에서 `parent_id`, `m_id`, `use_yn` 변화를 확인합니다.

### 독립 정적 데모

루트의 정적 데모는 Spring Boot와 DB 없이 브라우저 메모리에서 동작합니다.

```bash
python3 -m http.server 5500
```

브라우저에서 [http://localhost:5500](http://localhost:5500)을 열면 메뉴 추가·하위 메뉴 삭제, Flat/Tree 렌더링, 변환 trace와 JSON을 확인할 수 있습니다.

## 설계 선택과 한계

- H2는 메모리 모드이므로 애플리케이션을 재시작하면 CRUD 결과가 초기화됩니다.
- `parentId` depth 계산은 각 행마다 부모 목록을 다시 탐색하는 학습용 구현입니다. 데이터가 커지면 ID Map, 재귀 CTE, 캐시 등을 검토해야 합니다.
- 부모 관계가 유효하고 순환하지 않는다는 전제를 둡니다. 외래 키, cycle 검사, orphan 정책은 구현하지 않았습니다.
- prefix 코드는 2자리 구간과 최대 3-depth로 고정되어 있으며, 단계별 99개를 넘는 형제 메뉴와 코드 재배치 정책을 다루지 않습니다.
- prefix의 다음 순번 조회와 insert는 동시 생성 충돌을 제어하지 않습니다. 운영 환경이라면 unique 제약 위에서 잠금·재시도·별도 채번 전략이 필요합니다.
- prefix 조회는 `m_id` 순서에 초점을 맞추므로 별도의 `sort_order` 재정렬 동작은 구현하지 않았습니다.
- 삭제는 `use_yn='N'` 논리 삭제만 제공하며 복구, 감사 이력, 권한 확인은 구현하지 않았습니다.
- `/menus/admin`과 H2 Console은 인증 없는 로컬 학습 화면입니다. 외부에 공개하는 관리 기능으로 사용할 수 없습니다.
- MyBatis 예시는 전환 참고 문서이며 실제 Mapper 실행 검증 대상은 아닙니다.

## 데이터와 설정 범위

- 상품·고객센터 메뉴는 구조 비교를 위해 만든 가상 샘플입니다.
- 실제 사용자 데이터, 외부 서비스 주소, API 키, 토큰, 운영 DB 접속 정보는 포함하지 않습니다.
- 프로젝트의 접속 정보는 `localhost`와 메모리 H2 전용입니다.

## 배운 점

1. 계층형 화면도 DB에서는 평면 행으로 시작하며, 저장 모델과 화면 모델의 책임을 분리해야 한다.
2. `parentId`는 변경에 유연하고, prefix 코드는 경로 판별에 편리하지만 코드 체계 자체가 제약이 된다.
3. `Map<id, node>`를 먼저 만들면 평면 목록을 부모·자식 트리로 선형 조립할 수 있다.
4. active 상태는 UI 속성이지만, 어떤 식별자 규칙을 선택했는지에 따라 계산 방식이 달라진다.
5. 고정 depth 템플릿은 단계별 표현에, 재귀 템플릿은 구조 확장에 유리하다.
6. 동일한 SQL이라도 `JdbcTemplate`과 MyBatis의 책임 경계를 비교하면 Repository와 Mapper 설계를 더 명확히 이해할 수 있다.

이 실습을 통해 메뉴를 단순한 중첩 HTML이 아니라 **저장 규칙 → 관계 계산 → 트리 조립 → 화면 렌더링**으로 이어지는 하나의 데이터 파이프라인으로 이해하게 되었습니다.
