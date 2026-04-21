# Portfolio 산출물

**[📄 PORTFOLIO.pdf](./PORTFOLIO.pdf)** — 30페이지 기술 케이스 스터디 (A4, 한글)

## 구성

| 파일 | 역할 |
|---|---|
| `PORTFOLIO.md` | 본문 (Markdown 원본, GitHub 에서 바로 읽기 가능) |
| `PORTFOLIO.pdf` | 위 MD 를 md-to-pdf 로 렌더링한 제출용 PDF |
| `portfolio.css` | 인쇄용 스타일 (A4, 헤더·푸터, 코드블록, 테이블) |
| `pdf-config.json` | md-to-pdf 설정 (여백, 페이지 번호 푸터) |

## 재생성

문서를 수정한 뒤 PDF 를 다시 만들려면:

```bash
cd docs/portfolio
npx md-to-pdf PORTFOLIO.md --config-file pdf-config.json
```

첫 실행 때만 md-to-pdf 의 puppeteer 가 Chromium 을 받아오므로 ~1분 소요.

## 목차 요약

1. Executive Summary — 무엇을, 지표, 공고 매칭
2. 문제 정의 — 채용공고 분해
3. M1. ERD 설계 7원칙
4. M3–M4. 예산·지출 + committed 선점
5. M5. 복식부기 3중 방어
6. M6. Spring Batch chunk (감가상각)
7. M7·M11. Spring Batch tasklet (월마감·연결산)
8. M8 + @PreAuthorize (JWT + 메서드 권한)
9. M9–M10. 프론트엔드 + CI
10. 실전 트러블슈팅 (CI가 잡은 버그)
11. 회고
12. 부록 (API 카탈로그, 커밋, 실행법)
