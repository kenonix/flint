package dev.flint.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val id: String) {
    System("system"),
    Korean("ko"),
    English("en"),
}

expect fun systemLanguageCode(): String

@Immutable
data class FlintStrings(
    // Top bar & status
    val linuxChipDefault: String,
    val save: String,
    val noFileOpen: String,
    val openQuickSearch: String,
    val explorer: String,
    val sync: String,
    val searchFilesPlaceholder: String,
    val noMatchingFiles: String,

    // Terminal & Problems
    val terminal: String,
    val problems: String,
    val clear: String,
    val copy: String,
    val newSession: String,
    val enterCommandPlaceholder: String,
    val send: String,
    val noProblems: String,

    // Settings
    val settingsTitle: String,
    val settingsSubtitle: String,
    val languageTitle: String,
    val languageSubtitle: String,
    val langSystem: String,
    val langKorean: String,
    val langEnglish: String,
    val multiContainerTitle: String,
    val multiContainerOnDesc: String,
    val multiContainerOffDesc: String,
    val enabled: String,
    val enableMultiContainer: String,
    val guiOutputTitle: String,
    val guiOutputSubtitle: String,
    val guiOff: String,
    val guiX11: String,
    val guiWebPreview: String,
    val gpuOn: String,
    val gpuOff: String,
    val x11Tip: String,
    val defaultPreviewUrl: String,

    // Linux Distro Picker
    val linuxEnvTitle: String,
    val linuxPerProjectSubtitle: String,
    val linuxSharedSubtitle: String,
    val prootReady: String,
    val prootMissing: String,
    val addCustomContainer: String,
    val cancelCustom: String,
    val customContainerHeader: String,
    val containerNamePlaceholder: String,
    val alpineTemplate: String,
    val ubuntuTemplate: String,
    val add: String,
    val active: String,
    val useContainer: String,
    val remove: String,
    val downloadAndInstall: String,
    val delete: String,

    // Project Picker
    val projectsTitle: String,
    val selectLocalFolderTitle: String,
    val projectsSubtitle: String,
    val selectFolderSubtitle: String,
    val savedProjectsTab: String,
    val addLocalFolderTab: String,
    val storagePermNotice: String,
    val grantStorageAccess: String,
    val refresh: String,
    val go: String,
    val upFolder: String,
    val newFolder: String,
    val addThisFolder: String,
    val newFolderPlaceholder: String,
    val create: String,
    val noSubfolders: String,
    val grantStorageToBrowse: String,

    // Preview
    val openBrowser: String,
    val desktopPreviewHint: String,
)

val EnglishStrings = FlintStrings(
    linuxChipDefault = "Linux",
    save = "Save",
    noFileOpen = "No file open",
    openQuickSearch = "Open Quick Search",
    explorer = "EXPLORER",
    sync = "Sync",
    searchFilesPlaceholder = "Search files in workspace...",
    noMatchingFiles = "No matching files",

    terminal = "TERMINAL",
    problems = "PROBLEMS (0)",
    clear = "Clear",
    copy = "Copy",
    newSession = "+ Session",
    enterCommandPlaceholder = "Enter command or stdin...",
    send = "Send",
    noProblems = "No problems detected in workspace.",

    settingsTitle = "Flint Settings",
    settingsSubtitle = "Language, containers, X11/OpenGL & Web/WebGL preview",
    languageTitle = "Language",
    languageSubtitle = "Choose display language (switches immediately).",
    langSystem = "System",
    langKorean = "한국어",
    langEnglish = "English",
    multiContainerTitle = "Custom & Per-Project Containers",
    multiContainerOnDesc = "ON: Add custom URL/local containers & bind containers per project.",
    multiContainerOffDesc = "OFF (Default): One shared Linux container is used across all projects.",
    enabled = "Enabled",
    enableMultiContainer = "Enable Multi-Container",
    guiOutputTitle = "GUI & OpenGL Output",
    guiOutputSubtitle = "Choose how GUI / OpenGL / WebGL apps are displayed.",
    guiOff = "Off",
    guiX11 = "X11 (DISPLAY=:0)",
    guiWebPreview = "Web / WebGL Preview",
    gpuOn = "GPU (/dev/kgsl-3d0): ON",
    gpuOff = "GPU Passthrough: OFF",
    x11Tip = "Tip: Run Termux:X11 on Android to view OpenGL / Compose Desktop / Avalonia windows at 60fps.",
    defaultPreviewUrl = "Default Preview URL",

    linuxEnvTitle = "Linux Environment",
    linuxPerProjectSubtitle = "Per-project mode · bound to",
    linuxSharedSubtitle = "Shared single-container mode (change in Settings)",
    prootReady = "proot ready",
    prootMissing = "proot missing",
    addCustomContainer = "+ Custom Container",
    cancelCustom = "Cancel Custom",
    customContainerHeader = "Add Custom Container (URL or local .tar.gz/.tar.xz path)",
    containerNamePlaceholder = "Container name (e.g. rust-lab)",
    alpineTemplate = "Alpine tpl",
    ubuntuTemplate = "Ubuntu tpl",
    add = "Add",
    active = "Active",
    useContainer = "Use Container",
    remove = "Remove",
    downloadAndInstall = "Download & Install",
    delete = "Delete",

    projectsTitle = "Projects",
    selectLocalFolderTitle = "Select Local Folder",
    projectsSubtitle = "Local folders mounted to /workspace in Linux",
    selectFolderSubtitle = "Browse internal storage and add any folder as a project",
    savedProjectsTab = "Saved",
    addLocalFolderTab = "+ Add Local Folder",
    storagePermNotice = "Internal storage access is required to browse /storage/emulated/0",
    grantStorageAccess = "Grant Storage Access",
    refresh = "Refresh",
    go = "Go",
    upFolder = ".. Up",
    newFolder = "+ Folder",
    addThisFolder = "Add This Folder",
    newFolderPlaceholder = "New folder name (e.g. my-rust-app)",
    create = "Create",
    noSubfolders = "No subfolders here (tap 'Add This Folder' to open it)",
    grantStorageToBrowse = "Grant storage access above to list folders",

    openBrowser = "Open Browser",
    desktopPreviewHint = "Desktop preview opens in your system browser",
)

val KoreanStrings = FlintStrings(
    linuxChipDefault = "리눅스",
    save = "저장",
    noFileOpen = "열린 파일 없음",
    openQuickSearch = "빠른 파일 검색",
    explorer = "탐색기",
    sync = "새로고침",
    searchFilesPlaceholder = "워크스페이스 파일 검색...",
    noMatchingFiles = "일치하는 파일이 없습니다",

    terminal = "터미널",
    problems = "문제 (0)",
    clear = "비우기",
    copy = "복사",
    newSession = "+ 세션",
    enterCommandPlaceholder = "명령어 또는 입력값 입력...",
    send = "전송",
    noProblems = "워크스페이스에서 발견된 문제가 없습니다.",

    settingsTitle = "Flint 설정",
    settingsSubtitle = "언어, 컨테이너, X11/OpenGL 및 웹 프리뷰 설정",
    languageTitle = "언어 (Language)",
    languageSubtitle = "앱 표시 언어를 선택합니다 (즉시 반영).",
    langSystem = "시스템 기본",
    langKorean = "한국어",
    langEnglish = "English",
    multiContainerTitle = "커스텀 · 프로젝트별 컨테이너",
    multiContainerOnDesc = "켜짐: 커스텀 URL/로컬 컨테이너 추가 및 프로젝트별 컨테이너 자동 전환.",
    multiContainerOffDesc = "꺼짐 (기본): 단일 공용 리눅스 컨테이너로 전체 프로젝트를 실행합니다.",
    enabled = "활성화됨",
    enableMultiContainer = "멀티 컨테이너 켜기",
    guiOutputTitle = "GUI 및 OpenGL 출력",
    guiOutputSubtitle = "GUI / OpenGL / WebGL 앱의 화면 출력 방식을 선택합니다.",
    guiOff = "끄기",
    guiX11 = "X11 (DISPLAY=:0)",
    guiWebPreview = "웹 / WebGL 프리뷰",
    gpuOn = "GPU (/dev/kgsl-3d0): 켜짐",
    gpuOff = "GPU 패스스루: 꺼짐",
    x11Tip = "팁: Android에서 Termux:X11을 함께 실행하면 OpenGL·Compose Desktop·Avalonia 창을 60fps로 볼 수 있습니다.",
    defaultPreviewUrl = "기본 프리뷰 주소",

    linuxEnvTitle = "리눅스 환경",
    linuxPerProjectSubtitle = "프로젝트별 모드 · 연결됨:",
    linuxSharedSubtitle = "단일 공용 컨테이너 모드 (설정에서 변경 가능)",
    prootReady = "proot 준비됨",
    prootMissing = "proot 없음",
    addCustomContainer = "+ 커스텀 컨테이너",
    cancelCustom = "취소",
    customContainerHeader = "커스텀 컨테이너 추가 (URL 또는 로컬 .tar.gz/.tar.xz 경로)",
    containerNamePlaceholder = "컨테이너 이름 (예: rust-lab)",
    alpineTemplate = "Alpine 템플릿",
    ubuntuTemplate = "Ubuntu 템플릿",
    add = "추가",
    active = "사용 중",
    useContainer = "선택",
    remove = "제거",
    downloadAndInstall = "다운로드 및 설치",
    delete = "삭제",

    projectsTitle = "프로젝트",
    selectLocalFolderTitle = "로컬 폴더 선택",
    projectsSubtitle = "리눅스 컨테이너의 /workspace로 마운트되는 로컬 폴더",
    selectFolderSubtitle = "내부 저장소를 탐색해 원하는 폴더를 프로젝트로 추가합니다",
    savedProjectsTab = "저장됨",
    addLocalFolderTab = "+ 로컬 폴더 추가",
    storagePermNotice = "/storage/emulated/0 탐색을 위해 내부 저장소 접근 권한이 필요합니다",
    grantStorageAccess = "저장소 권한 허용",
    refresh = "새로고침",
    go = "이동",
    upFolder = ".. 상위",
    newFolder = "+ 새 폴더",
    addThisFolder = "이 폴더 추가",
    newFolderPlaceholder = "새 폴더 이름 (예: my-rust-app)",
    create = "생성",
    noSubfolders = "하위 폴더가 없습니다 ('이 폴더 추가'를 눌러 열 수 있습니다)",
    grantStorageToBrowse = "위에서 저장소 권한을 허용하면 폴더 목록이 표시됩니다",

    openBrowser = "브라우저 열기",
    desktopPreviewHint = "데스크톱에서는 시스템 브라우저로 열립니다",
)

fun resolveStrings(language: AppLanguage): FlintStrings {
    val isKo = when (language) {
        AppLanguage.Korean -> true
        AppLanguage.English -> false
        AppLanguage.System -> systemLanguageCode().lowercase().startsWith("ko")
    }
    return if (isKo) KoreanStrings else EnglishStrings
}

val LocalFlintStrings = staticCompositionLocalOf { EnglishStrings }

val flintStrings: FlintStrings
    @Composable get() = LocalFlintStrings.current
