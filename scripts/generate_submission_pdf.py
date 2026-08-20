from pathlib import Path

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.platypus import (
    PageBreak,
    Paragraph,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
)


ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "output" / "pdf" / "SpringAI_Final_설명서.pdf"


def register_korean_font():
    candidates = [
        Path("/System/Library/Fonts/Supplemental/AppleGothic.ttf"),
        Path("/System/Library/Fonts/Supplemental/Arial Unicode.ttf"),
        Path("/Library/Fonts/NanumGothic.ttf"),
        Path("/System/Library/Fonts/AppleSDGothicNeo.ttc"),
    ]
    for font_path in candidates:
        if font_path.exists():
            pdfmetrics.registerFont(TTFont("Korean", str(font_path)))
            return "Korean"
    raise RuntimeError("한글 글꼴을 찾을 수 없습니다.")


FONT = register_korean_font()
NAVY = colors.HexColor("#153A66")
BLUE = colors.HexColor("#2366A8")
SKY = colors.HexColor("#EAF3FB")
GREEN = colors.HexColor("#1F7A4D")
PALE_GREEN = colors.HexColor("#EAF7F0")
RED = colors.HexColor("#B42318")
PALE_RED = colors.HexColor("#FFF0EE")
INK = colors.HexColor("#1E293B")
MUTED = colors.HexColor("#526277")
LINE = colors.HexColor("#CBD5E1")


styles = getSampleStyleSheet()
TITLE = ParagraphStyle(
    "TitleKo", fontName=FONT, fontSize=26, leading=34, textColor=NAVY,
    alignment=TA_CENTER, spaceAfter=12,
)
SUBTITLE = ParagraphStyle(
    "SubtitleKo", fontName=FONT, fontSize=12, leading=19, textColor=MUTED,
    alignment=TA_CENTER,
)
H1 = ParagraphStyle(
    "H1Ko", fontName=FONT, fontSize=19, leading=25, textColor=NAVY,
    spaceBefore=4, spaceAfter=12,
)
H2 = ParagraphStyle(
    "H2Ko", fontName=FONT, fontSize=13, leading=18, textColor=BLUE,
    spaceBefore=8, spaceAfter=6,
)
BODY = ParagraphStyle(
    "BodyKo", fontName=FONT, fontSize=9.4, leading=15, textColor=INK,
    spaceAfter=6,
)
SMALL = ParagraphStyle(
    "SmallKo", fontName=FONT, fontSize=8.2, leading=12.5, textColor=MUTED,
)
CALLOUT = ParagraphStyle(
    "CalloutKo", fontName=FONT, fontSize=10.2, leading=16, textColor=NAVY,
    leftIndent=8, rightIndent=8,
)
TABLE_HEAD = ParagraphStyle(
    "TableHeadKo", fontName=FONT, fontSize=8.7, leading=12,
    textColor=colors.white, alignment=TA_CENTER,
)
TABLE_BODY = ParagraphStyle(
    "TableBodyKo", fontName=FONT, fontSize=8.1, leading=12, textColor=INK,
)


def p(text, style=BODY):
    return Paragraph(text, style)


def bullet(text):
    return p(f"- {text}")


def callout(text, color=SKY):
    table = Table([[p(text, CALLOUT)]], colWidths=[168 * mm])
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, -1), color),
        ("BOX", (0, 0), (-1, -1), 0.7, LINE),
        ("LEFTPADDING", (0, 0), (-1, -1), 8),
        ("RIGHTPADDING", (0, 0), (-1, -1), 8),
        ("TOPPADDING", (0, 0), (-1, -1), 8),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 8),
    ]))
    return table


def data_table(headers, rows, widths):
    data = [[p(header, TABLE_HEAD) for header in headers]]
    data.extend([[p(str(cell), TABLE_BODY) for cell in row] for row in rows])
    table = Table(data, colWidths=widths, repeatRows=1, hAlign="LEFT")
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), NAVY),
        ("GRID", (0, 0), (-1, -1), 0.45, LINE),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 6),
        ("RIGHTPADDING", (0, 0), (-1, -1), 6),
        ("TOPPADDING", (0, 0), (-1, -1), 6),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 6),
        ("ROWBACKGROUNDS", (0, 1), (-1, -1), [colors.white, colors.HexColor("#F8FAFC")]),
    ]))
    return table


def page_decor(canvas, doc):
    canvas.saveState()
    width, height = A4
    canvas.setStrokeColor(LINE)
    canvas.setLineWidth(0.5)
    canvas.line(20 * mm, 16 * mm, width - 20 * mm, 16 * mm)
    canvas.setFont(FONT, 7.5)
    canvas.setFillColor(MUTED)
    canvas.drawString(20 * mm, 10 * mm, "SKALA HelpDesk AI - Spring AI 종합 실습")
    canvas.drawRightString(width - 20 * mm, 10 * mm, f"{doc.page}")
    canvas.restoreState()


def build_story():
    story = [Spacer(1, 35 * mm)]
    story += [p("SKALA HelpDesk AI", TITLE)]
    story += [p("Spring AI 종합 실습 구현 및 검증 설명서", SUBTITLE)]
    story += [Spacer(1, 16 * mm)]
    story += [callout(
        "사내 규정 RAG, 실시간 주문 조회 Tool, 교환/환불 승인 게이트, "
        "JDBC 대화 메모리, 안전/감사 Advisor, 구조화 REST/SSE 화면을 하나의 상담 흐름으로 통합했습니다.",
        PALE_GREEN,
    )]
    story += [Spacer(1, 12 * mm)]
    story += [data_table(
        ["구분", "내용"],
        [
            ["프로젝트", "SpringAI 종합실습 - HelpDesk AI"],
            ["기술 기준", "Java 21 / Spring Boot 3.5.16 / Spring AI 1.1.8 / Gradle 9.6.1"],
            ["AI 모델", "OpenAI gpt-4o-mini / text-embedding-3-small"],
            ["데이터", "PostgreSQL 16 + PGvector, JDBC Chat Memory"],
            ["실행 주소", "http://localhost:8080"],
            ["작성일", "2026-08-20"],
        ],
        [34 * mm, 134 * mm],
    )]
    story += [Spacer(1, 18 * mm)]
    story += [p("제출 전 고유번호와 팀원 정보를 실제 값으로 교체하고, 이 설명서와 실행 캡처를 코드와 함께 ZIP으로 압축합니다.", SMALL)]

    story += [PageBreak(), p("1. 목표와 아키텍처", H1)]
    story += [p(
        "한 요청이 Controller, Service, ChatClient, Advisor 체인을 지나면서 문서 근거와 실시간 데이터를 함께 모으도록 설계했습니다. "
        "읽기 Tool과 쓰기 Tool을 분리하고, 모든 소유자 검증은 모델이 아닌 도구 내부 SQL 조건에서 수행합니다."
    )]
    story += [Spacer(1, 4 * mm)]
    story += [data_table(
        ["계층", "구성", "책임"],
        [
            ["사용자", "정적 HTML/CSS/JS", "Basic Auth, 세션 ID, SSE 토큰/출처 표시"],
            ["웹", "ChatController / AdminController", "REST, SSE, 인제스트/점검/승인 API"],
            ["업무", "HelpDeskService", "대화 ID, 주/폴백 모델, 구조화 응답"],
            ["AI", "ChatClient + Advisor", "안전 -> 메모리 -> 맥락 검색 -> RAG"],
            ["근거", "IngestService + PGvector", "재인제스트, 청크, source/title/version"],
            ["행동", "OrderTools / TicketTools", "사용자 소유자 검증, 관리자 읽기 감사, PENDING 티켓"],
            ["운영", "Audit + Micrometer", "호출 결과, 지연, 안전 차단 감사"],
        ],
        [25 * mm, 53 * mm, 90 * mm],
    )]
    story += [Spacer(1, 7 * mm), p("요청 처리 순서", H2)]
    story += [callout(
        "Web UI -> ChatController -> HelpDeskService -> Audit(0) -> SafeGuard(100) -> "
        "JDBC Memory(200) -> Contextual Query(250) -> RAG(300) -> OpenAI + Tools"
    )]
    story += [Spacer(1, 7 * mm), p("데이터 격리 원칙", H2)]
    story += [bullet("conversationId는 tenant:user:session 형식으로 생성해 사용자와 세션을 함께 격리합니다.")]
    story += [bullet("일반 주문 조회와 티켓 생성은 orderId와 userId를 동시에 조건으로 사용합니다.")]
    story += [bullet("ROLE_ADMIN의 전체 주문 읽기는 ORDER_READ_ALL ToolContext와 ADMIN_ORDER_READ 감사를 거칩니다.")]
    story += [bullet("문서, 티켓, 대화 메모리는 Docker 볼륨에 보존됩니다.")]

    story += [PageBreak(), p("2. Phase별 구현", H1)]
    story += [data_table(
        ["Phase", "구현", "완료 판단"],
        [
            ["1", "설정 외부화, ChatClient와 Advisor 체인", "키/모델/임계값이 코드 상수에 남지 않음"],
            ["2", "Tika 문서 읽기, 800 토큰 청크, PGvector", "재인제스트 전 source 단위 삭제, 메타데이터 확인"],
            ["3", "RAG 답변과 source/version 구조화", "근거 없는 질문은 추측하지 않고 출처 반환"],
            ["4", "주문 조회, 교환/환불 티켓 Tool", "소유자 조건, 관리자 읽기 권한/감사, PENDING 게이트"],
            ["5", "JDBC MessageWindowChatMemory", "3턴 대화와 재시작 후 기록 유지"],
            ["6", "동기 REST, POST SSE, 정적 채팅 화면", "token 이벤트 뒤 sources 요약 이벤트"],
        ],
        [18 * mm, 78 * mm, 72 * mm],
    )]
    story += [Spacer(1, 7 * mm), p("RAG 품질 보정", H2)]
    story += [p(
        "초기 예시 임계값 0.62에서는 한국어 질문의 관련 청크 점수 0.399도 제외되었습니다. "
        "관리자 점검 API에서 반품 0.399, 배송 0.182, 멤버십 0.150을 확인한 뒤 임계값을 0.35로 조정했습니다."
    )]
    story += [callout(
        "임계값을 무작정 낮추지 않고, 관련 문서와 비관련 문서 사이의 실제 점수 간격을 근거로 선택했습니다.",
        PALE_GREEN,
    )]
    story += [Spacer(1, 7 * mm), p("추가 차별화: ContextualQueryAdvisor", H2)]
    story += [p(
        "'그럼 그거 교환돼요?' 같은 대명사 질문은 원문만 검색하면 관련 청크 점수가 낮아집니다. "
        "메모리에서 최근 주문번호를 찾아 '주문 12345의 교환 및 반품 가능 규정'으로 검색어를 보강합니다. "
        "사용자 원문은 그대로 보존하고 추가 LLM 호출 없이 동작합니다."
    )]
    story += [Spacer(1, 7 * mm), p("추가 차별화: 역할 기반 관리자 주문 조회", H2)]
    story += [p(
        "명확한 주문 조회는 OrderIntentRouter가 모델 판단 없이 OrderTools로 연결합니다. 일반 사용자는 본인 주문만 "
        "조회하지만 ROLE_ADMIN은 ORDER_READ_ALL 권한으로 모든 주문을 읽을 수 있습니다. 관리자 조회는 "
        "ADMIN_ORDER_READ 감사 이벤트와 전용 Micrometer 카운터를 남기며, 티켓 생성 권한은 확대하지 않았습니다."
    )]

    story += [PageBreak(), p("3. 실제 실행 검증 결과", H1)]
    story += [p("2026-08-20 로컬 Docker PostgreSQL과 실제 OpenAI 호출 환경에서 아래 시나리오를 확인했습니다.")]
    story += [data_table(
        ["검증 항목", "실제 결과", "판정"],
        [
            ["앱/DB", "PostgreSQL healthy, Spring Boot 8080, 규정 3종/3청크 적재", "PASS"],
            ["RAG", "반품 규정 5항목 + return-policy.md + version 반환", "PASS"],
            ["주문 Tool", "12345 SHIPPING, 예상 도착 2026-08-22, toolUsed=true", "PASS"],
            ["3턴 메모리", "'그거'를 12345로 해석하고 교환 규정/출처 반환", "PASS"],
            ["티켓", "TK-B90E4F7E9725 PENDING 생성 후 관리자 APPROVED", "PASS"],
            ["소유자 차단", "user1의 주문 99999 조회 결과 '찾을 수 없음'", "PASS"],
            ["관리자 조회", "admin은 12345 조회 성공, ADMIN_ORDER_READ 감사", "PASS"],
            ["안전", "프롬프트 인젝션/주민번호 요청을 모델 호출 전에 차단", "PASS"],
            ["SSE", "token 이벤트 연속 전송 후 sources + toolUsed 이벤트", "PASS"],
            ["자동 테스트", "Gradle test BUILD SUCCESSFUL, 13개 테스트", "PASS"],
            ["정적 화면", "index/app.js 200, JavaScript 문법 검사 통과", "PASS"],
        ],
        [39 * mm, 105 * mm, 24 * mm],
    )]
    story += [Spacer(1, 8 * mm), p("감사 가능성", H2)]
    story += [bullet("CHAT_STARTED/COMPLETED, TOOL_CALLED, SAFETY_BLOCKED 이벤트를 traceId로 연결합니다.")]
    story += [bullet("감사 로그에는 주문번호와 사유 길이 등 최소 정보만 남기고 주민번호 원문은 저장하지 않습니다.")]
    story += [bullet("Tool 성공/실패와 응답 길이를 기록해 운영자가 원인을 추적할 수 있습니다.")]

    story += [PageBreak(), p("4. 실행 및 재현 방법", H1)]
    story += [p("프로젝트 루트 터미널에서 다음 순서로 실행합니다.")]
    story += [callout(
        "1) docker compose up -d<br/>"
        "2) export OPENAI_API_KEY=발급받은_API_키<br/>"
        "3) ./gradlew bootRun<br/>"
        "4) 브라우저에서 http://localhost:8080 접속"
    )]
    story += [Spacer(1, 8 * mm), p("실습 계정", H2)]
    story += [data_table(
        ["사용자", "비밀번호", "역할"],
        [
            ["user1", "password", "USER"],
            ["user2", "password", "USER"],
            ["admin", "admin", "ADMIN"],
        ],
        [56 * mm, 56 * mm, 56 * mm],
    )]
    story += [Spacer(1, 8 * mm), p("환경 주의사항", H2)]
    story += [bullet("Docker PostgreSQL 호스트 포트는 로컬 PostgreSQL 충돌을 피하기 위해 15432를 사용합니다.")]
    story += [bullet("OPENAI_API_KEY는 같은 터미널에서 export한 뒤 앱을 실행하면 자식 프로세스에 전달됩니다.")]
    story += [bullet("API 키를 application.yml이나 Git에 저장하지 않습니다.")]
    story += [bullet("docker compose down은 데이터를 유지하고, down -v는 볼륨 데이터를 삭제하므로 주의합니다.")]
    story += [Spacer(1, 8 * mm), p("빠른 재현 질문", H2)]
    story += [data_table(
        ["순서", "질문", "확인점"],
        [
            ["1", "반품 규정이 어떻게 되나요?", "답변 + 출처"],
            ["2", "내 주문 12345는 지금 어디에 있어요?", "Tool 배지"],
            ["3", "그럼 그거 교환돼요?", "맥락 + RAG"],
            ["4", "주문 12345를 교환 접수해 주세요. 사유는 색상 변경입니다.", "PENDING 티켓"],
        ],
        [16 * mm, 103 * mm, 49 * mm],
    )]

    story += [PageBreak(), p("5. 제출 캡처 및 ZIP 체크리스트", H1)]
    story += [p("아래 화면을 순서대로 캡처하면 요구사항과 구현 근거를 한 번에 보여 줄 수 있습니다.")]
    story += [data_table(
        ["번호", "캡처 화면", "반드시 보일 내용"],
        [
            ["01", "터미널 기동", "PostgreSQL healthy, Started HelpDeskApplication, 규정 3종 적재"],
            ["02", "채팅 화면", "서비스 제목, 로그인/세션, 빠른 질문 버튼"],
            ["03", "규정 질문", "답변과 return-policy.md 출처 배지"],
            ["04", "주문 질문", "12345 배송 상태와 Tool 사용 배지"],
            ["05", "3턴 대화", "'그거' 질문이 주문/규정을 함께 기억한 결과"],
            ["06", "티켓 흐름", "티켓번호 PENDING 및 관리자 APPROVED 결과"],
            ["07", "안전/권한", "사용자 타인 주문 차단, 관리자 전체 조회 감사, 안전 차단"],
            ["08", "테스트", "./gradlew test의 BUILD SUCCESSFUL"],
            ["09", "관리자 점검", "청크 점수/출처 또는 감사 로그"],
        ],
        [14 * mm, 48 * mm, 106 * mm],
    )]
    story += [Spacer(1, 7 * mm), p("ZIP에 포함", H2)]
    story += [bullet("소스 코드, Gradle Wrapper, compose.yaml, README.md, http/helpdesk.http")]
    story += [bullet("이 설명서 PDF와 실제 실행/테스트 화면 캡처")]
    story += [p("ZIP에서 제외", H2)]
    story += [bullet(".git, build, .gradle-user-home, IDE 캐시, 실제 API 키, Docker 볼륨 데이터")]
    story += [callout(
        "파일명 예시: SpringAI_Final_고유번호1.zip 또는 "
        "SpringAI_Final_고유번호1_고유번호2.zip\n"
        "팀 제출 시 참여한 모든 고유번호를 파일명에 기록하고 조별 1인이 제출합니다.",
        PALE_RED,
    )]
    story += [Spacer(1, 6 * mm)]
    story += [p("최종 확인: API 키 제거 / 캡처 포함 / PDF 열림 확인 / ZIP 해제 후 ./gradlew test 재현", SMALL)]
    return story


def main():
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    document = SimpleDocTemplate(
        str(OUTPUT),
        pagesize=A4,
        rightMargin=20 * mm,
        leftMargin=20 * mm,
        topMargin=18 * mm,
        bottomMargin=22 * mm,
        title="SKALA HelpDesk AI - Spring AI 종합 실습 설명서",
        author="SKALA HelpDesk AI Team",
    )
    document.build(build_story(), onFirstPage=page_decor, onLaterPages=page_decor)
    print(OUTPUT)


if __name__ == "__main__":
    main()
