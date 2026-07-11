# 실행 방법과 학습 순서

## 실행

```bash
mvn spring-boot:run
```

브라우저에서 연다.

```text
http://localhost:8080/menus
```

H2 Console:

```text
http://localhost:8080/h2-console
JDBC URL: jdbc:h2:mem:menulab
User Name: sa
Password: 비워둠
```

## 학습 순서

1. `/menus/parent`

   `parent_menu` 테이블의 flat rows를 보고, Java에서 tree로 변환되는 trace를 본다.

2. `/menus/prefix`

   `0101010000` 같은 `mId`가 어떻게 depth, parent, active로 계산되는지 본다.

3. `/menus/tree`

   고정 3뎁스 출력과 재귀 출력의 차이를 비교한다.

4. `/menus/compare`

   parentId, prefix, tree/subMenu 방식이 각각 무엇을 책임지는지 정리한다.

5. `/menus/admin`

   parentId 방식과 prefix 방식으로 메뉴를 직접 생성, 수정, 삭제해본다.

## 퇴근 후 실습 미션

### 미션 1

parentId 방식에서 `상품 > 이벤트 > 여름기획전`을 만든다.

확인할 것:

- DB row의 parent_id가 어떻게 들어갔는가?
- tree 화면에서 depth가 어떻게 보이는가?

### 미션 2

prefix 방식에서 `상품 > 이벤트 > 여름기획전`을 만든다.

확인할 것:

- 새 mId가 어떤 규칙으로 생겼는가?
- 1뎁스, 2뎁스, 3뎁스의 앞자리가 어떻게 이어지는가?

### 미션 3

`/menus/prefix?currentMId=0101010000`과 `/menus/prefix?currentMId=0201000000`을 비교한다.

확인할 것:

- 어떤 메뉴가 active가 되는가?
- JSP의 `substring(curMid, 0, 2)` 방식과 어떻게 연결되는가?
