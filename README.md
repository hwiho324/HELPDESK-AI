# SKALA HelpDesk AI

사내 규정 RAG, 실시간 주문 조회, 교환·환불 티켓, JDBC 대화 메모리, 안전·감사 Advisor와 SSE 화면을 하나로 조립하는 Spring AI 종합 실습입니다.

## 기술 기준

- Java 21
- Gradle 9.6.1
- Spring Boot 3.5.16
- Spring AI 1.1.8
- OpenAI `gpt-4o-mini` / `text-embedding-3-small`
- PostgreSQL 16 + PGvector

## 실행 준비

```bash
docker compose up -d
export OPENAI_API_KEY=발급받은_API_키
./gradlew bootRun
```

브라우저에서 <http://localhost:8080>을 열어 채팅 화면을 사용합니다.

실습 계정:

| 사용자 | 비밀번호 | 역할 |
|---|---|---|
| `user1` | `password` | USER |
| `user2` | `password` | USER |
| `admin` | `admin` | ADMIN |

## 데이터 보존

PGvector 문서, 주문·티켓, JDBC 대화 메모리는 `helpdesk-pgdata` Docker 볼륨에 저장됩니다. 애플리케이션이나 컨테이너를 재시작해도 유지됩니다.

```bash
docker compose down       # 데이터 유지
docker compose down -v    # 데이터까지 초기화
```

## 구현 단계

- [x] 프로젝트·PostgreSQL·PGvector·인증 기반
- [ ] 문서 인제스트와 검색 점검 API
- [ ] RAG 답변과 출처
- [ ] 주문·티켓 Tool과 승인 게이트
- [ ] JDBC 대화 메모리와 안전·감사 Advisor
- [ ] 구조화 REST 응답과 SSE
- [ ] 채팅 화면과 검증 시나리오

## 제출 자료 체크리스트

최종 구현 후 이 절에 실행 명령, 테스트 결과, 캡처 순서, ZIP 포함·제외 목록을 완성합니다.

