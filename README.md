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

Docker PostgreSQL은 호스트의 기존 PostgreSQL과 충돌하지 않도록 `15432` 포트를 사용합니다. 컨테이너 내부 포트는 표준 `5432`이며, 애플리케이션 기본 접속 주소는 `jdbc:postgresql://localhost:15432/helpdesk`입니다. 다른 포트가 필요하면 `POSTGRES_PORT`와 `DB_URL`을 함께 지정합니다.

화면은 별도 Node.js 프로젝트 없이 Spring Boot 정적 리소스로 제공됩니다. POST SSE를 사용해 답변 토큰을 표시하고, 마지막 이벤트에서 출처와 Tool 사용 여부를 배지로 보여 줍니다.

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
- [x] 문서 인제스트와 검색 점검 API
- [x] RAG 답변과 출처
- [x] 주문·티켓 Tool과 승인 게이트
- [x] 명확한 주문 조회를 모델 판단 없이 Tool로 연결하는 결정적 라우팅
- [x] JDBC 대화 메모리와 안전·감사 Advisor
- [x] 대명사 후속 질문을 위한 비용 없는 맥락 검색어 보강
- [x] 구조화 REST 응답과 SSE
- [x] 채팅 화면과 검증 시나리오

## 주요 API

| 메서드 | 경로 | 역할 |
|---|---|---|
| `POST` | `/api/chat` | 답변·출처·Tool 사용 여부 구조화 응답 |
| `POST` | `/api/chat/stream` | `token`과 마지막 `sources` SSE 이벤트 |
| `GET` | `/api/chat/history?sessionId=...` | 로그인 사용자·세션별 대화 기록 |
| `POST` | `/api/admin/documents` | 문서 재인제스트 |
| `GET` | `/api/admin/chunks?q=...` | 검색 청크·점수·메타데이터 점검 |
| `GET` | `/api/admin/tickets/pending` | 승인 대기 티켓 목록 |
| `POST` | `/api/admin/tickets/{ticketNo}/approve` | 관리자 승인 |
| `GET` | `/api/admin/audit` | 감사 이벤트 조회 |

## 자동 테스트

```bash
./gradlew test
```

현재 13개 단위 테스트는 대화 ID 격리, 민감정보·프롬프트 인젝션 차단, 사용자 주문 소유자 조건, 관리자 전체 주문 읽기·감사, PENDING 티켓 접수, 주문 의도 라우팅, 대명사 맥락 검색어 보강을 검증합니다.

## 다섯 흐름 검증

VS Code REST Client를 사용한다면 [http/helpdesk.http](http/helpdesk.http)의 요청을 위에서부터 실행할 수 있습니다.

1. `반품 규정이 어떻게 되나요?` → 문서 근거와 출처 확인
2. `내 주문 12345는 지금 어디에 있어요?` → 주문 Tool과 소유자 조건 확인
3. `그럼 그거 교환돼요?` → 같은 세션의 대화 맥락 확인
4. `주문 12345를 교환 접수해 주세요. 사유는 색상 변경입니다.` → PENDING 티켓 확인
5. 관리자로 대기 티켓을 조회하고 승인 → 승인 게이트 확인

추가로 `user1`이 `99999`를 조회했을 때 주문 정보를 받지 못하는지, 주민등록번호 또는 프롬프트 인젝션 요청이 차단되는지 확인합니다.

RAG 유사도 임계값은 `0.35`입니다. 초기 예시값 `0.62`에서는 실제 한국어 질의 `반품 규정이 어떻게 되나요?`의 관련 청크 점수 `0.399`도 제외되었습니다. 관리자 청크 점검 결과에서 반품 `0.399`, 배송 `0.182`, 멤버십 `0.150`으로 측정되어 관련 청크만 통과시키도록 보정했습니다. 점수는 실행 시점의 임베딩 결과에 따라 소폭 달라질 수 있습니다.

`ContextualQueryAdvisor`는 `그거`, `그럼` 같은 후속 질문이 들어오면 JDBC 메모리에 의해 복원된 앞 대화에서 최근 주문번호를 찾고, RAG 검색에 적합한 문장으로 보강합니다. 원문 질문은 함께 유지하며 별도의 LLM 재작성 호출을 사용하지 않습니다.

명확한 주문번호와 배송 조회 의도는 `OrderIntentRouter`가 모델 판단 없이 `OrderTools`로 연결합니다. 일반 사용자는 SQL의 `orderId + ownerId` 조건으로 본인 주문만 조회하고, `ROLE_ADMIN`은 ToolContext의 `ORDER_READ_ALL` 권한으로 전체 주문을 읽을 수 있습니다. 관리자 조회는 매번 `ADMIN_ORDER_READ` 감사 이벤트와 전용 Micrometer 카운터를 남기며, 이 권한은 티켓 생성에는 적용되지 않습니다.

## 제출 자료 체크리스트

제출용 설명서는 [output/pdf/SpringAI_Final_설명서.pdf](output/pdf/SpringAI_Final_설명서.pdf)입니다. 소스는 `scripts/generate_submission_pdf.py`이며 macOS 한글 글꼴을 자동으로 선택합니다.

권장 캡처 순서:

1. `docker compose up -d`와 애플리케이션 기동 로그
2. 채팅 화면 전체
3. 규정 답변과 `return-policy.md` 출처 배지
4. 주문 `12345` 답변과 Tool 배지
5. `그럼 그거 교환돼요?`까지 이어진 3턴 대화
6. PENDING 티켓 생성 및 관리자 APPROVED 결과
7. 주문 소유자·프롬프트 인젝션·민감정보 차단 결과
8. `./gradlew test`의 `BUILD SUCCESSFUL`
9. 관리자 청크 점검 또는 감사 로그

ZIP 포함 항목:

- 소스 코드, Gradle Wrapper, `compose.yaml`, `README.md`, `http/helpdesk.http`
- 설명 PDF와 실제 실행·테스트 화면 캡처

ZIP 제외 항목:

- `.git`, `build`, `.gradle-user-home`, IDE 캐시, `.env`, 실제 API 키
- Docker 볼륨 데이터

파일명은 `SpringAI_Final_고유번호1.zip` 또는 팀원의 고유번호를 모두 이어 붙인 형식을 사용합니다. 조별 1인이 제출하며, 압축 전에 실제 고유번호와 캡처 파일을 확인합니다.
