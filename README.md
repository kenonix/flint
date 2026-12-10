# Flint

OpenWork 스타일의 미니멀하고 고밀도인 디자인 언어를 적용한, Zed처럼 가볍고 빠른 **Android & Linux 크로스플랫폼 IDE**.

- **UI / 플랫폼 레이어**: Kotlin Multiplatform + Compose Multiplatform (Skia)
- **고성능 코어 엔진**: Rust 멀티스레드 워크스페이스 (`core/`)

## 프로젝트 구조

```text
flint/
├── core/                   # Rust Workspace (flint-core)
│   ├── flint-buffer/       # Rope 기반 텍스트 버퍼, 편집, Undo
│   ├── flint-syntax/       # 구문 강조 스팬 모델 (Tree-sitter 연동 예정)
│   ├── flint-search/       # 병렬 파일/텍스트 검색 (rayon + nucleo 연동 예정)
│   ├── flint-lsp/          # 비동기 LSP 클라이언트 인터페이스
│   ├── flint-git/          # Git 상태/Diff 모델 (gix 연동 예정)
│   ├── flint-pty/          # 내장 터미널 PTY 인터페이스
│   └── flint-ffi/          # C-ABI / UniFFI 네이티브 브리지
└── app/                    # Kotlin Multiplatform (Gradle)
    ├── design-system/      # OpenWork 스타일 테마, 1px 보더, 칩, 팔레트
    ├── editor-view/        # Skia Canvas 기반 커스텀 에디터 뷰
    ├── shared/             # 반응형 IDE 셸, 상태 관리, Rust 브리지
    ├── desktopApp/         # Linux 데스크톱 진입점
    └── androidApp/         # Android 진입점
```

## 빌드 및 실행

### 1. Rust 코어 테스트 및 빌드
```bash
cd core
cargo test
cargo build --release
```

### 2. Linux 데스크톱 앱 실행
```bash
cd app
./gradlew :desktopApp:run
```

### 3. Android 디버그 APK 빌드
```bash
cd app
./gradlew :androidApp:assembleDebug
```
